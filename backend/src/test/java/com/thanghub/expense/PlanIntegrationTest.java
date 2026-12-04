package com.thanghub.expense;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Round 2 of the workbook: the savings plan, forecast to Tết, emergency fund and warnings, with a movable clock. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class PlanIntegrationTest {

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
    String rentCat;

    @BeforeEach
    void setUp() throws Exception {
        clock.now.set(Instant.parse("2026-12-10T05:00:00Z"));
        jdbc.update("delete from expense_plan");
        jdbc.update("delete from expense_alert_dismissal");
        jdbc.update("delete from expense_budget");
        jdbc.update("delete from expense_entry");
        jdbc.update("delete from core_category");
        bearer = "Bearer " + accessToken();
        cat = category("Ăn uống");
        rentCat = category("Tiền nhà");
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

    private ResultActions getJson(String url) throws Exception {
        return mvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private ResultActions save(Map<String, Object> plan) throws Exception {
        return mvc.perform(put("/api/v1/expense/plan").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(new ObjectMapper().writeValueAsString(plan)));
    }

    private String category(String name) throws Exception {
        String body = postJson("/api/v1/categories", "{\"name\":\"" + name + "\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private void entry(String kind, String categoryId, long amount, String date) throws Exception {
        postJson("/api/v1/expense/entries", "{\"kind\":\"" + kind + "\",\"categoryId\":\"" + categoryId
                + "\",\"amount\":\"" + amount + "\",\"date\":\"" + date + "\"}").andExpect(status().isCreated());
    }

    /** Made-up figures: salary 20m, rent 4m, a quarter saved, payday on the 5th, Tết on 6 February 2027. */
    private Map<String, Object> plan() {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("salary", "20000000");
        p.put("rent", "4000000");
        p.put("savingPercent", "25");
        p.put("dailySpend", "200000");
        p.put("payday", "5");
        p.put("balanceDate", "2026-12-01");
        p.put("totalMoney", "30000000");
        p.put("savingsBalance", "12000000");
        p.put("emergencyRent", "4000000");
        p.put("emergencyLiving", "4000000");
        p.put("emergencyMonths", "3");
        p.put("emergencyTight", "6000000");
        p.put("emergencyBonus", "3000000");
        p.put("emergencyTetSpend", "6000000");
        p.put("forecastFrom", "2026-11-20");
        p.put("tetDate", "2027-02-06");
        p.put("tetBonus", "10000000");
        p.put("tetBudget", "8000000");
        p.put("notes", "Giữ quỹ riêng");
        p.put("excludedCategoryIds", List.of(rentCat));
        p.put("dues", List.of(due("Khoản A", "1000000", null, false), due("Khoản B", "2000000", "2026-12-04", false),
                due("Khoản C", "500000", "2026-12-05", false), due("Khoản D", "700000", null, true)));
        return p;
    }

    private static Map<String, Object> due(String name, String amount, String dueOn, boolean paid) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("name", name);
        d.put("amount", amount);
        d.put("dueOn", dueOn);
        d.put("paid", paid);
        return d;
    }

    private void entries() throws Exception {
        entry("expense", cat, 300_000, "2026-11-20");
        entry("expense", cat, 600_000, "2026-12-06");
        entry("expense", rentCat, 4_000_000, "2026-12-07"); // taken out of the budget beforehand
        entry("saving", cat, 1_000_000, "2026-12-08");
        entry("withdraw", cat, 200_000, "2026-12-09");
        entry("expense", cat, 400_000, "2026-12-10");
    }

    private void today(String date) {
        clock.now.set(Instant.parse(date + "T05:00:00Z"));
    }

    @Test
    void theBalanceIsTheRecordedOneMovedOnByWhatCameAfter() throws Exception {
        getJson("/api/v1/expense/plan/balance").andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(nullValue()));
        today("2026-12-10");
        entries(); // after 1/12: 600k, 4m rent (counts here), 400k spent; 1m saved, 200k taken back
        entry("income", cat, 5_000_000, "2026-12-02");
        entry("income", cat, 9_000_000, "2026-12-01"); // the recorded day is already in the balance
        entry("expense", cat, 7_000_000, "2026-12-11"); // not happened yet
        save(plan()).andExpect(status().isOk());
        getJson("/api/v1/expense/plan/balance")
                .andExpect(jsonPath("$.balance.since").value("2026-12-01"))
                .andExpect(jsonPath("$.balance.asOf").value("2026-12-10"))
                .andExpect(jsonPath("$.balance.recorded").value("30000000.00"))
                .andExpect(jsonPath("$.balance.income").value("5000000.00"))
                .andExpect(jsonPath("$.balance.expense").value("5000000.00"))
                .andExpect(jsonPath("$.balance.total").value("30000000.00"))
                .andExpect(jsonPath("$.balance.savings").value("12800000.00"))
                .andExpect(jsonPath("$.balance.free").value("17200000.00"));
    }

    @Test
    void withoutAPlanThereIsNothingToShowAndNothingToWarnOf() throws Exception {
        entry("expense", cat, 9_000_000, "2026-12-10");
        getJson("/api/v1/expense/plan").andExpect(status().isOk())
                .andExpect(jsonPath("$.plan").value(nullValue()))
                .andExpect(jsonPath("$.overview").value(nullValue()));
        getJson("/api/v1/expense/budgets?month=2026-12").andExpect(jsonPath("$.alerts", hasSize(0)));
    }

    @Test
    void savingKeepsTheAssumptionsAndSavingAgainReplacesThem() throws Exception {
        save(plan()).andExpect(status().isOk());
        getJson("/api/v1/expense/plan").andExpect(jsonPath("$.plan.salary").value("20000000"))
                .andExpect(jsonPath("$.plan.payday").value("5"))
                .andExpect(jsonPath("$.plan.excludedCategoryIds[0]").value(rentCat))
                .andExpect(jsonPath("$.plan.dues", hasSize(4)))
                .andExpect(jsonPath("$.plan.dues[1].dueOn").value("2026-12-04"));
        Map<String, Object> changed = plan();
        changed.put("salary", "25000000");
        changed.put("dues", List.of(due("Khoản E", "100", null, false)));
        changed.put("excludedCategoryIds", List.of());
        changed.put("notes", " ");
        save(changed).andExpect(status().isOk());
        getJson("/api/v1/expense/plan").andExpect(jsonPath("$.plan.salary").value("25000000"))
                .andExpect(jsonPath("$.plan.dues", hasSize(1)))
                .andExpect(jsonPath("$.plan.dues[0].name").value("Khoản E"))
                .andExpect(jsonPath("$.plan.excludedCategoryIds", hasSize(0)))
                .andExpect(jsonPath("$.plan.notes").value(nullValue()));
        assertThat(jdbc.queryForObject("select count(*) from expense_plan", Integer.class)).isEqualTo(1);
    }

    @Test
    void wrongAssumptionsAreRefusedByFieldName() throws Exception {
        String[][] wrong = {{"salary", "-1"}, {"rent", ""}, {"dailySpend", "abc"}, {"totalMoney", "1.234"},
                {"savingPercent", "101"}, {"payday", "29"}, {"payday", "0"}, {"emergencyMonths", "61"},
                {"balanceDate", "hôm qua"}, {"tetDate", "2031-01-01"}, {"notes", "x".repeat(2001)}};
        for (String[] w : wrong) {
            Map<String, Object> p = plan();
            p.put(w[0], w[1]);
            save(p).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value(w[0]));
        }
        Map<String, Object> noName = plan();
        noName.put("dues", List.of(due(" ", "1", null, false)));
        save(noName).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("dues"));
        Map<String, Object> nothing = plan();
        nothing.put("dues", java.util.Collections.singletonList(null));
        save(nothing).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("dues"));
        Map<String, Object> unknown = plan();
        unknown.put("excludedCategoryIds", List.of("00000000-0000-0000-0000-000000000000"));
        save(unknown).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from expense_plan", Integer.class)).isZero();
    }

    @Test
    void thePayPeriodHoldingTodayLeavesOutExcludedCategoriesAndSavings() throws Exception {
        entries();
        save(plan()).andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.today.from").value("2026-12-05"))
                .andExpect(jsonPath("$.overview.today.to").value("2027-01-05"))
                .andExpect(jsonPath("$.overview.today.days").value(31))
                .andExpect(jsonPath("$.overview.today.elapsed").value(6))
                .andExpect(jsonPath("$.overview.today.spentToday").value("400000.00"))
                .andExpect(jsonPath("$.overview.today.cap").value("354839.00"))
                .andExpect(jsonPath("$.overview.today.status").value("over_cap"))
                .andExpect(jsonPath("$.overview.today.spent").value("1000000.00"))
                .andExpect(jsonPath("$.overview.today.average").value("166667.00"))
                .andExpect(jsonPath("$.overview.today.projected").value("5166667.00"))
                .andExpect(jsonPath("$.overview.today.max").value("11000000.00"))
                .andExpect(jsonPath("$.overview.today.overPace").value(false))
                .andExpect(jsonPath("$.overview.today.difference").value("5833333.00"))
                .andExpect(jsonPath("$.overview.today.needed").value("400000.00"));
        today("2027-01-04");
        getJson("/api/v1/expense/plan").andExpect(jsonPath("$.overview.today.elapsed").value(31))
                .andExpect(jsonPath("$.overview.today.needed").value(nullValue()));
        today("2027-01-05");
        getJson("/api/v1/expense/plan").andExpect(jsonPath("$.overview.today.from").value("2027-01-05"))
                .andExpect(jsonPath("$.overview.today.elapsed").value(1));
    }

    @Test
    void theForecastRunsPayPeriodByPayPeriodToTet() throws Exception {
        entries();
        save(plan()).andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.forecast.periods", hasSize(3)))
                .andExpect(jsonPath("$.overview.forecast.periods[0].from").value("2026-11-05"))
                .andExpect(jsonPath("$.overview.forecast.periods[0].days").value(30))
                .andExpect(jsonPath("$.overview.forecast.periods[0].saving").value("5000000.00"))
                .andExpect(jsonPath("$.overview.forecast.periods[0].expected").value("6000000.00"))
                .andExpect(jsonPath("$.overview.forecast.periods[0].left").value("5000000.00"))
                .andExpect(jsonPath("$.overview.forecast.periods[0].actual").value("300000.00"))
                .andExpect(jsonPath("$.overview.forecast.periods[0].actualLeft").value("10700000.00"))
                .andExpect(jsonPath("$.overview.forecast.periods[0].difference").value("5700000.00"))
                .andExpect(jsonPath("$.overview.forecast.periods[1].actual").value("1000000.00"))
                .andExpect(jsonPath("$.overview.forecast.periods[2].actual").value(nullValue()))
                .andExpect(jsonPath("$.overview.forecast.periods[2].difference").value(nullValue()))
                .andExpect(jsonPath("$.overview.forecast.total.days").value(92))
                .andExpect(jsonPath("$.overview.forecast.total.expected").value("18400000.00"))
                .andExpect(jsonPath("$.overview.forecast.total.left").value("14600000.00"))
                .andExpect(jsonPath("$.overview.forecast.total.actual").value("1300000.00"))
                .andExpect(jsonPath("$.overview.forecast.total.difference").value("10900000.00"))
                .andExpect(jsonPath("$.overview.forecast.tet.payday").value("2027-02-05"))
                .andExpect(jsonPath("$.overview.forecast.tet.left").value("22000000.00"))
                .andExpect(jsonPath("$.overview.forecast.tet.gathered").value("51600000.00"));
        Map<String, Object> past = plan();
        past.put("tetDate", "2026-11-01");
        save(past).andExpect(status().isOk()).andExpect(jsonPath("$.overview.forecast.periods", hasSize(0)))
                .andExpect(jsonPath("$.overview.emergency.milestones", hasSize(13)))
                .andExpect(jsonPath("$.overview.today.days").value(31));
    }

    @Test
    void whatIsLeftToSpendComesFromTheRecordedBalance() throws Exception {
        save(plan()).andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.spendable.nextPayday").value("2026-12-05"))
                .andExpect(jsonPath("$.overview.spendable.owed").value("3000000.00"))
                .andExpect(jsonPath("$.overview.spendable.amount").value("15000000.00"))
                .andExpect(jsonPath("$.overview.spendable.days").value(4))
                .andExpect(jsonPath("$.overview.spendable.perDay").value("3750000.00"))
                .andExpect(jsonPath("$.overview.spendable.outdated").value(true));
    }

    @Test
    void theEmergencyFundGrowsByPaydayFromTodaysSavings() throws Exception {
        entries();
        entry("saving", cat, 9_000_000, "2026-12-01"); // already inside the balance of that day
        entry("saving", cat, 9_000_000, "2026-12-20"); // after today
        save(plan()).andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.emergency.savings").value("12800000.00"))
                .andExpect(jsonPath("$.overview.emergency.target").value("24000000.00"))
                .andExpect(jsonPath("$.overview.emergency.minimum").value("18000000.00"))
                .andExpect(jsonPath("$.overview.emergency.gap").value("11200000.00"))
                .andExpect(jsonPath("$.overview.emergency.months").value("1.6"))
                .andExpect(jsonPath("$.overview.emergency.percent").value("53.3"))
                .andExpect(jsonPath("$.overview.emergency.milestones", hasSize(13)))
                .andExpect(jsonPath("$.overview.emergency.milestones[1].date").value("2027-01-05"))
                .andExpect(jsonPath("$.overview.emergency.milestones[1].withBonus").value("17800000.00"))
                .andExpect(jsonPath("$.overview.emergency.milestones[2].bonus").value("3000000.00"))
                .andExpect(jsonPath("$.overview.emergency.milestones[2].withBonus").value("19800000.00"))
                .andExpect(jsonPath("$.overview.emergency.milestones[2].without").value("16800000.00"))
                .andExpect(jsonPath("$.overview.emergency.reachedWithBonus").value("2027-03-05"))
                .andExpect(jsonPath("$.overview.emergency.reachedWithout").value("2027-04-05"));
        Map<String, Object> nothing = plan();
        nothing.put("emergencyRent", "0");
        nothing.put("emergencyLiving", "0");
        save(nothing).andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.emergency.months").value(nullValue()))
                .andExpect(jsonPath("$.overview.emergency.percent").value(nullValue()))
                .andExpect(jsonPath("$.overview.emergency.reachedWithBonus").value(nullValue()));
    }

    @Test
    void goingOverTheDailyCapWarnsUntilHiddenForThatDay() throws Exception {
        entries();
        save(plan()).andExpect(status().isOk());
        getJson("/api/v1/expense/budgets?month=2026-12").andExpect(jsonPath("$.alerts", hasSize(1)))
                .andExpect(jsonPath("$.alerts[0].level").value("daymax"))
                .andExpect(jsonPath("$.alerts[0].scope").value("plan:2026-12-10"))
                .andExpect(jsonPath("$.alerts[0].amount").value("354839.00"))
                .andExpect(jsonPath("$.alerts[0].spent").value("400000.00"));
        getJson("/api/v1/expense/budgets?month=2026-11").andExpect(jsonPath("$.alerts", hasSize(0)));
        postJson("/api/v1/expense/alerts/dismiss",
                "{\"month\":\"2026-12\",\"scope\":\"plan:2026-12-10\",\"level\":\"daymax\"}")
                .andExpect(status().isNoContent());
        getJson("/api/v1/expense/budgets?month=2026-12").andExpect(jsonPath("$.alerts", hasSize(0)));
        today("2026-12-11");
        entry("expense", cat, 250_000, "2026-12-11"); // over the usual 200k, under the cap
        getJson("/api/v1/expense/budgets?month=2026-12").andExpect(jsonPath("$.alerts", hasSize(1)))
                .andExpect(jsonPath("$.alerts[0].level").value("dayusual"))
                .andExpect(jsonPath("$.alerts[0].amount").value("200000.00"));
    }

    @Test
    void spendingTooFastForThePeriodWarnsAndHidingLastsTheWholePeriod() throws Exception {
        entry("expense", cat, 7_000_000, "2026-12-06");
        save(plan()).andExpect(status().isOk());
        getJson("/api/v1/expense/budgets?month=2026-12").andExpect(jsonPath("$.alerts", hasSize(1)))
                .andExpect(jsonPath("$.alerts[0].level").value("pace"))
                .andExpect(jsonPath("$.alerts[0].scope").value("plan:2026-12-05"))
                .andExpect(jsonPath("$.alerts[0].amount").value("11000000.00"));
        postJson("/api/v1/expense/alerts/dismiss",
                "{\"month\":\"2026-12\",\"scope\":\"plan:2026-12-05\",\"level\":\"pace\"}")
                .andExpect(status().isNoContent());
        today("2026-12-11");
        getJson("/api/v1/expense/budgets?month=2026-12").andExpect(jsonPath("$.alerts", hasSize(0)));
        today("2027-01-01"); // the same pay period, in the next month
        getJson("/api/v1/expense/budgets?month=2027-01")
                .andExpect(jsonPath("$.alerts[?(@.level == 'pace')]", hasSize(0)));
        postJson("/api/v1/expense/alerts/dismiss", "{\"month\":\"2026-12\",\"scope\":\"total\",\"level\":\"pace\"}")
                .andExpect(status().isBadRequest());
        postJson("/api/v1/expense/alerts/dismiss",
                "{\"month\":\"2026-12\",\"scope\":\"plan:2026-12-05\",\"level\":\"over\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void rentAndSavingsOverTheSalaryAllowNothingRatherThanLess() throws Exception {
        Map<String, Object> p = plan();
        p.put("savingPercent", "90");
        save(p).andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.today.max").value("0.00"))
                .andExpect(jsonPath("$.overview.today.cap").value("0.00"))
                .andExpect(jsonPath("$.overview.today.status").value("ok"))
                .andExpect(jsonPath("$.overview.today.overPace").value(false));
    }

    @Test
    void moneyWorkedOutIsRoundedToADong() throws Exception {
        Map<String, Object> p = plan();
        p.put("dailySpend", "200000.55");
        save(p).andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.forecast.periods[0].expected").value("6000017.00"));
    }

    @Test
    void aPaydayLateInTheMonthIsLeftToType() throws Exception {
        read(workbook(Map.of("Kế hoạch tiết kiệm",
                new Object[][] {{"Ngày nhận lương kế tiếp", LocalDate.parse("2026-12-31")}})))
                .andExpect(jsonPath("$.values.payday").doesNotExist())
                .andExpect(jsonPath("$.missing", hasItem("Kế hoạch tiết kiệm: Ngày nhận lương kế tiếp")));
    }

    private ResultActions read(byte[] file) throws Exception {
        return mvc.perform(multipart("/api/v1/expense/plan/read")
                .file(new MockMultipartFile("file", "so.xlsx", null, file)).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private static byte[] workbook(Map<String, Object[][]> sheets) throws IOException {
        try (XSSFWorkbook book = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle date = book.createCellStyle();
            date.setDataFormat(book.createDataFormat().getFormat("yyyy-mm-dd"));
            CellStyle percent = book.createCellStyle();
            percent.setDataFormat(book.createDataFormat().getFormat("0%"));
            for (Map.Entry<String, Object[][]> s : sheets.entrySet()) {
                XSSFSheet sheet = book.createSheet(s.getKey());
                for (int r = 0; r < s.getValue().length; r++) {
                    XSSFRow row = sheet.createRow(r);
                    for (int c = 0; c < s.getValue()[r].length; c++) {
                        Object value = s.getValue()[r][c];
                        if (value instanceof LocalDate d) {
                            row.createCell(c).setCellValue(d);
                            row.getCell(c).setCellStyle(date);
                        } else if (value instanceof Number n) {
                            row.createCell(c).setCellValue(n.doubleValue());
                            if (n.doubleValue() > 0 && n.doubleValue() < 1) {
                                row.getCell(c).setCellStyle(percent);
                            }
                        } else if (value instanceof String t && t.startsWith("=")) {
                            row.createCell(c).setCellFormula(t.substring(1));
                            book.getCreationHelper().createFormulaEvaluator().evaluateFormulaCell(row.getCell(c));
                        } else if (value != null) {
                            row.createCell(c).setCellValue(value.toString());
                        }
                    }
                }
            }
            book.write(out);
            return out.toByteArray();
        }
    }

    @Test
    void readingAWorkbookFindsAssumptionsByLabelAndWritesNothing() throws Exception {
        Map<String, Object[][]> sheets = new LinkedHashMap<>();
        sheets.put("Kế hoạch tiết kiệm", new Object[][] {
                {"KẾ HOẠCH"},
                {"Ngày nhận lương kế tiếp", LocalDate.parse("2026-12-05")},
                {"Lương dự kiến", 20_000_000},
                {"Tiền nhà (trả đầu tháng)", "=2000000*2"},
                {"Tiền nhà tháng sau", 1},
                {"Mục tiêu tiết kiệm (%)", 0.25},
                {"Mức chi tiêu thực tế theo thói quen / ngày", 200_000},
                {"Ngày ghi nhận", LocalDate.parse("2026-12-01")},
                {"Tổng tiền trong tài khoản", 30_000_000},
                {"Trong đó: tiền tiết kiệm", "chưa rõ"}});
        sheets.put("Quỹ dự phòng", new Object[][] {
                {"Tiền nhà / tháng", 4_000_000},
                {"Sinh hoạt tối thiểu / tháng", 4_000_000},
                {"Số tháng cần dự phòng", 3},
                {"Chi thiết yếu / tháng khi siết", 6_000_000},
                {"Thưởng tháng 13 (giả định)", 3_000_000},
                {"Chi Tết dự kiến", 6_000_000},
                {"QUY TẮC DÙNG QUỸ"},
                {"1. Chỉ dùng khi cần"},
                {"2. Bù lại sau"}});
        sheets.put("Dự báo đến Tết", new Object[][] {
                {"DỰ BÁO (mùng 1 = 06/02/2027)"},
                {"Giai đoạn", "Từ ngày"},
                {"Kỳ lương 1", LocalDate.parse("2026-11-20")},
                {"Kỳ lương 2", LocalDate.parse("2026-12-05")},
                {"Thưởng Tháng 13", 10_000_000},
                {"Ngân sách dự kiến chi cho Tết", 8_000_000}});
        read(workbook(sheets)).andExpect(status().isOk())
                .andExpect(jsonPath("$.values.salary").value("20000000"))
                .andExpect(jsonPath("$.values.rent").value("4000000"))
                .andExpect(jsonPath("$.values.savingPercent").value("25"))
                .andExpect(jsonPath("$.values.dailySpend").value("200000"))
                .andExpect(jsonPath("$.values.payday").value("5"))
                .andExpect(jsonPath("$.values.balanceDate").value("2026-12-01"))
                .andExpect(jsonPath("$.values.totalMoney").value("30000000"))
                .andExpect(jsonPath("$.values.savingsBalance").doesNotExist())
                .andExpect(jsonPath("$.values.emergencyMonths").value("3"))
                .andExpect(jsonPath("$.values.emergencyBonus").value("3000000"))
                .andExpect(jsonPath("$.values.forecastFrom").value("2026-11-20"))
                .andExpect(jsonPath("$.values.tetDate").value("2027-02-06"))
                .andExpect(jsonPath("$.values.tetBonus").value("10000000"))
                .andExpect(jsonPath("$.values.tetBudget").value("8000000"))
                .andExpect(jsonPath("$.values.notes").value("1. Chỉ dùng khi cần\n2. Bù lại sau"))
                .andExpect(jsonPath("$.missing", hasSize(1)))
                .andExpect(jsonPath("$.missing[0]").value("Kế hoạch tiết kiệm: Trong đó: tiền tiết kiệm"));
        assertThat(jdbc.queryForObject("select count(*) from expense_plan", Integer.class)).isZero();
    }

    @Test
    void aFileWithoutTheSheetsIsRefused() throws Exception {
        read(workbook(Map.of("Khác", new Object[][] {{"x"}}))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("file"));
        read("không phải excel".getBytes()).andExpect(status().isBadRequest());
        read(new byte[2 * 1024 * 1024 + 1]).andExpect(status().isPayloadTooLarge());
    }
}
