package com.thanghub.english;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.assistant.TextGenerator;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Story 7.3: the quiz marks on the server, and a review task is finished by passing it, not by hand. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    "app.english.async=false",
    "app.reminders.initial-delay-ms=86400000"
})
class EnglishQuizIntegrationTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    static final String NOT_STARTED = "019b0000-0000-7000-8000-000000000001";
    static final String IN_PROGRESS = "019b0000-0000-7000-8000-000000000002";
    static final String DONE = "019b0000-0000-7000-8000-000000000003";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;
    @Autowired EnglishLessonRepository lessons;
    @MockitoBean TextGenerator ai;

    String bearer;
    String lessonId;
    String taskId;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from eng_note");
        jdbc.update("delete from eng_session");
        jdbc.update("delete from task_item where title like 'Ôn tiếng Anh%'");
        jdbc.update("delete from core_reminder");
        jdbc.update("delete from cal_event");
        bearer = "Bearer " + accessToken();
        reset(ai);
        when(ai.generate(anyString(), anyString())).thenAnswer(call -> {
            String system = call.getArgument(0);
            return system.contains("mảng JSON") ? "[\"have went\"]" : lessonJson();
        });
        mvc.perform(post("/api/v1/english/notes").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"I have went\"}"))
                .andExpect(status().isCreated());
        lessonId = jdbc.queryForObject("select id::text from eng_lesson", String.class);
        taskId = jdbc.queryForObject("select id::text from task_item where title like 'Ôn tiếng Anh%'", String.class);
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

    private static String lessonJson() throws Exception {
        return lessonJson("S + V");
    }

    private static String lessonJson(String formula) throws Exception {
        List<Map<String, Object>> qs = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            qs.add(Map.of("prompt", "Câu " + i, "options", List.of("a", "b", "c", "d"),
                    "correctIndex", i % 4, "explanation", "Vì " + i));
        }
        return JSON.writeValueAsString(Map.of("topic", "have went", "explanation", "Giải thích", "formula", formula,
                "tips", "Lưu ý", "examples", List.of(Map.of("wrong", "x", "right", "y")), "questions", qs));
    }

    /** Answers with the first {@code right} questions correct and the rest wrong. */
    private static List<Integer> answers(int right) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            out.add(i < right ? i % 4 : (i % 4 + 1) % 4);
        }
        return out;
    }

    private ResultActions attempt(Object answers) throws Exception {
        return mvc.perform(post("/api/v1/english/lessons/" + lessonId + "/attempts")
                .header(HttpHeaders.AUTHORIZATION, bearer).contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(Map.of("answers", answers))));
    }

    private ResultActions setStatus(String task, String status) throws Exception {
        return mvc.perform(patch("/api/v1/task/tasks/" + task).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + status + "\"}"));
    }

    private String statusOf(String task) {
        return jdbc.queryForObject("select status_id::text from task_item where id = ?::uuid", String.class, task);
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    @Test
    void sevenOutOfTenFailsShowsTheRightAnswersAndLeavesTheTask() throws Exception {
        attempt(answers(7)).andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(7)).andExpect(jsonPath("$.total").value(10))
                .andExpect(jsonPath("$.passed").value(false))
                .andExpect(jsonPath("$.results.length()").value(10))
                .andExpect(jsonPath("$.results[9].correctIndex").value(1))
                .andExpect(jsonPath("$.results[9].explanation").value("Vì 9"));
        assertThat(statusOf(taskId)).isEqualTo(NOT_STARTED);
        assertThat(count("select count(*) from eng_attempt where passed = false and score = 7")).isEqualTo(1);
    }

    @Test
    void retakingAndPassingFinishesTheTaskAndKeepsEveryScore() throws Exception {
        attempt(answers(7)).andExpect(jsonPath("$.passed").value(false));
        attempt(answers(8)).andExpect(jsonPath("$.passed").value(true)).andExpect(jsonPath("$.taskDone").value(true));
        attempt(answers(9)).andExpect(jsonPath("$.taskDone").value(true));

        assertThat(statusOf(taskId)).isEqualTo(DONE);
        assertThat(count("select count(*) from eng_lesson where task_done_at is not null")).isEqualTo(1);
        assertThat(count("select count(*) from eng_attempt")).isEqualTo(3);
        mvc.perform(get("/api/v1/english/lessons/" + lessonId).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$.passed").value(true)).andExpect(jsonPath("$.bestScore").value(9))
                .andExpect(jsonPath("$.attempts").value(3));
        mvc.perform(get("/api/v1/english/notes").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$[0].lessons[0].passed").value(true))
                .andExpect(jsonPath("$[0].lessons[0].bestScore").value(9));
    }

    @Test
    void aReviewTaskCannotBeSetDoneByHandUntilTheQuizIsPassed() throws Exception {
        setStatus(taskId, DONE).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("status"));
        assertThat(statusOf(taskId)).isEqualTo(NOT_STARTED);
        setStatus(taskId, IN_PROGRESS).andExpect(status().isOk());

        attempt(answers(10)).andExpect(jsonPath("$.passed").value(true));
        setStatus(taskId, NOT_STARTED).andExpect(status().isOk());
        setStatus(taskId, DONE).andExpect(status().isOk());
    }

    @Test
    void anOrdinaryTaskStillGoesToDone() throws Exception {
        String body = mvc.perform(post("/api/v1/task/tasks").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Việc thường\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String other = JsonPath.read(body, "$.id");
        try {
            setStatus(other, DONE).andExpect(status().isOk());
        } finally {
            jdbc.update("delete from task_item where id = ?::uuid", other);
        }
    }

    @Test
    void anAnswerSheetOfTheWrongShapeIsRefusedAndNotSaved() throws Exception {
        attempt(answers(10).subList(0, 9)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("answers"));
        List<Integer> outOfRange = answers(10);
        outOfRange.set(3, 5);
        attempt(outOfRange).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/english/lessons/" + UUID.randomUUID() + "/attempts")
                .header(HttpHeaders.AUTHORIZATION, bearer).contentType(MediaType.APPLICATION_JSON)
                .content("{\"answers\":[0]}")).andExpect(status().isNotFound());
        assertThat(count("select count(*) from eng_attempt")).isZero();
    }

    @Test
    void passingStillCountsWhenTheTaskIsGone() throws Exception {
        jdbc.update("delete from task_item where id = ?::uuid", taskId);

        attempt(answers(9)).andExpect(status().isOk()).andExpect(jsonPath("$.passed").value(true));

        assertThat(count("select count(*) from eng_lesson where passed_at is not null")).isEqualTo(1);
    }

    @Test
    void aTaskMadeAfterThePassIsBornFinished() throws Exception {
        jdbc.update("delete from task_item where id = ?::uuid", taskId);
        jdbc.update("update eng_lesson set task_id = null");
        attempt(answers(10)).andExpect(jsonPath("$.passed").value(true));

        mvc.perform(post("/api/v1/english/schedule").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk());

        String made = jdbc.queryForObject("select id::text from task_item where title like 'Ôn tiếng Anh%'", String.class);
        assertThat(statusOf(made)).isEqualTo(DONE);
    }

    @Test
    void aLinkAlreadyMadeIsNotMovedByALaterAssignment() throws Exception {
        UUID id = UUID.fromString(lessonId);
        String session = jdbc.queryForObject("select session_id::text from eng_lesson", String.class);
        attempt(answers(10)).andExpect(jsonPath("$.passed").value(true));

        assertThat(lessons.assignSession(id, UUID.randomUUID())).isZero();

        assertThat(jdbc.queryForObject("select session_id::text from eng_lesson", String.class)).isEqualTo(session);
        assertThat(count("select count(*) from eng_lesson where passed_at is not null")).isEqualTo(1);
    }

    @Test
    void aPassAndLinksMadeWhileTheModelIsWritingSurviveTheRewrite() throws Exception {
        String task = taskId;
        when(ai.generate(anyString(), anyString())).thenAnswer(inv -> {
            jdbc.update("update eng_lesson set passed_at = now(), task_done_at = now()");
            return lessonJson("S + have + V3");
        });
        // a lesson passed in the middle is refused at the claim; here the pass lands during the call
        regenerate(lessonId).andExpect(status().isAccepted());

        assertThat(count("select count(*) from eng_lesson where passed_at is not null and task_done_at is not null"))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select task_id::text from eng_lesson", String.class)).isEqualTo(task);
        assertThat(count("select count(*) from eng_lesson where version = 2")).isEqualTo(1);
    }

    @Test
    void anAnswerSheetForAnOlderVersionOfTheLessonIsRefused() throws Exception {
        mvc.perform(post("/api/v1/english/lessons/" + lessonId + "/attempts").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("answers", answers(10), "version", 0))))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/v1/english/lessons/" + lessonId + "/attempts").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("answers", answers(10), "version", 1))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.passed").value(true));
        assertThat(count("select count(*) from eng_attempt")).isEqualTo(1);
    }

    @Test
    void aTaskThatWasDeletedOrMovedByHandIsNotTouchedAgainByTheRetry() throws Exception {
        jdbc.update("update task_option set done = false where id = ?::uuid", DONE);
        attempt(answers(10)).andExpect(jsonPath("$.taskDone").value(false));
        jdbc.update("update task_option set done = true where id = ?::uuid", DONE);
        jdbc.update("update task_item set status_id = ?::uuid where id = ?::uuid", IN_PROGRESS, taskId);
        jdbc.update("update task_option set done = true where id = ?::uuid", IN_PROGRESS);
        jdbc.update("update task_option set position = -5 where id = ?::uuid", IN_PROGRESS);
        try {
            mvc.perform(post("/api/v1/english/schedule").header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isOk());
            // already in a finished status: left where the owner put it
            assertThat(statusOf(taskId)).isEqualTo(IN_PROGRESS);
            assertThat(count("select count(*) from eng_lesson where task_done_at is not null")).isEqualTo(1);
        } finally {
            jdbc.update("update task_option set done = false, position = 2 where id = ?::uuid", IN_PROGRESS);
        }
    }

    @Test
    void aDeletedTaskStopsBeingRetried() throws Exception {
        jdbc.update("update task_option set done = false where id = ?::uuid", DONE);
        attempt(answers(10)).andExpect(jsonPath("$.taskDone").value(false));
        jdbc.update("update task_option set done = true where id = ?::uuid", DONE);
        jdbc.update("delete from task_item where id = ?::uuid", taskId);

        mvc.perform(post("/api/v1/english/schedule").header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isOk());

        assertThat(count("select count(*) from eng_lesson where task_done_at is not null")).isEqualTo(1);
    }

    @Test
    void aLessonWhoseNoteIsBeingProcessedIsNotRewritten() throws Exception {
        jdbc.update("update eng_note set status = 'processing'");
        regenerate(lessonId).andExpect(status().isConflict());
        assertThat(count("select count(*) from eng_lesson where regenerating")).isZero();
    }

    @Test
    void whenNoStatusIsFinishedThePassStandsAndALaterScheduleFinishesTheTask() throws Exception {
        jdbc.update("update task_option set done = false where id = ?::uuid", DONE);
        try {
            attempt(answers(10)).andExpect(jsonPath("$.passed").value(true)).andExpect(jsonPath("$.taskDone").value(false));
            assertThat(statusOf(taskId)).isEqualTo(NOT_STARTED);
        } finally {
            jdbc.update("update task_option set done = true where id = ?::uuid", DONE);
        }

        mvc.perform(post("/api/v1/english/schedule").header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isOk());

        assertThat(statusOf(taskId)).isEqualTo(DONE);
        assertThat(count("select count(*) from eng_lesson where task_done_at is not null")).isEqualTo(1);
    }

    @Test
    void deletingAStatusIntoADoneOneCannotFinishAReviewTaskByTheBackDoor() throws Exception {
        String temp = UUID.randomUUID().toString();
        jdbc.update("insert into task_option (id, property, name, color, position, done) values (?::uuid, 'status', 'Tạm', 'gray', 99, false)", temp);
        jdbc.update("update task_item set status_id = ?::uuid where id = ?::uuid", temp, taskId);
        try {
            mvc.perform(delete("/api/v1/task/options/" + temp).param("replacement", DONE)
                    .header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isConflict());
            assertThat(statusOf(taskId)).isEqualTo(temp);

            mvc.perform(delete("/api/v1/task/options/" + temp).param("replacement", IN_PROGRESS)
                    .header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isNoContent());
            assertThat(statusOf(taskId)).isEqualTo(IN_PROGRESS);
        } finally {
            jdbc.update("delete from task_option where id = ?::uuid", temp);
        }
    }

    @Test
    void markingAStatusAsFinishedIsRefusedWhileAReviewTaskSitsInIt() throws Exception {
        setStatus(taskId, IN_PROGRESS).andExpect(status().isOk());

        mvc.perform(patch("/api/v1/task/options/" + IN_PROGRESS).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"done\":true}")).andExpect(status().isConflict());

        assertThat(count("select count(*) from task_option where id = '" + IN_PROGRESS + "' and done")).isZero();
    }

    private ResultActions regenerate(String id) throws Exception {
        return mvc.perform(post("/api/v1/english/lessons/" + id + "/regenerate").header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private ResultActions lesson() throws Exception {
        return mvc.perform(get("/api/v1/english/lessons/" + lessonId).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    @Test
    void aLessonWithAWrongKeyCanBeWrittenAgainKeepingItsTaskScoresAndSchedule() throws Exception {
        attempt(answers(3)).andExpect(jsonPath("$.passed").value(false));
        String taskBefore = jdbc.queryForObject("select task_id::text from eng_lesson", String.class);
        String sessionBefore = jdbc.queryForObject("select session_id::text from eng_lesson", String.class);
        lesson().andExpect(jsonPath("$.version").value(1)).andExpect(jsonPath("$.formula").value("S + V"));

        when(ai.generate(anyString(), anyString())).thenReturn(lessonJson("S + have + V3"));
        regenerate(lessonId).andExpect(status().isAccepted());

        lesson().andExpect(jsonPath("$.version").value(2)).andExpect(jsonPath("$.formula").value("S + have + V3"))
                .andExpect(jsonPath("$.regenerating").value(false)).andExpect(jsonPath("$.questions.length()").value(10))
                .andExpect(jsonPath("$.attempts").value(1));
        assertThat(jdbc.queryForObject("select task_id::text from eng_lesson", String.class)).isEqualTo(taskBefore);
        assertThat(jdbc.queryForObject("select session_id::text from eng_lesson", String.class)).isEqualTo(sessionBefore);
        assertThat(count("select count(*) from eng_question")).isEqualTo(10);
        attempt(answers(10)).andExpect(jsonPath("$.passed").value(true));
        assertThat(statusOf(taskId)).isEqualTo(DONE);
    }

    @Test
    void whenTheModelFailsTheOldLessonStaysAndTheLockStays() throws Exception {
        when(ai.generate(anyString(), anyString())).thenThrow(new TextGenerator.Unavailable());

        regenerate(lessonId).andExpect(status().isAccepted());

        lesson().andExpect(jsonPath("$.version").value(1)).andExpect(jsonPath("$.formula").value("S + V"))
                .andExpect(jsonPath("$.regenerating").value(false)).andExpect(jsonPath("$.questions.length()").value(10))
                .andExpect(jsonPath("$.status").value("ready")).andExpect(jsonPath("$.passed").value(false));
        setStatus(taskId, DONE).andExpect(status().is4xxClientError());
        attempt(answers(10)).andExpect(jsonPath("$.passed").value(true));
        regenerate(lessonId).andExpect(status().isConflict());
        lesson().andExpect(jsonPath("$.regenerating").value(false));
    }

    @Test
    void aPassedAPendingOrAnAlreadyRewritingLessonIsNotRewritten() throws Exception {
        jdbc.update("update eng_lesson set regenerating = true");
        regenerate(lessonId).andExpect(status().isConflict());
        attempt(answers(10)).andExpect(status().isConflict());
        jdbc.update("update eng_lesson set regenerating = false");

        attempt(answers(10)).andExpect(jsonPath("$.passed").value(true));
        regenerate(lessonId).andExpect(status().isConflict());

        jdbc.update("update eng_lesson set passed_at = null, status = 'pending'");
        regenerate(lessonId).andExpect(status().isConflict());
        regenerate(UUID.randomUUID().toString()).andExpect(status().isNotFound());
    }

    @Test
    void theQuizEndpointNeedsALogin() throws Exception {
        mvc.perform(post("/api/v1/english/lessons/" + lessonId + "/attempts")
                .contentType(MediaType.APPLICATION_JSON).content("{\"answers\":[]}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/english/lessons/" + lessonId + "/regenerate")).andExpect(status().isUnauthorized());
    }
}
