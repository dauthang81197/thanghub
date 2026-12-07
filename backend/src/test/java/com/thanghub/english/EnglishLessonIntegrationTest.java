package com.thanghub.english;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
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
import jakarta.servlet.http.Cookie;
import java.time.Instant;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Story 7.1: notes about mistakes and the lessons the model writes for them. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    "app.english.async=false"
})
class EnglishLessonIntegrationTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;
    @Autowired EnglishService service;
    @MockitoBean TextGenerator ai;

    String bearer;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from eng_note");
        jdbc.update("delete from eng_session");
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

    private ResultActions submit(String text) throws Exception {
        return mvc.perform(post("/api/v1/english/notes").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("text", text))));
    }

    private ResultActions notes() throws Exception {
        return mvc.perform(get("/api/v1/english/notes").header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private static String lessonJson(String topic, int questions) throws Exception {
        List<Map<String, Object>> qs = new ArrayList<>();
        for (int i = 0; i < questions; i++) {
            qs.add(Map.of("prompt", "Câu " + i, "options", List.of("a" + i, "b" + i, "c" + i, "d" + i),
                    "correctIndex", i % 4, "explanation", "Vì " + i));
        }
        return JSON.writeValueAsString(Map.of("topic", topic, "explanation", "Dùng quá khứ phân từ sau have",
                "formula", "S + have/has + V3", "tips", "Đừng dùng V2 sau have",
                "examples", List.of(Map.of("wrong", "I have went", "right", "I have gone")), "questions", qs));
    }

    /** The model splits any note into these mistakes and writes a good lesson for each. */
    private void modelKnows(String... topics) throws Exception {
        reset(ai);
        when(ai.generate(anyString(), anyString())).thenAnswer(call -> {
            String system = call.getArgument(0);
            String user = call.getArgument(1);
            if (system.contains("mảng JSON")) {
                return JSON.writeValueAsString(List.of(topics));
            }
            for (String topic : topics) {
                if (user.contains("<loi>\n" + topic)) {
                    return lessonJson(topic, 10);
                }
            }
            throw new TextGenerator.Unavailable();
        });
    }

    @Test
    void threeMistakesBecomeThreeCompleteLessonsThatSurviveAReload() throws Exception {
        modelKnows("have went", "don't like", "I'm agree");
        submit("I have went to school. He don't like coffee. I'm agree with you")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("processing"));
        notes().andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("done"))
                .andExpect(jsonPath("$[0].lessons.length()").value(3))
                .andExpect(jsonPath("$[0].lessons[0].status").value("ready"));
        String list = notes().andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(list, "$[0].lessons[0].id");
        mvc.perform(get("/api/v1/english/lessons/" + id).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.topic").value("have went"))
                .andExpect(jsonPath("$.formula").value("S + have/has + V3"))
                .andExpect(jsonPath("$.examples[0].right").value("I have gone"))
                .andExpect(jsonPath("$.questions.length()").value(10))
                .andExpect(jsonPath("$.questions[1].options.length()").value(4))
                .andExpect(jsonPath("$.questions[1].correctIndex").doesNotExist())
                .andExpect(jsonPath("$.questions[1].explanation").doesNotExist())
                .andExpect(jsonPath("$.passed").value(false));
    }

    @Test
    void aLessonWithTheWrongShapeIsNotKeptAndTheNoteCanBeRetried() throws Exception {
        when(ai.generate(anyString(), anyString())).thenAnswer(call -> {
            String system = call.getArgument(0);
            return system.contains("mảng JSON") ? "[\"have went\"]" : lessonJson("have went", 8);
        });
        submit("I have went").andExpect(status().isCreated());
        notes().andExpect(jsonPath("$[0].status").value("failed"))
                .andExpect(jsonPath("$[0].lessons[0].status").value("pending"));
        assertThat(jdbc.queryForObject("select count(*) from eng_question", Integer.class)).isZero();

        modelKnows("have went");
        String id = JsonPath.read(notes().andReturn().getResponse().getContentAsString(), "$[0].id");
        mvc.perform(post("/api/v1/english/notes/" + id + "/retry").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isAccepted());
        notes().andExpect(jsonPath("$[0].status").value("done"))
                .andExpect(jsonPath("$[0].lessons.length()").value(1))
                .andExpect(jsonPath("$[0].lessons[0].status").value("ready"));
        assertThat(jdbc.queryForObject("select count(*) from eng_question", Integer.class)).isEqualTo(10);
    }

    @Test
    void aQuestionWithoutASingleRightAnswerRejectsTheLesson() throws Exception {
        String bad = lessonJson("x", 10).replace("\"correctIndex\":0", "\"correctIndex\":7");
        when(ai.generate(anyString(), anyString())).thenAnswer(call ->
                ((String) call.getArgument(0)).contains("mảng JSON") ? "[\"x\"]" : bad);
        submit("x").andExpect(status().isCreated());
        notes().andExpect(jsonPath("$[0].status").value("failed"));
        assertThat(jdbc.queryForObject("select count(*) from eng_question", Integer.class)).isZero();
    }

    @Test
    void whenTheModelIsDownTheNoteIsKeptAndRetryDoesNotDuplicateLessons() throws Exception {
        when(ai.generate(anyString(), anyString())).thenThrow(new TextGenerator.Unavailable());
        submit("I have went to school").andExpect(status().isCreated());
        notes().andExpect(jsonPath("$[0].status").value("failed"))
                .andExpect(jsonPath("$[0].text").value("I have went to school"))
                .andExpect(jsonPath("$[0].lessons.length()").value(0));

        modelKnows("have went");
        String id = JsonPath.read(notes().andReturn().getResponse().getContentAsString(), "$[0].id");
        mvc.perform(post("/api/v1/english/notes/" + id + "/retry").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isAccepted());
        mvc.perform(post("/api/v1/english/notes/" + id + "/retry").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isConflict());
        notes().andExpect(jsonPath("$[0].status").value("done")).andExpect(jsonPath("$[0].lessons.length()").value(1));
    }

    @Test
    void aNoteWithNoMistakeMakesNoLesson() throws Exception {
        when(ai.generate(anyString(), anyString())).thenReturn("[]");
        submit("hôm nay trời đẹp").andExpect(status().isCreated());
        notes().andExpect(jsonPath("$[0].status").value("empty")).andExpect(jsonPath("$[0].lessons.length()").value(0));
        assertThat(jdbc.queryForObject("select count(*) from eng_lesson", Integer.class)).isZero();
    }

    @Test
    void emptyOrTooLongNotesAreRefusedWithTheFieldAndNothingIsSaved() throws Exception {
        submit("   ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("text"));
        submit("x".repeat(3001)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("text"));
        assertThat(jdbc.queryForObject("select count(*) from eng_note", Integer.class)).isZero();
    }

    @Test
    void aNoteLeftProcessingByARestartBecomesFailedSoItCanBeRetried() throws Exception {
        jdbc.update("insert into eng_note (id, body, status) values (gen_random_uuid(), 'x', 'processing')");
        service.failUnfinished();
        notes().andExpect(jsonPath("$[0].status").value("failed"));
        modelKnows("x");
        String id = JsonPath.read(notes().andReturn().getResponse().getContentAsString(), "$[0].id");
        mvc.perform(post("/api/v1/english/notes/" + id + "/retry").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isAccepted());
        notes().andExpect(jsonPath("$[0].status").value("done"));
    }

    @Test
    void everyEndpointNeedsALogin() throws Exception {
        mvc.perform(get("/api/v1/english/notes")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/english/notes").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"x\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/english/lessons/00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void daysWithARecordAreCountedInVietnamTime() throws Exception {
        modelKnows("have went");
        submit("I have went").andExpect(status().isCreated());
        // Two more records, a day apart in Vietnam time (23:30 and 00:30 across the UTC midnight).
        jdbc.update("update eng_note set created_at = '2026-12-01T16:30:00Z'");
        jdbc.update("update eng_lesson set created_at = '2026-12-01T17:30:00Z'");
        Integer days = jdbc.queryForObject("""
                select count(distinct d) from (
                  select (created_at at time zone 'Asia/Ho_Chi_Minh')::date d from eng_note
                  union all
                  select (created_at at time zone 'Asia/Ho_Chi_Minh')::date from eng_lesson) t""", Integer.class);
        assertThat(days).isEqualTo(2);
    }
}
