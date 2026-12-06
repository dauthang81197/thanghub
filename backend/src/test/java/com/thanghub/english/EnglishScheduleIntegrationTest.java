package com.thanghub.english;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.assistant.TextGenerator;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import com.thanghub.core.study.StudyEvents;
import com.thanghub.core.study.StudyTasks;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Story 7.2: every lesson becomes a task, and lessons are gathered into 22:00 sessions on the calendar. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    "app.english.async=false",
    "app.reminders.initial-delay-ms=86400000"
})
class EnglishScheduleIntegrationTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    static final Instant EIGHT_PM = Instant.parse("2026-12-10T13:00:00Z"); // 20:00 in Vietnam, Thursday

    static class MovableClock extends Clock {
        final AtomicReference<Instant> now = new AtomicReference<>(EIGHT_PM);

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
    @MockitoBean TextGenerator ai;
    @MockitoSpyBean StudyTasks tasks;
    @MockitoSpyBean StudyEvents events;

    String bearer;

    @BeforeEach
    void setUp() throws Exception {
        reset(tasks, events);
        clock.now.set(EIGHT_PM);
        jdbc.update("delete from eng_note");
        jdbc.update("delete from eng_session");
        jdbc.update("delete from task_item where title like 'Ôn tiếng Anh%'");
        jdbc.update("delete from core_reminder");
        jdbc.update("delete from cal_event");
        bearer = "Bearer " + accessToken();
    }

    private String accessToken() throws Exception {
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
        return JsonPath.read(body, "$.accessToken");
    }

    private void submit(String text) throws Exception {
        mvc.perform(post("/api/v1/english/notes").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("text", text))))
                .andExpect(status().isCreated());
    }

    private ResultActions notes() throws Exception {
        return mvc.perform(get("/api/v1/english/notes").header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private ResultActions schedule() throws Exception {
        return mvc.perform(post("/api/v1/english/schedule").header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private static String lessonJson(String topic) throws Exception {
        List<Map<String, Object>> qs = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            qs.add(Map.of("prompt", "Câu " + i, "options", List.of("a", "b", "c", "d"),
                    "correctIndex", i % 4, "explanation", "Vì " + i));
        }
        return JSON.writeValueAsString(Map.of("topic", topic, "explanation", "Giải thích", "formula", "S + V",
                "tips", "Lưu ý", "examples", List.of(Map.of("wrong", "x", "right", "y")), "questions", qs));
    }

    /** The model splits a note into these mistakes; the ones in {@code broken} get no lesson. */
    private void modelKnows(List<String> topics, String... broken) throws Exception {
        reset(ai);
        when(ai.generate(anyString(), anyString())).thenAnswer(call -> {
            String system = call.getArgument(0);
            String user = call.getArgument(1);
            if (system.contains("mảng JSON")) {
                return JSON.writeValueAsString(topics);
            }
            for (String topic : topics) {
                if (user.contains("<loi>\n" + topic) && !List.of(broken).contains(topic)) {
                    return lessonJson(topic);
                }
            }
            throw new TextGenerator.Unavailable();
        });
    }

    private static List<String> topics(String prefix, int n) {
        List<String> out = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            out.add(prefix + i);
        }
        return out;
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    private List<String> events() {
        return jdbc.queryForList("select title || ' @ ' || to_char(starts_at at time zone 'Asia/Ho_Chi_Minh', 'YYYY-MM-DD HH24:MI') "
                + "from cal_event order by starts_at", String.class);
    }

    @Test
    void threeLessonsBecomeThreeTasksAndOneEveningEventWithAReminder() throws Exception {
        modelKnows(topics("Lỗi ", 3));
        submit("ba lỗi");

        assertThat(count("select count(*) from task_item where title like 'Ôn tiếng Anh: Lỗi %'")).isEqualTo(3);
        assertThat(count("select count(*) from task_item where title like 'Ôn tiếng Anh%' and due_at = "
                + "timestamptz '2026-12-10 00:00:00+07' and due_has_time = false")).isEqualTo(3);
        assertThat(events()).containsExactly("Ôn tiếng Anh (3 bài) @ 2026-12-10 22:00");
        assertThat(count("select count(*) from core_reminder where source_type = 'calendar.event'")).isEqualTo(1);
        notes().andExpect(jsonPath("$[0].lessons.length()").value(3))
                .andExpect(jsonPath("$[0].lessons[0].scheduled").value(true))
                .andExpect(jsonPath("$[0].lessons[0].sessionAt").value("2026-12-10T15:00:00Z"));
    }

    @Test
    void twelveLessonsFillThreeEvenSessionsOnConsecutiveDays() throws Exception {
        modelKnows(topics("Lỗi ", 12));
        submit("mười hai lỗi");

        assertThat(events()).containsExactly("Ôn tiếng Anh (4 bài) @ 2026-12-10 22:00",
                "Ôn tiếng Anh (4 bài) @ 2026-12-11 22:00", "Ôn tiếng Anh (4 bài) @ 2026-12-12 22:00");
        assertThat(count("select count(*) from task_item where title like 'Ôn tiếng Anh%'")).isEqualTo(12);
    }

    @Test
    void afterTenInTheEveningTheFirstSessionIsTomorrow() throws Exception {
        clock.now.set(Instant.parse("2026-12-10T15:30:00Z")); // 22:30
        modelKnows(topics("Lỗi ", 2));
        submit("hai lỗi");

        assertThat(events()).containsExactly("Ôn tiếng Anh (2 bài) @ 2026-12-11 22:00");
    }

    @Test
    void aSessionWithRoomTakesMoreLessonsBeforeANewDayIsOpened() throws Exception {
        modelKnows(topics("A", 3));
        submit("ba lỗi");
        clock.now.set(Instant.parse("2026-12-10T14:00:00Z")); // 21:00
        modelKnows(topics("B", 4));
        submit("bốn lỗi");

        assertThat(events()).containsExactly("Ôn tiếng Anh (5 bài) @ 2026-12-10 22:00",
                "Ôn tiếng Anh (2 bài) @ 2026-12-11 22:00");
        assertThat(count("select count(*) from cal_event")).isEqualTo(2);
    }

    @Test
    void whenTaskOrCalendarFailsTheLessonsStayAndSchedulingAgainFinishesWithoutDuplicates() throws Exception {
        modelKnows(topics("Lỗi ", 3));
        doThrow(new IllegalStateException("task down")).when(tasks).create(any(), any(), any());
        doThrow(new IllegalStateException("calendar down")).when(events).create(any(), any(), any(), any());
        submit("ba lỗi");

        assertThat(count("select count(*) from task_item where title like 'Ôn tiếng Anh%'")).isZero();
        assertThat(count("select count(*) from cal_event")).isZero();
        notes().andExpect(jsonPath("$[0].status").value("done"))
                .andExpect(jsonPath("$[0].lessons.length()").value(3))
                .andExpect(jsonPath("$[0].lessons[0].scheduled").value(false));

        reset(tasks, events);
        schedule().andExpect(status().isOk()).andExpect(jsonPath("$[0].lessons[0].scheduled").value(true));
        schedule().andExpect(status().isOk());

        assertThat(count("select count(*) from task_item where title like 'Ôn tiếng Anh%'")).isEqualTo(3);
        assertThat(events()).containsExactly("Ôn tiếng Anh (3 bài) @ 2026-12-10 22:00");
    }

    @Test
    void deletingTheEventOrATaskLeavesTheLessonsAndTheNextRunRepairsTheEvent() throws Exception {
        modelKnows(topics("Lỗi ", 3));
        submit("ba lỗi");

        jdbc.update("delete from core_reminder");
        jdbc.update("delete from cal_event");
        assertThat(count("select count(*) from task_item where title like 'Ôn tiếng Anh%'")).isEqualTo(3);
        jdbc.update("delete from task_item where title = 'Ôn tiếng Anh: Lỗi 1'");
        notes().andExpect(jsonPath("$[0].lessons.length()").value(3));

        schedule().andExpect(status().isOk());

        assertThat(events()).containsExactly("Ôn tiếng Anh (3 bài) @ 2026-12-10 22:00");
        assertThat(count("select count(*) from task_item where title like 'Ôn tiếng Anh%'")).isEqualTo(2);
    }

    @Test
    void aLessonWithoutContentIsNotScheduledUntilItIsReady() throws Exception {
        modelKnows(topics("Lỗi ", 3), "Lỗi 3");
        submit("ba lỗi");

        notes().andExpect(jsonPath("$[0].status").value("failed"));
        assertThat(events()).containsExactly("Ôn tiếng Anh (2 bài) @ 2026-12-10 22:00");
        assertThat(count("select count(*) from task_item where title like 'Ôn tiếng Anh%'")).isEqualTo(2);

        modelKnows(topics("Lỗi ", 3));
        String id = JsonPath.read(notes().andReturn().getResponse().getContentAsString(), "$[0].id");
        mvc.perform(post("/api/v1/english/notes/" + id + "/retry").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isAccepted());

        assertThat(events()).containsExactly("Ôn tiếng Anh (3 bài) @ 2026-12-10 22:00");
        assertThat(count("select count(*) from task_item where title like 'Ôn tiếng Anh%'")).isEqualTo(3);
    }
}
