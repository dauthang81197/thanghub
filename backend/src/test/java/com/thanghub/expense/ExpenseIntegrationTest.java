package com.thanghub.expense;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class ExpenseIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;

    String bearer;

    @BeforeEach
    void loginAndCleanUp() throws Exception {
        jdbc.update("delete from expense_entry");
        jdbc.update("delete from core_category");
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

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions getJson(String url) throws Exception {
        return mvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private String category(String name) throws Exception {
        String body = postJson("/api/v1/categories", "{\"name\":\"" + name + "\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private ResultActions entry(String kind, String amount, String date, String categoryId, String note)
            throws Exception {
        String json = "{\"kind\":" + quote(kind) + ",\"amount\":" + quote(amount) + ",\"date\":" + quote(date)
                + ",\"categoryId\":" + quote(categoryId) + ",\"note\":" + quote(note) + "}";
        return postJson("/api/v1/expense/entries", json);
    }

    private static String quote(String s) {
        return s == null ? "null" : "\"" + s + "\"";
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    @Test
    void createdCategoryIsListedAndKept_AC1() throws Exception {
        category("Ăn uống");
        getJson("/api/v1/categories")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Ăn uống"));
    }

    @Test
    void blankOrDuplicateCategoryNameIsRejectedNamingTheField_AC1() throws Exception {
        category("Ăn uống");
        postJson("/api/v1/categories", "{\"name\":\"  \"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.field").value("name"));
        postJson("/api/v1/categories", "{\"name\":\"ĂN UỐNG\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.field").value("name"));
        assertThat(count("core_category")).isEqualTo(1);
    }

    @Test
    void expenseShowsInThatMonthsList_AC2() throws Exception {
        String cat = category("Ăn uống");
        entry("expense", "50000", "2026-12-02", cat, "phở")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value("50000.00"));

        getJson("/api/v1/expense/entries?month=2026-12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].kind").value("expense"))
                .andExpect(jsonPath("$[0].amount").value("50000.00"))
                .andExpect(jsonPath("$[0].date").value("2026-12-02"))
                .andExpect(jsonPath("$[0].categoryName").value("Ăn uống"))
                .andExpect(jsonPath("$[0].note").value("phở"));
    }

    @Test
    void incomeWithoutDateGetsTodayInVietnam_AC3() throws Exception {
        String cat = category("Lương");
        entry("income", "1000000", null, cat, null).andExpect(status().isCreated());

        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        getJson("/api/v1/expense/entries")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].kind").value("income"))
                .andExpect(jsonPath("$[0].date").value(today.toString()));
    }

    @ParameterizedTest
    @CsvSource({
        "expense, 0,              2026-12-02, valid,   amount",
        "expense, -5,             2026-12-02, valid,   amount",
        "expense, abc,            2026-12-02, valid,   amount",
        "expense, 1234567890123,  2026-12-02, valid,   amount",
        "expense, 1.234,          2026-12-02, valid,   amount",
        "expense, ,               2026-12-02, valid,   amount",
        "expense, 100,            2026-13-45, valid,   date",
        "expense, 100,            2026-12-02, missing, categoryId",
        "expense, 100,            2026-12-02, unknown, categoryId",
        "refund,  100,            2026-12-02, valid,   kind"
    })
    void invalidDataIsRejectedAndNothingIsSaved_AC4(
            String kind, String amount, String date, String categoryMode, String field) throws Exception {
        String cat = category("Ăn uống");
        String categoryId = switch (categoryMode) {
            case "valid" -> cat;
            case "unknown" -> "0198a0a0-0000-7000-8000-000000000000";
            default -> null;
        };
        entry(kind, amount, date, categoryId, null)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.field").value(field));
        assertThat(count("expense_entry")).isZero();
    }

    @Test
    void smallAmountsComeBackExactly_AC5() throws Exception {
        String cat = category("Lặt vặt");
        entry("expense", "0.10", "2026-12-02", cat, null).andExpect(status().isCreated());
        entry("expense", "0.20", "2026-12-02", cat, null).andExpect(status().isCreated());

        String body = getJson("/api/v1/expense/entries?month=2026-12")
                .andReturn().getResponse().getContentAsString();
        List<String> amounts = JsonPath.read(body, "$[*].amount");
        assertThat(amounts).containsExactlyInAnyOrder("0.10", "0.20");
    }

    @Test
    void monthListHoldsOnlyThatMonthNewestFirst_AC6() throws Exception {
        String cat = category("Ăn uống");
        for (String date : List.of("2026-11-30", "2026-12-01", "2026-12-31", "2027-01-01")) {
            entry("expense", "1000", date, cat, null).andExpect(status().isCreated());
        }
        String body = getJson("/api/v1/expense/entries?month=2026-12")
                .andReturn().getResponse().getContentAsString();
        List<String> dates = JsonPath.read(body, "$[*].date");
        assertThat(dates).containsExactly("2026-12-31", "2026-12-01");

        getJson("/api/v1/expense/entries?month=12-2026").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("month"));
    }

    @Test
    void apiNeedsAToken_AC7() throws Exception {
        for (var request : List.of(
                get("/api/v1/categories"),
                post("/api/v1/categories").contentType(MediaType.APPLICATION_JSON).content("{}"),
                get("/api/v1/expense/entries"),
                post("/api/v1/expense/entries").contentType(MediaType.APPLICATION_JSON).content("{}"))) {
            mvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
    }

    @Test
    void creationTimeIsStoredSeparatelyFromTheEntryDate_AC8() throws Exception {
        String cat = category("Ăn uống");
        entry("expense", "1000", "2026-01-05", cat, null).andExpect(status().isCreated());
        entry("expense", "2000", "2026-01-06", cat, null).andExpect(status().isCreated());
        entry("expense", "3000", "2026-01-07", cat, null).andExpect(status().isCreated());
        // Pretend one entry was recorded two days ago and one yesterday.
        jdbc.update("update expense_entry set created_at = now() - interval '2 days' where amount = 1000");
        jdbc.update("update expense_entry set created_at = now() - interval '1 day' where amount = 2000");

        Integer activeDays = jdbc.queryForObject("""
                select count(distinct (created_at at time zone 'UTC')::date) from expense_entry
                where created_at >= now() - interval '7 days'""", Integer.class);
        assertThat(activeDays).isEqualTo(3);
    }

    @Test
    void tablesCarryTheirModulePrefix_AC9() {
        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = 'public'", String.class);
        assertThat(tables).contains("core_category", "expense_entry");
    }
}
