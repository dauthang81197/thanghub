package com.thanghub.calendar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import com.thanghub.core.reminder.ReminderService;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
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

    @TestConfiguration
    static class ClockConfig {
        @Bean @Primary MovableClock movableClock() { return new MovableClock(); }
    }

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;
    @Autowired MovableClock clock;
    @Autowired ReminderService reminders;

    String bearer;

    @BeforeEach
    void setUp() throws Exception {
        clock.now.set(START);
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
        try (var pool = Executors.newFixedThreadPool(4)) {
            var results = pool.invokeAll(IntStream.range(0, 4)
                    .<java.util.concurrent.Callable<Integer>>mapToObj(i -> reminders::deliverDue).toList());
            int total = 0;
            for (var r : results) {
                total += r.get();
            }
            assertThat(total).isEqualTo(20);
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
        Instant soon = START.plusSeconds(60);
        reminders.schedule("task.item", source, "Nộp bài", soon, soon);
        reminders.schedule("task.item", source, "Nộp bài lần 2", soon.plusSeconds(3600), soon.plusSeconds(3600));
        clock.now.set(soon);
        reminders.deliverDue();
        showing().andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].title").value("Nộp bài"));
        reminders.cancel("task.item", source);
        showing().andExpect(jsonPath("$.length()").value(1)); // the one already shown stays
        assertThat(count("select count(*) from core_reminder")).isEqualTo(1);
    }

    @Test
    void storesTheCreationTimeSoActiveDaysCanBeCounted() throws Exception {
        add("A", "2026-12-20", "10:00", "0");
        clock.now.set(START.plusSeconds(86_400));
        add("B", "2026-12-20", "10:00", "0");
        add("C", "2026-12-20", "10:00", "0");
        assertThat(count("select count(distinct (created_at at time zone 'UTC')::date) from cal_event")).isEqualTo(2);
    }

    @Test
    void rejectsRequestsWithoutAToken() throws Exception {
        mvc.perform(get("/api/v1/calendar/events")).andExpect(status().isUnauthorized());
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
