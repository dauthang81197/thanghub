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
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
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

/** Story 6.2: month-end forecast and the "you have not recorded" reminder, with a clock the test moves. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class BudgetForecastIntegrationTest {

    /** A clock whose "now" the tests set; 2026-12-10 12:00 Vietnam time unless changed. */
    static class MovableClock extends Clock {
        final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-10T05:00:00Z"));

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

    String bearer;
    String cat;

    @BeforeEach
    void setUp() throws Exception {
        clock.now.set(Instant.parse("2026-12-10T05:00:00Z"));
        jdbc.update("delete from expense_alert_dismissal");
        jdbc.update("delete from expense_budget");
        jdbc.update("delete from expense_entry");
        jdbc.update("delete from core_category");
        bearer = "Bearer " + accessToken();
        cat = category("Ăn uống");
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

    private ResultActions budgets(String month) throws Exception {
        return mvc.perform(get("/api/v1/expense/budgets?month=" + month).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private String category(String name) throws Exception {
        String body = postJson("/api/v1/categories", "{\"name\":\"" + name + "\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private void setTotal(String amount) throws Exception {
        mvc.perform(put("/api/v1/expense/budgets/total?month=2026-12").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":\"" + amount + "\"}"))
                .andExpect(status().isNoContent());
    }

    /** Inserts an entry about {@code date}, recorded at {@code recordedAt}. */
    private void entry(String amount, String date, String recordedAt) {
        jdbc.update("""
                insert into expense_entry (id, kind, amount, currency, occurred_on, category_id, created_at)
                values (?, 'expense', ?::numeric, 'VND', ?::date, ?::uuid, ?::timestamptz)""",
                com.thanghub.core.common.UuidV7.next(), amount, date, cat, recordedAt);
    }

    private static final String RECENT = "2026-12-10T04:00:00Z";

    @Test
    void forecastIsSpentOverDayTimesDaysInMonth() throws Exception {
        entry("3000000", "2026-12-04", RECENT);
        budgets("2026-12").andExpect(jsonPath("$.forecast.amount").value("9300000.00"))
                .andExpect(jsonPath("$.forecast.overBudget").doesNotExist());
    }

    @Test
    void forecastRoundsToTheDongHalfUp() throws Exception {
        entry("10.17", "2026-12-04", RECENT); // 10.17 * 31 / 10 = 31.527
        budgets("2026-12").andExpect(jsonPath("$.forecast.amount").value("32.00"));
    }

    @Test
    void forecastPastTheMonthBudgetSaysByHowMuch() throws Exception {
        entry("3000000", "2026-12-04", RECENT);
        setTotal("9000000");
        budgets("2026-12").andExpect(jsonPath("$.forecast.amount").value("9300000.00"))
                .andExpect(jsonPath("$.forecast.overBudget").value("300000.00"));
    }

    @Test
    void forecastEqualToTheBudgetIsNotOver() throws Exception {
        entry("3000000", "2026-12-04", RECENT);
        setTotal("9300000");
        budgets("2026-12").andExpect(jsonPath("$.forecast.overBudget").doesNotExist());
    }

    @Test
    void thereIsNoForecastBeforeTheFifthDayOrForAnotherMonth() throws Exception {
        entry("3000000", "2026-12-02", RECENT);
        budgets("2026-11").andExpect(jsonPath("$.forecast").doesNotExist());
        clock.now.set(Instant.parse("2026-12-04T05:00:00Z"));
        budgets("2026-12").andExpect(jsonPath("$.forecast").doesNotExist());
        clock.now.set(Instant.parse("2026-12-05T05:00:00Z"));
        budgets("2026-12").andExpect(jsonPath("$.forecast.amount").value("18600000.00"));
    }

    @Test
    void remindsAfterTwoDaysWithoutRecordingUsingVietnamDates() throws Exception {
        entry("1000", "2026-12-08", "2026-12-08T04:00:00Z"); // recorded 8 Dec; today is 10 Dec: 2 days
        budgets("2026-12").andExpect(jsonPath("$.reminder.days").value(2));
        jdbc.update("update expense_entry set created_at = '2026-12-09T04:00:00Z'");
        budgets("2026-12").andExpect(jsonPath("$.reminder").doesNotExist());
        // 18:00 UTC on the 8th is already the 9th in Vietnam, so only one day ago.
        jdbc.update("update expense_entry set created_at = '2026-12-08T18:00:00Z'");
        budgets("2026-12").andExpect(jsonPath("$.reminder").doesNotExist());
        jdbc.update("update expense_entry set created_at = '2026-12-07T18:00:00Z'");
        budgets("2026-12").andExpect(jsonPath("$.reminder.days").value(2));
    }

    @Test
    void recordingAnEntryClearsTheReminder() throws Exception {
        entry("1000", "2026-12-01", "2026-12-06T04:00:00Z");
        budgets("2026-12").andExpect(jsonPath("$.reminder.days").value(4));
        postJson("/api/v1/expense/entries", "{\"kind\":\"expense\",\"amount\":\"5000\",\"categoryId\":\"" + cat + "\"}")
                .andExpect(status().isCreated());
        budgets("2026-12").andExpect(jsonPath("$.reminder").doesNotExist());
    }

    @Test
    void noReminderBeforeTheFirstEntryOrForAnotherMonth() throws Exception {
        budgets("2026-12").andExpect(jsonPath("$.reminder").doesNotExist());
        entry("1000", "2026-12-01", "2026-12-01T04:00:00Z");
        budgets("2026-11").andExpect(jsonPath("$.reminder").doesNotExist());
        budgets("2026-12").andExpect(jsonPath("$.reminder.days").value(9));
    }

    @Test
    void aMonthWithTwoThousandEntriesLoadsUnderThreeSeconds() throws Exception {
        setTotal("5000000");
        jdbc.batchUpdate("""
                insert into expense_entry (id, kind, amount, currency, occurred_on, category_id, created_at)
                values (?, 'expense', 1000, 'VND', date '2026-12-03', ?::uuid, now())""",
                java.util.stream.IntStream.range(0, 2000)
                        .mapToObj(i -> new Object[] {com.thanghub.core.common.UuidV7.next(), cat}).toList());
        long start = System.nanoTime();
        budgets("2026-12").andExpect(jsonPath("$.forecast.amount").value("6200000.00"));
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(3000);
    }
}
