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

/** Story 6.4: a category spending far above its usual month. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class UnusualSpendingIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;

    String bearer;
    String cat;
    final YearMonth now = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh"));

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from expense_alert_dismissal");
        jdbc.update("delete from expense_budget");
        jdbc.update("delete from expense_entry");
        jdbc.update("delete from core_category");
        bearer = "Bearer " + accessToken();
        cat = category("Đi lại");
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

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions budgets(YearMonth month) throws Exception {
        return mvc.perform(get("/api/v1/expense/budgets?month=" + month).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private String category(String name) throws Exception {
        String body = postJson("/api/v1/categories", "{\"name\":\"" + name + "\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private void spend(String amount, YearMonth month, int day, String category, String kind) {
        jdbc.update("""
                insert into expense_entry (id, kind, amount, currency, occurred_on, category_id, created_at)
                values (?, ?, ?::numeric, 'VND', ?::date, ?::uuid, now())""",
                com.thanghub.core.common.UuidV7.next(), kind, amount, month.atDay(day).toString(), category);
    }

    private void usual(String perMonth) {
        for (int i = 1; i <= 3; i++) {
            spend(perMonth, now.minusMonths(i), 5, cat, "expense");
        }
    }

    @Test
    void flagsACategoryOverOneAndAHalfTimesItsUsualMonth() throws Exception {
        usual("500000");
        spend("1200000", now, 1, cat, "expense");
        budgets(now).andExpect(jsonPath("$.alerts.length()").value(1))
                .andExpect(jsonPath("$.alerts[0].level").value("unusual"))
                .andExpect(jsonPath("$.alerts[0].name").value("Đi lại"))
                .andExpect(jsonPath("$.alerts[0].amount").value("500000.00"))
                .andExpect(jsonPath("$.alerts[0].spent").value("1200000.00"))
                .andExpect(jsonPath("$.alerts[0].scope").value(cat));
    }

    @Test
    void exactlyOneAndAHalfTimesIsNotFlaggedButASliverMoreIs() throws Exception {
        usual("500000");
        spend("750000", now, 1, cat, "expense");
        budgets(now).andExpect(jsonPath("$.alerts.length()").value(0));
        spend("0.01", now, 2, cat, "expense");
        budgets(now).andExpect(jsonPath("$.alerts.length()").value(1));
    }

    @Test
    void theUsualMonthIsRoundedToTwoPlacesButTheTestIsExact() throws Exception {
        spend("100", now.minusMonths(1), 5, cat, "expense");
        spend("100", now.minusMonths(2), 5, cat, "expense");
        spend("101", now.minusMonths(3), 5, cat, "expense");
        spend("150.50", now, 1, cat, "expense"); // 2 x 150.50 = 301 = sum: not over
        budgets(now).andExpect(jsonPath("$.alerts.length()").value(0));
        spend("0.01", now, 2, cat, "expense");
        budgets(now).andExpect(jsonPath("$.alerts[0].amount").value("100.33"));
    }

    @Test
    void needsAllThreeMonthsBeforeToHaveSpending() throws Exception {
        spend("500000", now.minusMonths(1), 5, cat, "expense");
        spend("500000", now.minusMonths(3), 5, cat, "expense"); // the month between has none
        spend("9000000", now, 1, cat, "expense");
        budgets(now).andExpect(jsonPath("$.alerts.length()").value(0));
    }

    @Test
    void incomeAndOlderMonthsDoNotCount() throws Exception {
        for (int i = 1; i <= 3; i++) {
            spend("500000", now.minusMonths(i), 5, cat, "income");
        }
        spend("9000000", now, 1, cat, "expense");
        budgets(now).andExpect(jsonPath("$.alerts.length()").value(0));
        // The 4th month back alone does not make three months.
        jdbc.update("delete from expense_entry");
        spend("500000", now.minusMonths(2), 5, cat, "expense");
        spend("500000", now.minusMonths(3), 5, cat, "expense");
        spend("500000", now.minusMonths(4), 5, cat, "expense");
        spend("9000000", now, 1, cat, "expense");
        budgets(now).andExpect(jsonPath("$.alerts.length()").value(0));
    }

    @Test
    void anotherMonthShowsNoUnusualAlert() throws Exception {
        usual("500000");
        spend("1200000", now.minusMonths(1), 20, cat, "expense");
        budgets(now.minusMonths(1)).andExpect(jsonPath("$.alerts.length()").value(0));
    }

    @Test
    void hidingItWorksAndOtherCategoriesAreJudgedSeparately() throws Exception {
        String food = category("Ăn uống");
        usual("500000");
        for (int i = 1; i <= 3; i++) {
            spend("1000000", now.minusMonths(i), 5, food, "expense");
        }
        spend("1200000", now, 1, cat, "expense");
        spend("1200000", now, 1, food, "expense"); // only 1.2x its usual
        budgets(now).andExpect(jsonPath("$.alerts.length()").value(1));
        postJson("/api/v1/expense/alerts/dismiss",
                "{\"month\":\"" + now + "\",\"scope\":\"" + cat + "\",\"level\":\"unusual\"}")
                .andExpect(status().isNoContent());
        budgets(now).andExpect(jsonPath("$.alerts.length()").value(0));
    }

    @Test
    void coexistsWithBudgetAlerts() throws Exception {
        usual("500000");
        spend("1200000", now, 1, cat, "expense");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .put("/api/v1/expense/budgets/total?month=" + now).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":\"1000000\"}"))
                .andExpect(status().isNoContent());
        budgets(now).andExpect(jsonPath("$.alerts.length()").value(2))
                .andExpect(jsonPath("$.alerts[0].level").value("over"))
                .andExpect(jsonPath("$.alerts[1].level").value("unusual"));
    }

    @Test
    void aMonthWithTwoThousandEntriesAcrossMonthsLoadsUnderThreeSeconds() throws Exception {
        usual("500000");
        spend("1200000", now, 1, cat, "expense");
        jdbc.batchUpdate("""
                insert into expense_entry (id, kind, amount, currency, occurred_on, category_id, created_at)
                values (?, 'expense', 1, 'VND', ?::date, ?::uuid, now())""",
                java.util.stream.IntStream.range(0, 2000)
                        .mapToObj(i -> new Object[] {com.thanghub.core.common.UuidV7.next(),
                                now.minusMonths(i % 4).atDay(10).toString(), cat}).toList());
        long start = System.nanoTime();
        budgets(now).andExpect(status().isOk());
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(3000);
    }
}
