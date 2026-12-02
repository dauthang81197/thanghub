package com.thanghub.expense;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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

/** Story 6.1: monthly budgets, usage, and the near/over alerts with hiding. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class BudgetIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;

    String bearer;
    /** Alerts only exist for the current month in Vietnam, so the tests live in it. */
    final YearMonth month = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    final String m = month.toString();

    @BeforeEach
    void loginAndCleanUp() throws Exception {
        jdbc.update("delete from expense_alert_dismissal");
        jdbc.update("delete from expense_budget");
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

    private ResultActions putBudget(String url, String amount) throws Exception {
        return mvc.perform(put(url).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":\"" + amount + "\"}"));
    }

    private ResultActions deleteBudget(String url) throws Exception {
        return mvc.perform(delete(url).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private void setTotal(String month, String amount) throws Exception {
        putBudget("/api/v1/expense/budgets/total?month=" + month, amount).andExpect(status().isNoContent());
    }

    private void setCategory(String month, String categoryId, String amount) throws Exception {
        putBudget("/api/v1/expense/budgets/categories/" + categoryId + "?month=" + month, amount)
                .andExpect(status().isNoContent());
    }

    private String category(String name) throws Exception {
        String body = postJson("/api/v1/categories", "{\"name\":\"" + name + "\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private String spend(String amount, String categoryId) throws Exception {
        String json = "{\"kind\":\"expense\",\"amount\":\"" + amount + "\",\"date\":\"" + month.atDay(1)
                + "\",\"categoryId\":\"" + categoryId + "\"}";
        String body = postJson("/api/v1/expense/entries", json).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private ResultActions budgets(String month) throws Exception {
        return getJson("/api/v1/expense/budgets?month=" + month);
    }

    @Test
    void totalBudgetShowsSpentRemainingAndPercent() throws Exception {
        String food = category("Ăn uống");
        setTotal(m, "10000000");
        spend("2500000", food);
        budgets(m).andExpect(status().isOk())
                .andExpect(jsonPath("$.total.amount").value("10000000.00"))
                .andExpect(jsonPath("$.total.spent").value("2500000.00"))
                .andExpect(jsonPath("$.total.remaining").value("7500000.00"))
                .andExpect(jsonPath("$.total.percent").value(25))
                .andExpect(jsonPath("$.alerts.length()").value(0));
    }

    @Test
    void noBudgetMeansNoUsageAndNoAlerts() throws Exception {
        spend("500000", category("Ăn uống"));
        budgets(m).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").doesNotExist())
                .andExpect(jsonPath("$.categories.length()").value(0))
                .andExpect(jsonPath("$.alerts.length()").value(0));
    }

    @Test
    void aBudgetAppliesFromItsMonthOnAndEarlierMonthsKeepTheirOwn() throws Exception {
        setTotal(month.minusMonths(1).toString(), "5000000");
        setTotal(m, "8000000");
        budgets(month.minusMonths(1).toString()).andExpect(jsonPath("$.total.amount").value("5000000.00"));
        budgets(m).andExpect(jsonPath("$.total.amount").value("8000000.00"));
        budgets(month.plusMonths(1).toString()).andExpect(jsonPath("$.total.amount").value("8000000.00"));
        budgets(month.minusMonths(2).toString()).andExpect(jsonPath("$.total").doesNotExist());
    }

    @Test
    void categoryBudgetCanBeSetChangedAndCleared() throws Exception {
        String food = category("Ăn uống");
        spend("1000000", food);
        setCategory(m, food, "3000000");
        budgets(m).andExpect(jsonPath("$.categories.length()").value(1))
                .andExpect(jsonPath("$.categories[0].name").value("Ăn uống"))
                .andExpect(jsonPath("$.categories[0].amount").value("3000000.00"))
                .andExpect(jsonPath("$.categories[0].percent").value(33));
        setCategory(m, food, "4000000");
        budgets(m).andExpect(jsonPath("$.categories[0].amount").value("4000000.00"));
        deleteBudget("/api/v1/expense/budgets/categories/" + food + "?month=" + m).andExpect(status().isNoContent());
        budgets(m).andExpect(jsonPath("$.categories.length()").value(0));
        // Cancelling from this month leaves the earlier month's level alone.
        setCategory(month.minusMonths(1).toString(), food, "2000000");
        deleteBudget("/api/v1/expense/budgets/categories/" + food + "?month=" + m).andExpect(status().isNoContent());
        budgets(month.minusMonths(1).toString()).andExpect(jsonPath("$.categories[0].amount").value("2000000.00"));
        budgets(m).andExpect(jsonPath("$.categories.length()").value(0));
    }

    @Test
    void anArchivedCategoryKeepsItsBudgetAndComesLast() throws Exception {
        String food = category("Ăn uống");
        String travel = category("Đi lại");
        setCategory(m, food, "3000000");
        setCategory(m, travel, "1000000");
        mvc.perform(post("/api/v1/categories/" + food + "/archive").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk());
        budgets(m).andExpect(jsonPath("$.categories.length()").value(2))
                .andExpect(jsonPath("$.categories[0].name").value("Đi lại"))
                .andExpect(jsonPath("$.categories[1].name").value("Ăn uống"))
                .andExpect(jsonPath("$.categories[1].archived").value(true))
                .andExpect(jsonPath("$.categories[1].amount").value("3000000.00"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-5", "abc", "", "1234567890123", "1.234"})
    void aWrongAmountIsRejectedNamingTheField(String amount) throws Exception {
        putBudget("/api/v1/expense/budgets/total?month=" + m, amount)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.field").value("amount"));
        assertThat(jdbc.queryForObject("select count(*) from expense_budget", Integer.class)).isZero();
    }

    @Test
    void anUnknownCategoryIsRejectedNamingTheField() throws Exception {
        putBudget("/api/v1/expense/budgets/categories/" + java.util.UUID.randomUUID() + "?month=" + m, "1000")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("categoryId"));
    }

    @Test
    void aBadMonthIsRejectedNamingTheField() throws Exception {
        budgets("2026-13").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("month"));
    }

    @Test
    void aCategoryBudgetMayExceedTheMonthBudget() throws Exception {
        String food = category("Ăn uống");
        setTotal(m, "1000000");
        setCategory(m, food, "5000000");
        budgets(m).andExpect(jsonPath("$.categories[0].amount").value("5000000.00"));
    }

    @Test
    void goingOverShowsNegativeRemainingAndAnOverAlert() throws Exception {
        String food = category("Ăn uống");
        setTotal(m, "10000000");
        spend("10150000", food);
        budgets(m).andExpect(jsonPath("$.total.remaining").value("-150000.00"))
                .andExpect(jsonPath("$.total.percent").value(101))
                .andExpect(jsonPath("$.alerts.length()").value(1))
                .andExpect(jsonPath("$.alerts[0].level").value("over"))
                .andExpect(jsonPath("$.alerts[0].scope").value("total"));
    }

    @Test
    void alertsAppearAtExactlyEightyThenOneHundredPercentAndOverReplacesNear() throws Exception {
        String food = category("Ăn uống");
        setCategory(m, food, "3000000");
        spend("2399999.99", food);
        budgets(m).andExpect(jsonPath("$.alerts.length()").value(0));
        spend("0.01", food); // exactly 2,400,000 = 80%
        budgets(m).andExpect(jsonPath("$.alerts.length()").value(1))
                .andExpect(jsonPath("$.alerts[0].level").value("near"))
                .andExpect(jsonPath("$.alerts[0].scope").value(food))
                .andExpect(jsonPath("$.alerts[0].name").value("Ăn uống"));
        spend("600000", food); // exactly 3,000,000 = 100%
        budgets(m).andExpect(jsonPath("$.alerts.length()").value(1))
                .andExpect(jsonPath("$.alerts[0].level").value("over"));
    }

    @Test
    void deletingAnEntryDropsTheAlertBecauseItIsRecomputed() throws Exception {
        String food = category("Ăn uống");
        setTotal(m, "1000000");
        String id = spend("900000", food);
        budgets(m).andExpect(jsonPath("$.alerts.length()").value(1));
        mvc.perform(delete("/api/v1/expense/entries/" + id).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        budgets(m).andExpect(jsonPath("$.alerts.length()").value(0));
    }

    @Test
    void hidingAnAlertKeepsUsageAndItComesBackAtTheNextLevel() throws Exception {
        String food = category("Ăn uống");
        setTotal(m, "1000000");
        spend("850000", food);
        postJson("/api/v1/expense/alerts/dismiss", "{\"month\":\"" + m + "\",\"scope\":\"total\",\"level\":\"near\"}")
                .andExpect(status().isNoContent());
        budgets(m).andExpect(jsonPath("$.alerts.length()").value(0))
                .andExpect(jsonPath("$.total.percent").value(85));
        spend("150000", food); // now 100%
        budgets(m).andExpect(jsonPath("$.alerts.length()").value(1))
                .andExpect(jsonPath("$.alerts[0].level").value("over"));
        // Hiding twice is harmless.
        postJson("/api/v1/expense/alerts/dismiss", "{\"month\":\"" + m + "\",\"scope\":\"total\",\"level\":\"over\"}")
                .andExpect(status().isNoContent());
        postJson("/api/v1/expense/alerts/dismiss", "{\"month\":\"" + m + "\",\"scope\":\"total\",\"level\":\"over\"}")
                .andExpect(status().isNoContent());
        budgets(m).andExpect(jsonPath("$.alerts.length()").value(0));
        assertThat(jdbc.queryForObject("select count(*) from expense_alert_dismissal", Integer.class)).isEqualTo(2);
    }

    @Test
    void aHiddenAlertShowsAgainInANewMonth() throws Exception {
        // Hidden for last month's key; this month's key is different.
        postJson("/api/v1/expense/alerts/dismiss",
                "{\"month\":\"" + month.minusMonths(1) + "\",\"scope\":\"total\",\"level\":\"near\"}")
                .andExpect(status().isNoContent());
        setTotal(m, "1000000");
        spend("900000", category("Ăn uống"));
        budgets(m).andExpect(jsonPath("$.alerts.length()").value(1));
    }

    @Test
    void hidingNeedsAKnownLevelAndScope() throws Exception {
        postJson("/api/v1/expense/alerts/dismiss", "{\"month\":\"" + m + "\",\"scope\":\"total\",\"level\":\"zzz\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("level"));
        postJson("/api/v1/expense/alerts/dismiss", "{\"month\":\"" + m + "\",\"scope\":\"nope\",\"level\":\"near\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("scope"));
    }

    @Test
    void otherMonthsShowUsageButNoAlerts() throws Exception {
        String last = month.minusMonths(1).toString();
        setTotal(last, "1000");
        jdbc.update("""
                insert into expense_entry (id, kind, amount, currency, occurred_on, category_id, created_at)
                values (?, 'expense', 5000, 'VND', ?::date, ?::uuid, now())""",
                com.thanghub.core.common.UuidV7.next(), month.minusMonths(1).atDay(3).toString(), category("Ăn uống"));
        budgets(last).andExpect(jsonPath("$.total.percent").value(500))
                .andExpect(jsonPath("$.alerts.length()").value(0));
    }

    @Test
    void budgetApisNeedAToken() throws Exception {
        mvc.perform(get("/api/v1/expense/budgets")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/expense/budgets/total").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":\"1\"}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/expense/budgets/total")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/expense/alerts/dismiss").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aMonthWithTwoThousandEntriesAndBudgetsLoadsUnderThreeSeconds() throws Exception {
        String cat = category("Ăn uống");
        setTotal(m, "5000000");
        setCategory(m, cat, "3000000");
        jdbc.batchUpdate("""
                insert into expense_entry (id, kind, amount, currency, occurred_on, category_id, created_at)
                values (?, 'expense', 1000, 'VND', ?::date, ?::uuid, now())""",
                java.util.stream.IntStream.range(0, 2000)
                        .mapToObj(i -> new Object[] {com.thanghub.core.common.UuidV7.next(),
                                month.atDay(1).toString(), cat}).toList());
        long start = System.nanoTime();
        budgets(m).andExpect(jsonPath("$.total.spent").value("2000000.00"));
        getJson("/api/v1/expense/summary?month=" + m).andExpect(status().isOk());
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(3000);
    }
}
