package com.thanghub.calendar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import com.thanghub.core.reminder.NotificationChannel;
import com.thanghub.core.reminder.Reminder;
import com.thanghub.core.reminder.ReminderService;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Story 4.1: events and their reminders, with a clock the test moves and the scan run by hand. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    // the background scan must not run between the test's own steps
    "app.reminders.initial-delay-ms=86400000"
})
class CalendarReminderIntegrationTest {

    static final Instant START = Instant.parse("2026-12-10T01:00:00Z"); // 08:00 in Vietnam

    static class MovableClock extends Clock {
        final AtomicReference<Instant> now = new AtomicReference<>(START);

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now.get(), zone); }
        @Override public Instant instant() { return now.get(); }
    }

    /** Holds a scan in the middle of delivering, with its rows still locked. */
    static class Gate implements NotificationChannel {
        volatile CountDownLatch entered;
        volatile CountDownLatch release;

        @Override public void deliver(Reminder reminder) {
            CountDownLatch wait = release;
            if (wait == null) {
                return;
            }
            entered.countDown();
            try {
                wait.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @TestConfiguration
    static class ClockConfig {
        @Bean @Primary MovableClock movableClock() { return new MovableClock(); }
        @Bean Gate gate() { return new Gate(); }
    }

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;
    @Autowired MovableClock clock;
    @Autowired Gate gate;
    @MockitoSpyBean ReminderService reminders;

    String bearer;

    @BeforeEach
    void setUp() throws Exception {
        clock.now.set(START);
        gate.release = null;
        jdbc.update("delete from core_reminder");
        jdbc.update("delete from cal_event");
        bearer = "Bearer " + accessToken();
    }

    /** Access tokens are checked against the real time, so they are issued before the clock matters. */
    private String accessToken() throws Exception {
        Instant keep = clock.now.get();
        clock.now.set(Instant.now());
        Instant t = Instant.now();
        OidcIdToken idToken = OidcIdToken.withTokenValue("t")
                .claim("sub", "g-owner").claim("email", "owner@example.com").claim("email_verified", true)
                .claim("name", "Owner").issuedAt(t).expiresAt(t.plusSeconds(3600)).build();
        DefaultOidcUser principal = new DefaultOidcUser(List.of(new OidcUserAuthority(idToken)), idToken);
        var auth = new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");
        MockHttpServletResponse login = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), login, auth);
        String header = login.getHeader(HttpHeaders.SET_COOKIE);
        String cookie = header.substring("refresh_token=".length(), header.indexOf(';'));
        String body = mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", cookie)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        clock.now.set(keep);
        return JsonPath.read(body, "$.accessToken");
    }

    private ResultActions add(String title, String date, String time, String lead) throws Exception {
        return addJson("{\"title\":\"" + title + "\",\"date\":\"" + date + "\",\"time\":\"" + time
                + "\",\"lead\":\"" + lead + "\"}");
    }

    private ResultActions addJson(String json) throws Exception {
        return mvc.perform(post("/api/v1/calendar/events").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions upcoming() throws Exception {
        return mvc.perform(get("/api/v1/calendar/events").header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private ResultActions showing() throws Exception {
        return mvc.perform(get("/api/v1/reminders").header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private String showingId() throws Exception {
        return JsonPath.read(showing().andReturn().getResponse().getContentAsString(), "$[0].id");
    }

    private ResultActions act(String id, String action) throws Exception {
        return mvc.perform(post("/api/v1/reminders/" + id + "/" + action).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    /** Moves the clock to a Vietnam time on 2026-12-10 and runs one scan. */
    private int scanAt(String time) {
        clock.now.set(Instant.parse("2026-12-10T" + time + "+07:00"));
        return reminders.deliverDue();
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    @Test
    void createsAnEventAndListsIt() throws Exception {
        addJson("{\"title\":\"Học Java\",\"date\":\"2026-12-11\",\"time\":\"19:30\",\"note\":\"Chương 2\",\"lead\":\"30\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.startsAt").value("2026-12-11T12:30:00Z"));
        upcoming().andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Học Java"))
                .andExpect(jsonPath("$[0].date").value("2026-12-11"))
                .andExpect(jsonPath("$[0].time").value("19:30"))
                .andExpect(jsonPath("$[0].note").value("Chương 2"))
                .andExpect(jsonPath("$[0].lead").value(30));
    }

    @Test
    void rejectsBadInputNamingTheField() throws Exception {
        add("", "2026-12-11", "10:00", "0").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("title"));
        add("a".repeat(301), "2026-12-11", "10:00", "0").andExpect(jsonPath("$.field").value("title"));
        add("x", "11/12/2026", "10:00", "0").andExpect(jsonPath("$.field").value("date"));
        add("x", "2026-02-30", "10:00", "0").andExpect(jsonPath("$.field").value("date"));
        add("x", "+999999999-01-01", "10:00", "0").andExpect(jsonPath("$.field").value("date"));
        add("x", "2026-12-11", "25:00", "0").andExpect(jsonPath("$.field").value("time"));
        add("x", "2026-12-11", "9h", "0").andExpect(jsonPath("$.field").value("time"));
        add("x", "2026-12-11", "10:00", "15").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("lead"));
        addJson("{\"title\":\"x\",\"date\":\"2026-12-11\",\"time\":\"10:00\",\"note\":\"" + "a".repeat(5001) + "\"}")
                .andExpect(jsonPath("$.field").value("note"));
        assertThat(count("select count(*) from cal_event")).isZero();
    }

    @Test
    void listsOnlyTheNextThirtyDaysSoonestFirst() throws Exception {
        add("Đã qua", "2026-12-10", "07:00", "0").andExpect(status().isCreated());
        add("Xa", "2027-01-20", "10:00", "0");
        add("Sau", "2026-12-20", "10:00", "0");
        add("Gần", "2026-12-10", "09:00", "0");
        upcoming().andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Gần"))
                .andExpect(jsonPath("$[1].title").value("Sau"));
    }

    @Test
    void showsTheReminderAtItsTimeAndNotBefore() throws Exception {
        add("Học Java", "2026-12-10", "10:00", "10");
        assertThat(scanAt("09:49:59")).isZero();
        showing().andExpect(jsonPath("$.length()").value(0));
        assertThat(scanAt("09:50:00")).isEqualTo(1);
        showing().andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Học Java"))
                .andExpect(jsonPath("$[0].eventAt").value("2026-12-10T03:00:00Z"));
    }

    @Test
    void deliversOnceEvenWhenScannedTwiceOrAtTheSameTime() throws Exception {
        for (int i = 0; i < 20; i++) {
            add("Sự kiện " + i, "2026-12-10", "10:00", "0");
        }
        clock.now.set(Instant.parse("2026-12-10T10:00:00+07:00"));
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        gate.entered = entered;
        gate.release = release;
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> reminders.deliverDue());
            assertThat(entered.await(10, TimeUnit.SECONDS)).isTrue();
            gate.release = null;
            // the second scan runs while the first still holds every due row
            assertThat(pool.submit(() -> reminders.deliverDue()).get(5, TimeUnit.SECONDS)).isZero();
            release.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(20);
        }
        assertThat(reminders.deliverDue()).isZero();
        showing().andExpect(jsonPath("$.length()").value(20));
    }

    @Test
    void marksSeenSoItLeavesTheList() throws Exception {
        add("Học", "2026-12-10", "10:00", "0");
        scanAt("10:00:00");
        String id = showingId();
        act(id, "seen").andExpect(status().isNoContent());
        showing().andExpect(jsonPath("$.length()").value(0));
        assertThat(scanAt("11:00:00")).isZero();
        act(id, "seen").andExpect(status().isNotFound());
        act(id, "snooze").andExpect(status().isNotFound());
        act(UUID.randomUUID().toString(), "seen").andExpect(status().isNotFound());
    }

    @Test
    void snoozeBringsItBackTenMinutesLaterAndKeepsTheFirstShownTime() throws Exception {
        add("Học", "2026-12-10", "10:00", "0");
        scanAt("10:00:00");
        act(showingId(), "snooze").andExpect(status().isNoContent());
        showing().andExpect(jsonPath("$.length()").value(0));
        assertThat(scanAt("10:09:59")).isZero();
        assertThat(scanAt("10:10:00")).isEqualTo(1);
        showing().andExpect(jsonPath("$.length()").value(1));
        assertThat(count("""
                select count(*) from core_reminder
                where first_delivered_at = due_at and delivered_at = due_at + interval '10 minutes'""")).isEqualTo(1);
    }

    @Test
    void showsALateReminderAndTheDataTellsItWasLate() throws Exception {
        add("Đúng giờ", "2026-12-10", "09:00", "0");
        add("Trễ", "2026-12-10", "10:00", "0");
        scanAt("09:00:30");
        scanAt("12:00:00"); // the app was down at 10:00
        showing().andExpect(jsonPath("$.length()").value(2));
        assertThat(count("""
                select count(*) from core_reminder where first_delivered_at - due_at <= interval '1 minute'"""))
                .isEqualTo(1);
        assertThat(count("select count(*) from core_reminder where first_delivered_at is not null")).isEqualTo(2);
    }

    @Test
    void savesTheEventButPlansNothingWhenTheReminderTimeHasPassed() throws Exception {
        add("Sắp bắt đầu", "2026-12-10", "08:05", "60").andExpect(status().isCreated());
        upcoming().andExpect(jsonPath("$.length()").value(1));
        assertThat(count("select count(*) from core_reminder")).isZero();
    }

    @Test
    void anotherModuleCanScheduleAndCancelByItsSource() throws Exception {
        UUID source = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        Instant soon = START.plusSeconds(60);
        Instant later = soon.plusSeconds(3600);
        reminders.schedule("task.item", source, "Nộp bài", soon, soon);
        reminders.schedule("task.item", source, "Nộp bài lần 2", later, later);
        reminders.schedule("task.item", other, "Việc khác", later, later);
        reminders.schedule("book.item", source, "Loại khác", later, later);
        clock.now.set(soon);
        reminders.deliverDue();
        showing().andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].title").value("Nộp bài"));
        reminders.cancel("task.item", source);
        showing().andExpect(jsonPath("$.length()").value(1)); // the one already shown stays
        assertThat(count("select count(*) from core_reminder")).isEqualTo(3);
        clock.now.set(later);
        assertThat(reminders.deliverDue()).isEqualTo(2); // the other id and the other type
    }

    @Test
    void cancelStopsASnoozedReminderFromComingBackButKeepsItsRecord() throws Exception {
        reminders.schedule("task.item", UUID.fromString("00000000-0000-0000-0000-000000000001"), "Nộp bài", START, START);
        reminders.deliverDue();
        act(showingId(), "snooze").andExpect(status().isNoContent());
        reminders.cancel("task.item", UUID.fromString("00000000-0000-0000-0000-000000000001"));
        clock.now.set(START.plusSeconds(3600));
        assertThat(reminders.deliverDue()).isZero();
        assertThat(count("select count(*) from core_reminder where first_delivered_at is not null")).isEqualTo(1);
    }

    @Test
    void savesNoEventWhenPlanningItsReminderFails() {
        doThrow(new IllegalStateException("no reminder"))
                .when(reminders).schedule(any(), any(), any(), any(), any());
        catchThrowable(() -> add("Học", "2026-12-11", "10:00", "0"));
        verify(reminders).schedule(any(), any(), any(), any(), any());
        assertThat(count("select count(*) from cal_event")).isZero();
    }

    @Test
    void endsTheListExactlyThirtyDaysAhead() throws Exception {
        add("Trong", "2027-01-09", "07:59", "0");
        add("Ngoài", "2027-01-09", "08:00", "0");
        upcoming().andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].title").value("Trong"));
    }

    @Test
    void storesTheCreationTimeSoActiveDaysCanBeCounted() throws Exception {
        clock.now.set(Instant.parse("2026-12-10T23:30:00+07:00"));
        add("A", "2026-12-20", "10:00", "0");
        clock.now.set(Instant.parse("2026-12-11T00:30:00+07:00"));
        add("B", "2026-12-20", "10:00", "0");
        add("C", "2026-12-20", "10:00", "0");
        assertThat(count("select count(distinct (created_at at time zone 'Asia/Ho_Chi_Minh')::date) from cal_event"))
                .isEqualTo(2);
    }

    private ResultActions addSeries(String title, String date, String time, String lead, String repeat) throws Exception {
        return addJson(body(title, date, time, lead, repeat));
    }

    private static String body(String title, String date, String time, String lead, String repeat) {
        return "{\"title\":\"" + title + "\",\"date\":\"" + date + "\",\"time\":\"" + time
                + "\",\"lead\":\"" + lead + "\",\"repeat\":\"" + repeat + "\"}";
    }

    private String idOf(ResultActions created) throws Exception {
        return JsonPath.read(created.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions edit(String id, String json) throws Exception {
        return mvc.perform(put("/api/v1/calendar/events/" + id).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions remove(String id) throws Exception {
        return mvc.perform(delete("/api/v1/calendar/events/" + id).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private List<String> upcomingDates() throws Exception {
        return JsonPath.read(upcoming().andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$[*].date");
    }

    private void scanOn(String instant) {
        clock.now.set(Instant.parse(instant));
        reminders.deliverDue();
    }

    /** Due times of reminders not yet shown, as stored. */
    private List<Instant> waiting() {
        return jdbc.query("select due_at from core_reminder where first_delivered_at is null order by due_at",
                (rs, i) -> rs.getTimestamp(1).toInstant());
    }

    private static Instant vn(String local) {
        return Instant.parse(local + ":00+07:00");
    }

    @Test
    void listsEveryTimeOfADailySeries() throws Exception {
        addSeries("Chạy bộ", "2026-12-10", "09:00", "0", "daily").andExpect(status().isCreated())
                .andExpect(jsonPath("$.repeat").value("daily"));
        List<String> dates = upcomingDates();
        assertThat(dates).hasSize(30).startsWith("2026-12-10", "2026-12-11").endsWith("2027-01-08");
        upcoming().andExpect(jsonPath("$[1].startDate").value("2026-12-10"));
    }

    @Test
    void keepsTheWeekdayOfAWeeklySeries() throws Exception {
        addSeries("Lớp Java", "2026-12-15", "19:00", "0", "weekly"); // a Tuesday
        assertThat(upcomingDates()).containsExactly("2026-12-15", "2026-12-22", "2026-12-29", "2027-01-05");
    }

    @Test
    void listsAMonthlySeriesOnItsDay() throws Exception {
        addSeries("Đóng tiền", "2026-10-31", "09:00", "0", "monthly");
        assertThat(upcomingDates()).containsExactly("2026-12-31");
    }

    @Test
    void showsOnlyTheComingTimesOfASeriesBegunLongAgo() throws Exception {
        addSeries("Họp", "2020-01-07", "07:00", "0", "weekly"); // Tuesdays, 07:00
        assertThat(upcomingDates()).startsWith("2026-12-15");
        assertThat(waiting()).containsExactly(vn("2026-12-15T07:00"));
    }

    @Test
    void rejectsAnUnknownRepeat() throws Exception {
        addSeries("x", "2026-12-11", "10:00", "0", "yearly")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("repeat"));
    }

    @Test
    void plansTheNextReminderWhenOneShowsAndOnlyOnce() throws Exception {
        addSeries("Chạy bộ", "2026-12-10", "10:00", "10", "daily");
        assertThat(waiting()).containsExactly(vn("2026-12-10T09:50"));
        scanAt("09:50:00");
        assertThat(waiting()).containsExactly(vn("2026-12-11T09:50"));
        act(showingId(), "snooze");
        assertThat(scanAt("10:00:00")).isEqualTo(1); // the snoozed one is back
        assertThat(waiting()).containsExactly(vn("2026-12-11T09:50"));
    }

    @Test
    void plansTheNextTimeWhenTheLeadIsADay() throws Exception {
        addSeries("Chạy bộ", "2026-12-12", "10:00", "1440", "daily");
        scanOn("2026-12-11T03:00:00Z");
        assertThat(waiting()).containsExactly(vn("2026-12-12T10:00"));
    }

    @Test
    void skipsTimesMissedWhileTheAppWasDown() throws Exception {
        addSeries("Chạy bộ", "2026-12-10", "10:00", "0", "daily");
        scanOn("2026-12-14T05:00:00Z"); // 12:00 four days later
        showing().andExpect(jsonPath("$.length()").value(1));
        assertThat(waiting()).containsExactly(vn("2026-12-15T10:00"));
    }

    @Test
    void editingTheTimeReplacesTheWaitingReminderAndKeepsWhatShows() throws Exception {
        String id = idOf(addSeries("Học", "2026-12-10", "09:00", "0", "daily"));
        scanAt("09:00:00");
        edit(id, body("Học mới", "2026-12-10", "15:00", "30", "weekly")).andExpect(status().isOk())
                .andExpect(jsonPath("$.time").value("15:00")).andExpect(jsonPath("$.repeat").value("weekly"));
        assertThat(waiting()).containsExactly(vn("2026-12-10T14:30"));
        showing().andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].title").value("Học"));
        upcoming().andExpect(jsonPath("$[0].title").value("Học mới")).andExpect(jsonPath("$[1].date").value("2026-12-17"));
    }

    @Test
    void editingTheTimeDropsASnoozedReminder() throws Exception {
        String id = idOf(add("Học", "2026-12-10", "09:00", "0"));
        scanAt("09:00:00");
        act(showingId(), "snooze");
        edit(id, body("Học", "2026-12-10", "15:00", "0", "none")).andExpect(status().isOk());
        assertThat(scanAt("09:10:00")).isZero();
        assertThat(waiting()).containsExactly(vn("2026-12-10T15:00"));
    }

    @Test
    void editingOnlyTheWordsKeepsASnoozedReminderAndRenamesTheWaitingOne() throws Exception {
        String id = idOf(addSeries("Học", "2026-12-10", "09:00", "0", "daily"));
        scanAt("09:00:00");
        act(showingId(), "snooze");
        edit(id, body("Tên mới", "2026-12-10", "09:00", "0", "daily")).andExpect(status().isOk());
        assertThat(scanAt("09:10:00")).isEqualTo(1);
        assertThat(count("select count(*) from core_reminder where first_delivered_at is null and title = 'Tên mới'"))
                .isEqualTo(1);
        assertThat(waiting()).containsExactly(vn("2026-12-11T09:00"));
    }

    @Test
    void editingOnlyTheWordsDoesNotLoseAReminderDueButNotYetScanned() throws Exception {
        String id = idOf(add("Học", "2026-12-10", "09:00", "0"));
        clock.now.set(vn("2026-12-10T09:00").plusSeconds(5));
        edit(id, body("Tên mới", "2026-12-10", "09:00", "0", "none"));
        assertThat(reminders.deliverDue()).isEqualTo(1);
        showing().andExpect(jsonPath("$[0].title").value("Tên mới"));
    }

    @Test
    void keepsAChangedDateAndNote() throws Exception {
        String id = idOf(add("Học", "2026-12-11", "10:00", "0"));
        edit(id, "{\"title\":\"Học\",\"date\":\"2026-12-13\",\"time\":\"10:00\",\"note\":\"Phòng 3\",\"lead\":\"0\"}")
                .andExpect(status().isOk());
        upcoming().andExpect(jsonPath("$[0].date").value("2026-12-13")).andExpect(jsonPath("$[0].note").value("Phòng 3"));
        assertThat(waiting()).containsExactly(vn("2026-12-13T10:00"));
    }

    @Test
    void aRejectedEditChangesNothing() throws Exception {
        String id = idOf(add("Học", "2026-12-11", "10:00", "0"));
        edit(id, body("", "2026-12-12", "11:00", "0", "none"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("title"));
        edit(id, body("x", "2026-12-12", "11:00", "0", "yearly")).andExpect(jsonPath("$.field").value("repeat"));
        upcoming().andExpect(jsonPath("$[0].title").value("Học")).andExpect(jsonPath("$[0].date").value("2026-12-11"));
        assertThat(waiting()).containsExactly(vn("2026-12-11T10:00"));
    }

    @Test
    void deletingRemovesTheSeriesAndItsWaitingAndSnoozedReminders() throws Exception {
        String id = idOf(addSeries("Học", "2026-12-10", "09:00", "0", "daily"));
        add("Khác", "2026-12-10", "09:00", "0");
        scanAt("09:00:00");
        String snoozed = JsonPath.<List<String>>read(showing().andReturn().getResponse().getContentAsString(),
                "$[?(@.title=='Học')].id").get(0);
        act(snoozed, "snooze");
        remove(id).andExpect(status().isNoContent());
        upcoming().andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].title").value("Khác"));
        assertThat(waiting()).isEmpty();
        assertThat(scanAt("09:10:00")).isZero();
        showing().andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].title").value("Khác"));
    }

    @Test
    void deletingKeepsAReminderAlreadyShowing() throws Exception {
        String id = idOf(add("Học", "2026-12-10", "09:00", "0"));
        scanAt("09:00:00");
        remove(id).andExpect(status().isNoContent());
        showing().andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void saysAnEventAlreadyDeletedIsGone() throws Exception {
        String id = idOf(add("Học", "2026-12-11", "10:00", "0"));
        remove(id);
        remove(id).andExpect(status().isNotFound());
        edit(id, body("Học", "2026-12-11", "10:00", "0", "none")).andExpect(status().isNotFound());
    }

    @Test
    void aDeleteDuringAScanLeavesNoOrphanReminder() throws Exception {
        String id = idOf(addSeries("Học", "2026-12-10", "10:00", "0", "daily"));
        clock.now.set(vn("2026-12-10T10:00"));
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        gate.entered = entered;
        gate.release = release;
        try (var pool = Executors.newFixedThreadPool(2)) {
            var scan = pool.submit(() -> reminders.deliverDue());
            assertThat(entered.await(10, TimeUnit.SECONDS)).isTrue();
            gate.release = null;
            var deletion = pool.submit(() -> remove(id).andReturn().getResponse().getStatus());
            Thread.sleep(500); // the delete now holds the event and waits for the reminder the scan holds
            release.countDown();
            assertThat(scan.get(10, TimeUnit.SECONDS)).isEqualTo(1);
            assertThat(deletion.get(10, TimeUnit.SECONDS)).isEqualTo(204);
        }
        assertThat(waiting()).isEmpty();
    }

    @Test
    void listsTwoHundredSeriesQuickly() throws Exception {
        jdbc.batchUpdate("""
                insert into cal_event (id, title, starts_at, lead_minutes, repeat_kind, created_at)
                values (?, ?, ?::timestamptz, 0, ?, now())""",
                IntStream.range(0, 200).mapToObj(i -> new Object[] {
                        com.thanghub.core.common.UuidV7.next(), "E" + i, "2001-01-01T10:00:00Z",
                        i % 2 == 0 ? "daily" : "monthly"}).toList());
        long start = System.nanoTime();
        upcoming().andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3100));
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(3000);
    }

    @Test
    void rejectsEditAndDeleteWithoutAToken() throws Exception {
        String url = "/api/v1/calendar/events/" + UUID.randomUUID();
        mvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(delete(url)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsRequestsWithoutAToken() throws Exception {
        mvc.perform(get("/api/v1/calendar/events")).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(post("/api/v1/calendar/events").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/reminders")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/reminders/" + UUID.randomUUID() + "/seen")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/reminders/" + UUID.randomUUID() + "/snooze")).andExpect(status().isUnauthorized());
    }

    @Test
    void listsTwoHundredEventsQuickly() throws Exception {
        jdbc.batchUpdate("""
                insert into cal_event (id, title, starts_at, lead_minutes, created_at)
                values (?, ?, ?::timestamptz, 0, now())""",
                IntStream.range(0, 200).mapToObj(i -> new Object[] {
                        com.thanghub.core.common.UuidV7.next(), "E" + i, "2026-12-15T10:00:00Z"}).toList());
        long start = System.nanoTime();
        upcoming().andExpect(jsonPath("$.length()").value(200));
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(3000);
    }
}
