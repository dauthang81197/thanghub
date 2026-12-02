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

/** Story 6.3: savings goals with amounts set aside, and the monthly income goal. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class GoalIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;

    String bearer;
    final String m = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString();
    static final String GOALS = "/api/v1/expense/goals";

    @BeforeEach
    void loginAndCleanUp() throws Exception {
        jdbc.update("delete from expense_goal_deposit");
        jdbc.update("delete from expense_goal");
        jdbc.update("delete from expense_income_target");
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

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,
            String json) throws Exception {
        var r = req.header(HttpHeaders.AUTHORIZATION, bearer);
        return mvc.perform(json == null ? r : r.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions createGoal(String name, String target, String deadline) throws Exception {
        return send(post(GOALS), "{\"name\":" + q(name) + ",\"target\":" + q(target) + ",\"deadline\":" + q(deadline) + "}");
    }

    private static String q(String s) {
        return s == null ? "null" : "\"" + s + "\"";
    }

    private String goal(String name, String target) throws Exception {
        String body = createGoal(name, target, null).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private ResultActions deposit(String goalId, String amount) throws Exception {
        return send(post(GOALS + "/" + goalId + "/deposits"), "{\"amount\":" + q(amount) + "}");
    }

    @Test
    void createdGoalIsListedAndKeptWithItsDeadline() throws Exception {
        createGoal("Quỹ du lịch", "20000000", "2027-06-30").andExpect(status().isCreated())
                .andExpect(jsonPath("$.target").value("20000000.00"))
                .andExpect(jsonPath("$.saved").value("0.00"))
                .andExpect(jsonPath("$.percent").value(0))
                .andExpect(jsonPath("$.completed").value(false));
        send(get(GOALS), null).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Quỹ du lịch"))
                .andExpect(jsonPath("$[0].deadline").value("2027-06-30"));
    }

    @Test
    void theDeadlineIsOptional() throws Exception {
        createGoal("Mua laptop", "30000000", null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.deadline").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "abc", "", "1234567890123", "1.234"})
    void aWrongTargetIsRejectedNamingTheField(String target) throws Exception {
        createGoal("Quỹ", target, null).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.field").value("target"));
        assertThat(jdbc.queryForObject("select count(*) from expense_goal", Integer.class)).isZero();
    }

    @Test
    void aBlankNameOrBadDeadlineIsRejectedNamingTheField() throws Exception {
        createGoal("  ", "1000", null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("name"));
        createGoal("Quỹ", "1000", "30/06/2027").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("deadline"));
    }

    @Test
    void depositsShowSavedPercentAndWhatIsStillMissing() throws Exception {
        String id = goal("Quỹ du lịch", "20000000");
        deposit(id, "3000000").andExpect(status().isCreated())
                .andExpect(jsonPath("$.saved").value("3000000.00"))
                .andExpect(jsonPath("$.percent").value(15))
                .andExpect(jsonPath("$.remaining").value("17000000.00"))
                .andExpect(jsonPath("$.completed").value(false));
    }

    @Test
    void aWrongDepositIsRejectedNamingTheField() throws Exception {
        String id = goal("Quỹ", "1000");
        deposit(id, "0").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("amount"));
        deposit(id, "x").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("amount"));
        assertThat(jdbc.queryForObject("select count(*) from expense_goal_deposit", Integer.class)).isZero();
    }

    @Test
    void editingAndDeletingADepositUpdatesTheTotals() throws Exception {
        String id = goal("Quỹ", "10000");
        deposit(id, "3000");
        String body = deposit(id, "2000").andReturn().getResponse().getContentAsString();
        String depositId = JsonPath.read(body, "$.deposits[0].id");
        send(put(GOALS + "/" + id + "/deposits/" + depositId), "{\"amount\":\"5000\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.saved").value("8000.00"))
                .andExpect(jsonPath("$.percent").value(80));
        send(delete(GOALS + "/" + id + "/deposits/" + depositId), null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.saved").value("3000.00"))
                .andExpect(jsonPath("$.deposits.length()").value(1));
        send(delete(GOALS + "/" + id + "/deposits/" + depositId), null).andExpect(status().isNotFound());
        send(put(GOALS + "/" + id + "/deposits/" + depositId), "{\"amount\":\"1\"}").andExpect(status().isNotFound());
    }

    @Test
    void reachingOrPassingTheTargetCompletesItAndPercentIsTheRealFigure() throws Exception {
        String id = goal("Quỹ", "1000");
        deposit(id, "1000").andExpect(jsonPath("$.completed").value(true)).andExpect(jsonPath("$.percent").value(100));
        deposit(id, "500").andExpect(jsonPath("$.completed").value(true)).andExpect(jsonPath("$.percent").value(150))
                .andExpect(jsonPath("$.remaining").value("0.00"));
    }

    @Test
    void editingAGoalChangesItsProgress() throws Exception {
        String id = goal("Quỹ", "10000");
        deposit(id, "5000");
        send(put(GOALS + "/" + id), "{\"name\":\"Quỹ mới\",\"target\":\"20000\",\"deadline\":\"2027-01-01\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Quỹ mới"))
                .andExpect(jsonPath("$.percent").value(25)).andExpect(jsonPath("$.deadline").value("2027-01-01"));
        send(put(GOALS + "/" + id), "{\"name\":\"\",\"target\":\"20000\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("name"));
    }

    @Test
    void deletingAGoalRemovesItsDepositsAndAGoneGoalIs404() throws Exception {
        String id = goal("Quỹ", "10000");
        deposit(id, "5000");
        send(delete(GOALS + "/" + id), null).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from expense_goal_deposit", Integer.class)).isZero();
        send(get(GOALS), null).andExpect(jsonPath("$.length()").value(0));
        send(delete(GOALS + "/" + id), null).andExpect(status().isNotFound());
        deposit(id, "1").andExpect(status().isNotFound());
        send(put(GOALS + "/" + id), "{\"name\":\"x\",\"target\":\"1\"}").andExpect(status().isNotFound());
    }

    @Test
    void decimalDepositsAddUpExactly() throws Exception {
        String id = goal("Quỹ", "100");
        deposit(id, "0.10");
        deposit(id, "0.20").andExpect(jsonPath("$.saved").value("0.30"));
    }

    @Test
    void savedMoneyIsNotPartOfTheMonthTotals() throws Exception {
        String id = goal("Quỹ", "100000");
        deposit(id, "50000");
        send(get("/api/v1/expense/summary?month=" + m), null)
                .andExpect(jsonPath("$.totalIncome").value("0.00")).andExpect(jsonPath("$.totalExpense").value("0.00"));
    }

    private void earn(String amount) throws Exception {
        String cat = JsonPath.read(send(post("/api/v1/categories"), "{\"name\":\"Lương\"}")
                .andReturn().getResponse().getContentAsString(), "$.id");
        send(post("/api/v1/expense/entries"),
                "{\"kind\":\"income\",\"amount\":\"" + amount + "\",\"categoryId\":\"" + cat + "\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void theIncomeGoalShowsEarnedPercentAndRemaining() throws Exception {
        earn("12000000");
        send(put("/api/v1/expense/budgets/income?month=" + m), "{\"amount\":\"15000000\"}").andExpect(status().isNoContent());
        send(get("/api/v1/expense/budgets?month=" + m), null)
                .andExpect(jsonPath("$.income.amount").value("15000000.00"))
                .andExpect(jsonPath("$.income.earned").value("12000000.00"))
                .andExpect(jsonPath("$.income.percent").value(80))
                .andExpect(jsonPath("$.income.remaining").value("3000000.00"));
    }

    @Test
    void withoutAnIncomeGoalThereIsNone_andItCanBeClearedAndIsRejectedWhenWrong() throws Exception {
        send(get("/api/v1/expense/budgets?month=" + m), null).andExpect(jsonPath("$.income").doesNotExist());
        send(put("/api/v1/expense/budgets/income?month=" + m), "{\"amount\":\"0\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("amount"));
        send(put("/api/v1/expense/budgets/income?month=" + m), "{\"amount\":\"1000\"}").andExpect(status().isNoContent());
        send(delete("/api/v1/expense/budgets/income?month=" + m), null).andExpect(status().isNoContent());
        send(get("/api/v1/expense/budgets?month=" + m), null).andExpect(jsonPath("$.income").doesNotExist());
    }

    @Test
    void goalApisNeedAToken() throws Exception {
        mvc.perform(get(GOALS)).andExpect(status().isUnauthorized());
        mvc.perform(post(GOALS).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(delete(GOALS + "/" + java.util.UUID.randomUUID())).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/expense/budgets/income").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
