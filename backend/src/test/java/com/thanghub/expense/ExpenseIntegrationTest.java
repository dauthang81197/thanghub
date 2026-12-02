package com.thanghub.expense;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

    // ---- story 2.2: month summary ----

    @Test
    void summaryHasIncomeExpenseAndBalance_S2AC1() throws Exception {
        String salary = category("Lương");
        String food = category("Ăn uống");
        entry("income", "6000000", "2026-12-03", salary, null).andExpect(status().isCreated());
        entry("income", "4000000", "2026-12-10", salary, null).andExpect(status().isCreated());
        entry("expense", "3000000", "2026-12-04", food, null).andExpect(status().isCreated());
        entry("expense", "2000000", "2026-12-05", food, null).andExpect(status().isCreated());

        getJson("/api/v1/expense/summary?month=2026-12")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-12"))
                .andExpect(jsonPath("$.totalIncome").value("10000000.00"))
                .andExpect(jsonPath("$.totalExpense").value("5000000.00"))
                .andExpect(jsonPath("$.balance").value("5000000.00"));

        entry("expense", "9000000", "2026-12-06", food, null).andExpect(status().isCreated());
        getJson("/api/v1/expense/summary?month=2026-12")
                .andExpect(jsonPath("$.balance").value("-4000000.00"));
    }

    @Test
    void summaryGroupsByCategorySplitByKindLargestFirst_S2AC2() throws Exception {
        String food = category("Ăn uống");
        String travel = category("Đi lại");
        String salary = category("Lương");
        entry("expense", "30000", "2026-12-02", food, null).andExpect(status().isCreated());
        entry("expense", "70000", "2026-12-03", food, null).andExpect(status().isCreated());
        entry("expense", "50000", "2026-12-04", travel, null).andExpect(status().isCreated());
        entry("income", "10000000", "2026-12-05", salary, null).andExpect(status().isCreated());

        getJson("/api/v1/expense/summary?month=2026-12")
                .andExpect(jsonPath("$.expenseByCategory.length()").value(2))
                .andExpect(jsonPath("$.expenseByCategory[0].name").value("Ăn uống"))
                .andExpect(jsonPath("$.expenseByCategory[0].total").value("100000.00"))
                .andExpect(jsonPath("$.expenseByCategory[1].name").value("Đi lại"))
                .andExpect(jsonPath("$.expenseByCategory[1].total").value("50000.00"))
                .andExpect(jsonPath("$.incomeByCategory.length()").value(1))
                .andExpect(jsonPath("$.incomeByCategory[0].name").value("Lương"))
                .andExpect(jsonPath("$.incomeByCategory[0].total").value("10000000.00"));
    }

    @Test
    void summaryDefaultsToTheCurrentMonthInVietnam_S2AC3() throws Exception {
        String month = java.time.YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString();
        getJson("/api/v1/expense/summary").andExpect(jsonPath("$.month").value(month));
    }

    @Test
    void summaryFollowsTheChosenMonthAndItsBoundaries_S2AC4() throws Exception {
        String cat = category("Ăn uống");
        entry("expense", "100", "2026-11-30", cat, null).andExpect(status().isCreated());
        entry("expense", "200", "2026-12-01", cat, null).andExpect(status().isCreated());
        entry("expense", "400", "2026-12-31", cat, null).andExpect(status().isCreated());
        entry("expense", "800", "2027-01-01", cat, null).andExpect(status().isCreated());

        getJson("/api/v1/expense/summary?month=2026-11").andExpect(jsonPath("$.totalExpense").value("100.00"));
        getJson("/api/v1/expense/summary?month=2026-12").andExpect(jsonPath("$.totalExpense").value("600.00"));
        getJson("/api/v1/expense/summary?month=2027-01").andExpect(jsonPath("$.totalExpense").value("800.00"));
        getJson("/api/v1/expense/summary?month=12-2026").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("month"));
    }

    @Test
    void emptyMonthSummaryIsZeroNotAnError_S2AC6() throws Exception {
        getJson("/api/v1/expense/summary?month=2020-01")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value("0.00"))
                .andExpect(jsonPath("$.totalExpense").value("0.00"))
                .andExpect(jsonPath("$.balance").value("0.00"))
                .andExpect(jsonPath("$.expenseByCategory.length()").value(0))
                .andExpect(jsonPath("$.incomeByCategory.length()").value(0));
    }

    @Test
    void summaryAddsMoneyExactly_S2AC7() throws Exception {
        String cat = category("Lặt vặt");
        for (String amount : List.of("0.10", "0.20", "0.30")) {
            entry("expense", amount, "2026-12-02", cat, null).andExpect(status().isCreated());
        }
        getJson("/api/v1/expense/summary?month=2026-12")
                .andExpect(jsonPath("$.totalExpense").value("0.60"));
    }

    @Test
    void aMonthWithTwoThousandEntriesLoadsUnderThreeSeconds_S2AC9() throws Exception {
        String cat = category("Ăn uống");
        jdbc.batchUpdate("""
                insert into expense_entry (id, kind, amount, currency, occurred_on, category_id, created_at)
                values (?, 'expense', 1000, 'VND', date '2026-12-15', ?::uuid, now())""",
                java.util.stream.IntStream.range(0, 2000)
                        .mapToObj(i -> new Object[] {com.thanghub.core.common.UuidV7.next(), cat}).toList());

        long start = System.nanoTime();
        getJson("/api/v1/expense/summary?month=2026-12")
                .andExpect(jsonPath("$.totalExpense").value("2000000.00"));
        getJson("/api/v1/expense/entries?month=2026-12").andExpect(jsonPath("$.length()").value(2000));
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(3000);
    }

    @Test
    void summaryNeedsAToken_S2AC10() throws Exception {
        mvc.perform(get("/api/v1/expense/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    // ---- story 2.3: edit, delete, rename, archive ----

    private String entryId(ResultActions created) throws Exception {
        return JsonPath.read(created.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(),
                "$.id");
    }

    private ResultActions putEntry(String id, String kind, String amount, String date, String categoryId)
            throws Exception {
        String json = "{\"kind\":" + quote(kind) + ",\"amount\":" + quote(amount) + ",\"date\":" + quote(date)
                + ",\"categoryId\":" + quote(categoryId) + ",\"note\":null}";
        return mvc.perform(put("/api/v1/expense/entries/" + id).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions deleteEntry(String id) throws Exception {
        return mvc.perform(delete("/api/v1/expense/entries/" + id).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private ResultActions patchCategory(String id, String name) throws Exception {
        return mvc.perform(patch("/api/v1/categories/" + id).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":" + quote(name) + "}"));
    }

    private ResultActions categoryAction(String id, String action) throws Exception {
        return mvc.perform(post("/api/v1/categories/" + id + "/" + action).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private void assertSummary(String month, String expenseTotal, String... categoryTotals) throws Exception {
        ResultActions r = getJson("/api/v1/expense/summary?month=" + month)
                .andExpect(jsonPath("$.totalExpense").value(expenseTotal));
        for (int i = 0; i + 1 < categoryTotals.length; i += 2) {
            String name = categoryTotals[i];
            String total = categoryTotals[i + 1];
            r.andExpect(jsonPath("$.expenseByCategory[?(@.name=='" + name + "')].total").value(total));
        }
    }

    @Test
    void editingAnEntryUpdatesTheMonthTotals_S3AC1() throws Exception {
        String food = category("Ăn uống");
        String travel = category("Đi lại");
        String id = entryId(entry("expense", "50000", "2026-12-02", food, "phở"));
        assertSummary("2026-12", "50000.00", "Ăn uống", "50000.00");

        putEntry(id, "expense", "80000", "2026-12-02", travel)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value("80000.00"))
                .andExpect(jsonPath("$.categoryName").value("Đi lại"));

        assertSummary("2026-12", "80000.00", "Đi lại", "80000.00");
        getJson("/api/v1/expense/summary?month=2026-12")
                .andExpect(jsonPath("$.expenseByCategory.length()").value(1));
    }

    @Test
    void movingAnEntryToAnotherMonthUpdatesBothMonths_S3AC2() throws Exception {
        String cat = category("Ăn uống");
        String id = entryId(entry("expense", "1000", "2026-12-02", cat, null));
        putEntry(id, "expense", "1000", "2026-11-20", cat).andExpect(status().isOk());

        assertSummary("2026-12", "0.00");
        assertSummary("2026-11", "1000.00");
        getJson("/api/v1/expense/entries?month=2026-12").andExpect(jsonPath("$.length()").value(0));
        getJson("/api/v1/expense/entries?month=2026-11").andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void invalidEditLeavesTheEntryUntouched_S3AC3() throws Exception {
        String food = category("Ăn uống");
        String old = category("Cũ");
        String id = entryId(entry("expense", "50000", "2026-12-02", food, null));
        categoryAction(old, "archive").andExpect(status().isOk());

        putEntry(id, "expense", "-5", "2026-12-02", food)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("amount"));
        putEntry(id, "expense", "100", "2026-12-02", null)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("categoryId"));
        putEntry(id, "expense", "100", "2026-12-02", old)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.field").value("categoryId"));

        assertSummary("2026-12", "50000.00", "Ăn uống", "50000.00");
    }

    @Test
    void anEntryInAnArchivedCategoryCanStillBeEditedKeepingIt_S3AC3() throws Exception {
        String cat = category("Ăn uống");
        String id = entryId(entry("expense", "50000", "2026-12-02", cat, null));
        categoryAction(cat, "archive").andExpect(status().isOk());

        putEntry(id, "expense", "70000", "2026-12-02", cat).andExpect(status().isOk());
        assertSummary("2026-12", "70000.00", "Ăn uống", "70000.00");
    }

    @Test
    void deletingAnEntryRemovesItAndLowersTheTotal_S3AC4() throws Exception {
        String cat = category("Ăn uống");
        String keep = entryId(entry("expense", "30000", "2026-12-02", cat, null));
        String drop = entryId(entry("expense", "70000", "2026-12-03", cat, null));

        deleteEntry(drop).andExpect(status().isNoContent());

        assertSummary("2026-12", "30000.00", "Ăn uống", "30000.00");
        String body = getJson("/api/v1/expense/entries?month=2026-12").andReturn().getResponse().getContentAsString();
        List<String> ids = JsonPath.read(body, "$[*].id");
        assertThat(ids).containsExactly(keep);
        assertThat(count("expense_entry")).isEqualTo(1);
    }

    @Test
    void editingOrDeletingAMissingEntryIs404_S3AC6() throws Exception {
        String cat = category("Ăn uống");
        String gone = entryId(entry("expense", "1000", "2026-12-02", cat, null));
        deleteEntry(gone).andExpect(status().isNoContent());

        for (ResultActions r : List.of(
                putEntry(gone, "expense", "1000", "2026-12-02", cat),
                deleteEntry(gone),
                deleteEntry("0198a0a0-0000-7000-8000-000000000000"))) {
            r.andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
    }

    @Test
    void renamingACategoryShowsTheNewNameOnOldEntriesAndTheDashboard_S3AC7() throws Exception {
        String cat = category("Ăn uống");
        entry("expense", "1000", "2026-12-02", cat, null).andExpect(status().isCreated());

        patchCategory(cat, "Ăn ngoài").andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Ăn ngoài"));

        getJson("/api/v1/expense/entries?month=2026-12").andExpect(jsonPath("$[0].categoryName").value("Ăn ngoài"));
        assertSummary("2026-12", "1000.00", "Ăn ngoài", "1000.00");
    }

    @Test
    void renameRejectsBlankAndDuplicateNamesButAllowsAChangeOfCase_S3AC7() throws Exception {
        String food = category("Ăn uống");
        category("Đi lại");

        patchCategory(food, " ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("name"));
        patchCategory(food, "đi LẠI").andExpect(status().isConflict()).andExpect(jsonPath("$.field").value("name"));
        patchCategory(food, "ĂN UỐNG").andExpect(status().isOk());
        patchCategory("0198a0a0-0000-7000-8000-000000000000", "X").andExpect(status().isNotFound());
    }

    @Test
    void anArchivedCategoryKeepsItsOldEntriesButTakesNoNewOnes_S3AC8() throws Exception {
        String cat = category("Ăn uống");
        entry("expense", "1000", "2026-12-02", cat, null).andExpect(status().isCreated());

        categoryAction(cat, "archive").andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(true));

        entry("expense", "500", "2026-12-03", cat, null)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("categoryId"));
        getJson("/api/v1/expense/entries?month=2026-12").andExpect(jsonPath("$[0].categoryName").value("Ăn uống"));
        assertSummary("2026-12", "1000.00", "Ăn uống", "1000.00");
        getJson("/api/v1/categories").andExpect(jsonPath("$[0].archived").value(true));
    }

    @Test
    void unarchivingMakesTheCategoryUsableAgain_S3AC9() throws Exception {
        String cat = category("Ăn uống");
        categoryAction(cat, "archive").andExpect(status().isOk());
        categoryAction(cat, "unarchive").andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(false));

        entry("expense", "500", "2026-12-03", cat, null).andExpect(status().isCreated());
    }

    @Test
    void theNewApisNeedAToken_S3AC10() throws Exception {
        String id = "0198a0a0-0000-7000-8000-000000000000";
        for (var request : List.of(
                put("/api/v1/expense/entries/" + id).contentType(MediaType.APPLICATION_JSON).content("{}"),
                delete("/api/v1/expense/entries/" + id),
                patch("/api/v1/categories/" + id).contentType(MediaType.APPLICATION_JSON).content("{}"),
                post("/api/v1/categories/" + id + "/archive"),
                post("/api/v1/categories/" + id + "/unarchive"))) {
            mvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        }
    }
}
