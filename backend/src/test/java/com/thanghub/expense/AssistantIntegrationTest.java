package com.thanghub.expense;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

/** The chat against a stand-in model: what the server does with each kind of answer. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class AssistantIntegrationTest {
    private static final String URL = "/api/v1/expense/assistant/messages";
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean AssistantModel model;

    String bearer;

    @BeforeEach
    void loginAndCleanUp() throws Exception {
        jdbc.update("delete from expense_alert_dismissal");
        jdbc.update("delete from expense_budget");
        jdbc.update("delete from expense_entry");
        jdbc.update("delete from core_category");
        jdbc.update("delete from expense_chat_message");
        when(model.configured()).thenReturn(true);
        bearer = "Bearer " + accessToken();
    }

    private String accessToken() throws Exception {
        Instant now = Instant.now();
        OidcIdToken idToken = OidcIdToken.withTokenValue("t")
                .claim("sub", "g-owner").claim("email", "owner@example.com").claim("email_verified", true)
                .claim("name", "Owner").issuedAt(now).expiresAt(now.plusSeconds(3600)).build();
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

    private ResultActions send(String id, String text, String imageType, byte[] image) throws Exception {
        String json = "{\"id\":" + quote(id) + ",\"text\":" + quote(text) + ",\"imageType\":" + quote(imageType)
                + ",\"imageData\":" + quote(image == null ? null : Base64.getEncoder().encodeToString(image)) + "}";
        return mvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions send(String text) throws Exception {
        return send(UUID.randomUUID().toString(), text, null, null);
    }

    private ResultActions getAuthed(String url) throws Exception {
        return mvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private static String quote(String s) {
        return s == null ? "null" : "\"" + s + "\"";
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private void answers(String reply, AssistantModel.Proposal... proposals) {
        when(model.read(any())).thenReturn(new AssistantModel.Answer(reply, List.of(proposals)));
    }

    private static AssistantModel.Proposal spend(String amount, String date, String category, String note) {
        return new AssistantModel.Proposal("expense", amount, date, category, note);
    }

    private static String today() {
        return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString();
    }

    private void nothingRecorded() {
        assertThat(count("expense_entry")).isZero();
        assertThat(count("core_category")).isZero();
        assertThat(count("expense_chat_message")).isZero();
    }

    @Test
    void oneExpenseIsRecordedTodayWithANewCategoryNamedInTheReply() throws Exception {
        answers("", spend("45000", "", "Ăn uống", "ăn phở"));
        send("ăn phở 45k")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.entries[0].entry.amount").value("45000.00"))
                .andExpect(jsonPath("$.entries[0].entry.date").value(today()))
                .andExpect(jsonPath("$.entries[0].entry.note").value("ăn phở"))
                .andExpect(jsonPath("$.entries[0].entry.categoryName").value("Ăn uống"))
                .andExpect(jsonPath("$.reply").value("Đã ghi 1 khoản. Đã tạo danh mục mới: Ăn uống."));
        assertThat(count("expense_entry")).isEqualTo(1);
    }

    @Test
    void severalEntriesAndIncomeShareAnExistingCategoryWhateverTheCase() throws Exception {
        answers("", spend("50000", "2026-12-03", "Đi lại", "xăng"));
        send("hôm qua xăng 50k").andExpect(status().isCreated());
        answers("", spend("1200000", "2026-12-03", "ĐI LẠI", "cà phê"),
                new AssistantModel.Proposal("income", "15000000", "", "Lương", "lương"));
        send("cà phê 1tr2, nhận lương 15tr")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.entries.length()").value(2))
                .andExpect(jsonPath("$.entries[0].entry.date").value("2026-12-03"))
                .andExpect(jsonPath("$.entries[1].entry.kind").value("income"))
                .andExpect(jsonPath("$.reply").value("Đã ghi 2 khoản. Đã tạo danh mục mới: Lương."));
        assertThat(count("core_category")).isEqualTo(2);
        ArgumentCaptor<AssistantModel.Request> asked = ArgumentCaptor.forClass(AssistantModel.Request.class);
        verify(model, times(2)).read(asked.capture());
        assertThat(asked.getValue().categories()).containsExactly("Đi lại");
        assertThat(asked.getValue().today()).hasToString(today());
    }

    @Test
    void pictureReachesTheModelAndStaysInTheHistory() throws Exception {
        answers("", spend("230000", "2026-12-01", "Ăn uống", "Quán Ngon"));
        String id = UUID.randomUUID().toString();
        send(id, null, "image/jpeg", JPEG)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hasImage").value(true))
                .andExpect(jsonPath("$.entries[0].entry.amount").value("230000.00"));
        getAuthed(URL + "/" + id + "/image")
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(content().bytes(JPEG));
        getAuthed(URL)
                .andExpect(jsonPath("$.messages[0].id").value(id))
                .andExpect(jsonPath("$.messages[0].hasImage").value(true))
                .andExpect(jsonPath("$.hasMore").value(false));
    }

    @Test
    void anAnswerWithoutEntriesRecordsNothingButKeepsTheExchange() throws Exception {
        answers("Bạn chi bao nhiêu? Gửi lại cả câu nhé.");
        send("đi ăn")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.entries.length()").value(0))
                .andExpect(jsonPath("$.reply").value("Bạn chi bao nhiêu? Gửi lại cả câu nhé."));
        assertThat(count("expense_entry")).isZero();
        assertThat(count("expense_chat_message")).isEqualTo(1);
    }

    @Test
    void anArchivedCategoryStopsTheWholeMessage() throws Exception {
        answers("", spend("1000", "", "Cũ", "a"));
        send("a 1k");
        jdbc.update("update core_category set archived = true");
        answers("", spend("2000", "", "Mới", "b"), spend("3000", "", "cũ", "c"));
        send("b 2k, c 3k")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.entries.length()").value(0))
                .andExpect(jsonPath("$.reply", org.hamcrest.Matchers.containsString("đang lưu trữ")));
        assertThat(count("expense_entry")).isEqualTo(1);
        assertThat(count("core_category")).isEqualTo(1);
    }

    @Test
    void oneBadProposalRollsEverythingBack() throws Exception {
        AssistantModel.Proposal good = spend("1000", "", "Ăn uống", "ok");
        for (AssistantModel.Proposal bad : List.of(spend("-5", "", "Khác", "x"),
                spend("45.000", "", "Khác", "x"), spend("45,5", "", "Khác", "x"), spend("0", "", "Khác", "x"), spend("5", "hôm qua", "Khác", "x"),
                spend("5", "", " ", "x"), spend("5", "", "d".repeat(101), "x"),
                new AssistantModel.Proposal("loan", "5", "", "Khác", "x"))) {
            answers("", good, bad);
            send("hai khoản")
                    .andExpect(status().isBadGateway())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
            nothingRecorded();
        }
    }

    @Test
    void aResendThatLosesTheRaceForANewCategoryGetsTheFirstResult() throws Exception {
        String id = UUID.randomUUID().toString();
        when(model.read(any())).thenAnswer(call -> {
            // While this request waits for the model, the first one commits the category and the exchange.
            jdbc.update("insert into core_category (id, name, archived, created_at) values (?, 'Ăn uống', false, now())",
                    UUID.randomUUID());
            jdbc.update("insert into expense_chat_message (id, text, reply, created_at) values (?, 'a 1k', 'xong', now())",
                    UUID.fromString(id));
            return new AssistantModel.Answer("", List.of(spend("1000", "2026-13-99", "Khác", "a")));
        });
        send(id, "a 1k", null, null).andExpect(status().isCreated()).andExpect(jsonPath("$.reply").value("xong"));
        assertThat(count("expense_entry")).isZero();
    }

    @Test
    void modelFailureIs502AndNothingIsKept() throws Exception {
        when(model.read(any())).thenThrow(new AssistantModel.Unavailable("Trợ lý AI từ chối đọc nội dung này."));
        send("ăn 1k")
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("Trợ lý AI từ chối đọc nội dung này."));
        nothingRecorded();
    }

    @Test
    void missingKeyIs503() throws Exception {
        when(model.configured()).thenReturn(false);
        send("ăn 1k").andExpect(status().isServiceUnavailable());
        verify(model, never()).read(any());
        nothingRecorded();
    }

    @Test
    void badInputIsRefusedBeforeTheModelIsAsked() throws Exception {
        send("   ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("text"));
        send("x".repeat(2001)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("text"));
        send("not-a-uuid", "a", null, null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("id"));
        String id = UUID.randomUUID().toString();
        send(id, null, "image/jpeg", "%PDF-1.7".getBytes())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("image"));
        send(id, null, "image/png", JPEG)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("image"));
        byte[] huge = new byte[4 * 1024 * 1024 + 1];
        System.arraycopy(JPEG, 0, huge, 0, JPEG.length);
        send(id, null, "image/jpeg", huge)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("image"));
        verify(model, never()).read(any());
        nothingRecorded();
    }

    @Test
    void theSameMessageSentTwiceIsRecordedOnce() throws Exception {
        answers("", spend("1000", "", "Ăn uống", "a"));
        String id = UUID.randomUUID().toString();
        send(id, "a 1k", null, null).andExpect(status().isCreated());
        send(id, "a 1k", null, null).andExpect(status().isCreated()).andExpect(jsonPath("$.entries.length()").value(1));
        verify(model, times(1)).read(any());
        assertThat(count("expense_entry")).isEqualTo(1);
    }

    @Test
    void historyShowsEntriesAsTheyAreNowAndSaysWhenOneIsGone() throws Exception {
        answers("", spend("1000", "", "Ăn uống", "a"), spend("2000", "", "Ăn uống", "b"));
        String body = send("a 1k, b 2k").andReturn().getResponse().getContentAsString();
        String first = JsonPath.read(body, "$.entries[0].id");
        mvc.perform(delete("/api/v1/expense/entries/" + first).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        jdbc.update("update expense_entry set amount = 2500");
        getAuthed(URL)
                .andExpect(jsonPath("$.messages[0].text").value("a 1k, b 2k"))
                .andExpect(jsonPath("$.messages[0].entries[0].entry").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.messages[0].entries[1].entry.amount").value("2500.00"));
    }

    @Test
    void historyIsPagedOldestFirst() throws Exception {
        for (int i = 0; i < 52; i++) {
            jdbc.update("insert into expense_chat_message (id, text, reply, created_at) values (?, ?, 'ok', "
                    + "timestamptz '2026-12-01' + make_interval(mins => ?))", UUID.randomUUID(), "tin " + i, i);
        }
        String body = getAuthed(URL)
                .andExpect(jsonPath("$.messages.length()").value(50))
                .andExpect(jsonPath("$.messages[0].text").value("tin 2"))
                .andExpect(jsonPath("$.messages[49].text").value("tin 51"))
                .andExpect(jsonPath("$.hasMore").value(true))
                .andReturn().getResponse().getContentAsString();
        String oldest = JsonPath.read(body, "$.messages[0].id");
        getAuthed(URL + "?before=" + oldest)
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.messages[0].text").value("tin 0"))
                .andExpect(jsonPath("$.hasMore").value(false));
    }

    @Test
    void theChatNeedsASignIn() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(get(URL + "/" + UUID.randomUUID() + "/image")).andExpect(status().isUnauthorized());
    }
}
