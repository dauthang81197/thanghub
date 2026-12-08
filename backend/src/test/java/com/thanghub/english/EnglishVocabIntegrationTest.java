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

/** Story 7.4: free text about words becomes flashcards; no task, no calendar event. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    "app.english.async=false"
})
class EnglishVocabIntegrationTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;
    @Autowired VocabService service;
    @MockitoBean TextGenerator ai;

    String bearer;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from eng_vocab_note");
        bearer = "Bearer " + accessToken();
        reset(ai);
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

    private void modelAnswers(String... words) throws Exception {
        List<Map<String, String>> out = new ArrayList<>();
        for (String w : words) {
            out.add(Map.of("word", w, "ipa", "/" + w + "/", "meaning", "nghĩa của " + w, "example", "I use " + w + " today."));
        }
        when(ai.generate(anyString(), anyString())).thenReturn(JSON.writeValueAsString(out));
    }

    private ResultActions submit(String text) throws Exception {
        return mvc.perform(post("/api/v1/english/vocab/notes").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("text", text))));
    }

    private ResultActions cards(String q) throws Exception {
        return mvc.perform(get("/api/v1/english/vocab/cards").param("q", q).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private ResultActions notes() throws Exception {
        return mvc.perform(get("/api/v1/english/vocab/notes").header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    @Test
    void threeWordsBecomeThreeCardsThatStayAndMakeNoTaskOrEvent() throws Exception {
        int tasks = count("select count(*) from task_item");
        int events = count("select count(*) from cal_event");
        modelAnswers("reluctant", "ubiquitous", "to cope with");

        submit("hôm nay học: reluctant, ubiquitous, to cope with").andExpect(status().isCreated());

        cards("").andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[?(@.word=='reluctant')].meaning").value("nghĩa của reluctant"))
                .andExpect(jsonPath("$[?(@.word=='reluctant')].ipa").value("/reluctant/"))
                .andExpect(jsonPath("$[?(@.word=='reluctant')].example").value("I use reluctant today."));
        notes().andExpect(jsonPath("$[0].status").value("done"));
        assertThat(count("select count(*) from task_item")).isEqualTo(tasks);
        assertThat(count("select count(*) from cal_event")).isEqualTo(events);
    }

    @Test
    void aCardIsStillMadeWhenTheModelLeavesTheReadingOut() throws Exception {
        when(ai.generate(anyString(), anyString())).thenReturn(
                "[{\"word\":\"reluctant\",\"meaning\":\"miễn cưỡng\",\"example\":\"He is reluctant.\"}]");

        submit("reluctant").andExpect(status().isCreated());

        cards("").andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].ipa").value(""));
    }

    @Test
    void theReadingCanBeCorrectedAndIsKeptWhenAnEditDoesNotSendIt() throws Exception {
        modelAnswers("reluctant");
        submit("x");
        String id = jdbc.queryForObject("select id::text from eng_card", String.class);

        mvc.perform(patch("/api/v1/english/vocab/cards/" + id).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"word\":\"reluctant\",\"ipa\":\" /rɪˈlʌktənt/ \",\"meaning\":\"ngại\",\"example\":\"e\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ipa").value("/rɪˈlʌktənt/"));
        mvc.perform(patch("/api/v1/english/vocab/cards/" + id).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"word\":\"reluctant\",\"meaning\":\"ngại\",\"example\":\"e\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ipa").value("/rɪˈlʌktənt/"));
        mvc.perform(patch("/api/v1/english/vocab/cards/" + id).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"word\":\"reluctant\",\"ipa\":\"\",\"meaning\":\"ngại\",\"example\":\"e\"}"))
                .andExpect(jsonPath("$.ipa").value(""));
    }

    @Test
    void aModelThatFailsKeepsTheNoteAndRetryMakesTheCardsOnce() throws Exception {
        when(ai.generate(anyString(), anyString())).thenThrow(new TextGenerator.Unavailable());
        submit("reluctant, ubiquitous").andExpect(status().isCreated());
        notes().andExpect(jsonPath("$[0].status").value("failed")).andExpect(jsonPath("$[0].text").value("reluctant, ubiquitous"));
        cards("").andExpect(jsonPath("$.length()").value(0));

        reset(ai);
        modelAnswers("reluctant", "ubiquitous");
        String id = JsonPath.read(notes().andReturn().getResponse().getContentAsString(), "$[0].id");
        mvc.perform(post("/api/v1/english/vocab/notes/" + id + "/retry").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isAccepted());
        cards("").andExpect(jsonPath("$.length()").value(2));

        // a second try on a half-written note must not double the cards
        jdbc.update("update eng_vocab_note set status = 'failed'");
        mvc.perform(post("/api/v1/english/vocab/notes/" + id + "/retry").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isAccepted());
        cards("").andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void aBadAnswerFromTheModelIsAFailureNotACard() throws Exception {
        when(ai.generate(anyString(), anyString())).thenReturn("[{\"word\": \"x\", \"meaning\": \"\", \"example\": \"y\"}]");
        submit("x");
        notes().andExpect(jsonPath("$[0].status").value("failed"));
        assertThat(count("select count(*) from eng_card")).isZero();
    }

    @Test
    void textWithNoWordsIsSaidSoAndMakesNoCard() throws Exception {
        when(ai.generate(anyString(), anyString())).thenReturn("[]");
        submit("hôm nay trời đẹp");
        notes().andExpect(jsonPath("$[0].status").value("empty"));
        assertThat(count("select count(*) from eng_card")).isZero();
    }

    @Test
    void searchFindsByWordOrMeaningIgnoringCaseAndTakesPercentLiterally() throws Exception {
        modelAnswers("Reluctant", "ubiquitous");
        submit("x");
        jdbc.update("update eng_card set meaning = 'miễn cưỡng' where word = 'Reluctant'");

        cards("RELUC").andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].word").value("Reluctant"));
        cards("miễn").andExpect(jsonPath("$.length()").value(1));
        cards("%").andExpect(jsonPath("$.length()").value(0));
        cards("zzz").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void aCardCanBeEditedAndDeleted() throws Exception {
        modelAnswers("reluctant", "ubiquitous");
        submit("x");
        String id = jdbc.queryForObject("select id::text from eng_card where word = 'reluctant'", String.class);

        mvc.perform(patch("/api/v1/english/vocab/cards/" + id).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"word\":\"reluctant\",\"meaning\":\"ngại\",\"example\":\"He is reluctant.\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.meaning").value("ngại"));
        assertThat(jdbc.queryForObject("select meaning from eng_card where id = ?::uuid", String.class, id)).isEqualTo("ngại");

        mvc.perform(patch("/api/v1/english/vocab/cards/" + id).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"word\":\"  \",\"meaning\":\"ngại\",\"example\":\"e\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("word"));

        mvc.perform(delete("/api/v1/english/vocab/cards/" + id).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/english/vocab/cards/" + id).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNotFound());
        cards("").andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void daysWithNewCardsAreCountedInVietnamTime() throws Exception {
        modelAnswers("a", "b", "c");
        submit("x");
        // 23:30 and 00:30 Vietnam time on two days, and a second card on the first day
        jdbc.update("update eng_card set created_at = timestamptz '2026-12-01 23:30:00+07' where word = 'a'");
        jdbc.update("update eng_card set created_at = timestamptz '2026-12-01 08:00:00+07' where word = 'b'");
        jdbc.update("update eng_card set created_at = timestamptz '2026-12-02 00:30:00+07' where word = 'c'");

        assertThat(count("select count(distinct (created_at at time zone 'Asia/Ho_Chi_Minh')::date) from eng_card"))
                .isEqualTo(2);
    }

    @Test
    void emptyOrTooLongTextIsRefusedAndAnUnfinishedNoteFailsAfterARestart() throws Exception {
        submit("   ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("text"));
        submit("x".repeat(3001)).andExpect(status().isBadRequest());
        jdbc.update("insert into eng_vocab_note (id, body, status) values (gen_random_uuid(), 'x', 'processing')");
        service.failUnfinished();
        notes().andExpect(jsonPath("$[0].status").value("failed"));
    }

    @Test
    void everyEndpointNeedsALogin() throws Exception {
        mvc.perform(get("/api/v1/english/vocab/cards")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/english/vocab/notes").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions answer(String id, String typed) throws Exception {
        return mvc.perform(post("/api/v1/english/vocab/cards/" + id + "/answer").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("answer", typed))));
    }

    @Test
    void typingAWordBackIsMarkedAndRemembered() throws Exception {
        modelAnswers("reluctant");
        submit("reluctant").andExpect(status().isCreated());
        String id = JsonPath.read(cards("").andReturn().getResponse().getContentAsString(), "$[0].id");

        answer(id, "  Reluctant. ").andExpect(status().isOk()).andExpect(jsonPath("$.correct").value(true))
                .andExpect(jsonPath("$.card.streak").value(1));
        // a second time the same day does not lengthen the run
        answer(id, "reluctant").andExpect(jsonPath("$.card.streak").value(1)).andExpect(jsonPath("$.card.rightCount").value(2));
        jdbc.update("update eng_card set answered_at = answered_at - interval '1 day'");
        answer(id, "reluctant").andExpect(jsonPath("$.card.streak").value(2));
        answer(id, "relutant").andExpect(jsonPath("$.correct").value(false)).andExpect(jsonPath("$.card.streak").value(0));
        answer(id, "").andExpect(jsonPath("$.correct").value(false));
        cards("").andExpect(jsonPath("$[0].rightCount").value(3)).andExpect(jsonPath("$[0].wrongCount").value(2))
                .andExpect(jsonPath("$[0].answeredAt").isNotEmpty());
        answer(UUID.randomUUID().toString(), "x").andExpect(status().isNotFound());

        // changing the word starts over
        mvc.perform(patch("/api/v1/english/vocab/cards/" + id).header(HttpHeaders.AUTHORIZATION, bearer).contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(Map.of("word", "eager", "meaning", "háo hức", "example", "I am eager."))))
                .andExpect(jsonPath("$.wrongCount").value(0)).andExpect(jsonPath("$.answeredAt").isEmpty());
    }
}
