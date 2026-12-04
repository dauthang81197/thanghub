package com.thanghub.expense;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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

/** Importing a workbook and the several-month report. Every figure here is made up. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class ImportReportIntegrationTest {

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
        jdbc.update("delete from expense_income_target");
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

    private ResultActions getJson(String url) throws Exception {
        return mvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions upload(String url, byte[] file) throws Exception {
        return mvc.perform(multipart(url).file(new MockMultipartFile("file", "so.xlsx", null, file))
                .header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private ResultActions preview(byte[] file) throws Exception {
        return upload("/api/v1/expense/import/preview", file);
    }

    private ResultActions run(byte[] file) throws Exception {
        return upload("/api/v1/expense/import", file);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private static Object[] row(Object date, Object kind, Object category, Object amount, Object note) {
        return new Object[] {date, kind, category, amount, note};
    }

    private static Object[] row(String date, String kind, String category, long amount, String note) {
        return row((Object) LocalDate.parse(date), kind, category, amount, note);
    }

    private static final Object[] HEADER = {"Ngày", "Loại", "Danh mục", "Số tiền", "Ghi chú"};

    private static byte[] workbook(String sheetName, Object[]... rows) throws IOException {
        try (XSSFWorkbook book = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            book.createSheet("Dashboard").createRow(0).createCell(0).setCellValue("bỏ qua");
            XSSFSheet sheet = book.createSheet(sheetName);
            CellStyle date = book.createCellStyle();
            date.setDataFormat(book.createDataFormat().getFormat("yyyy-mm-dd"));
            for (int r = 0; r < rows.length; r++) {
                XSSFRow line = sheet.createRow(r);
                for (int c = 0; c < rows[r].length; c++) {
                    Object value = rows[r][c];
                    if (value instanceof LocalDate d) {
                        line.createCell(c).setCellValue(d);
                        line.getCell(c).setCellStyle(date);
                    } else if (value instanceof Number n) {
                        line.createCell(c).setCellValue(n.doubleValue());
                    } else if (value != null) {
                        line.createCell(c).setCellValue(value.toString());
                    }
                }
            }
            book.write(out);
            return out.toByteArray();
        }
    }

    private static byte[] transactions(Object[]... rows) throws IOException {
        Object[][] all = new Object[rows.length + 1][];
        all[0] = HEADER;
        System.arraycopy(rows, 0, all, 1, rows.length);
        return workbook("Giao dịch", all);
    }

    private static byte[] sample() throws IOException {
        return transactions(
                row("2026-09-01", "Thu", "Lương", 10_000_000, "lương"),
                row("2026-09-03", "Chi", "Ăn uống", 100_000, "phở"),
                row("2026-09-15", "Chi", "Tiết kiệm", 3_000_000, "gửi"),
                row("2026-10-02", "Chi", "Tiết kiệm", -1_000_000, "rút"),
                row("2026-10-10", "Chi", "Ăn uống", 200_000, null));
    }

    @Test
    void previewTellsWhatWouldHappenAndWritesNothing() throws Exception {
        preview(sample()).andExpect(status().isOk())
                .andExpect(jsonPath("$.added").value(5))
                .andExpect(jsonPath("$.duplicates").value(0))
                .andExpect(jsonPath("$.newCategories").value(org.hamcrest.Matchers.contains("Lương", "Ăn uống", "Tiết kiệm")))
                .andExpect(jsonPath("$.problems").isEmpty())
                .andExpect(jsonPath("$.months[0].month").value("2026-09"))
                .andExpect(jsonPath("$.months[0].rows").value(3))
                .andExpect(jsonPath("$.months[0].income").value("10000000.00"))
                .andExpect(jsonPath("$.months[0].expense").value("100000.00"))
                .andExpect(jsonPath("$.months[0].saved").value("3000000.00"))
                .andExpect(jsonPath("$.months[1].withdrawn").value("1000000.00"))
                .andExpect(jsonPath("$.months[1].netSaving").value("-1000000.00"))
                .andExpect(jsonPath("$.months[1].saved").value("0.00"));
        assertThat(count("expense_entry")).isZero();
        assertThat(count("core_category")).isZero();
    }

    @Test
    void importWritesTheRowsAndSavingsStayOutOfIncomeAndSpending() throws Exception {
        run(sample()).andExpect(status().isOk()).andExpect(jsonPath("$.added").value(5));
        assertThat(count("expense_entry")).isEqualTo(5);
        assertThat(jdbc.queryForObject("select count(*) from expense_entry where kind = 'withdraw' and amount = 1000000"
                + " and occurred_on = date '2026-10-02'", Integer.class)).isOne();
        getJson("/api/v1/expense/summary?month=2026-09")
                .andExpect(jsonPath("$.totalIncome").value("10000000.00"))
                .andExpect(jsonPath("$.totalExpense").value("100000.00"))
                .andExpect(jsonPath("$.balance").value("9900000.00"))
                .andExpect(jsonPath("$.totalSaved").value("3000000.00"))
                .andExpect(jsonPath("$.netSaving").value("3000000.00"))
                .andExpect(jsonPath("$.savingRate").value("30.0"))
                .andExpect(jsonPath("$.expenseByCategory.length()").value(1));
        getJson("/api/v1/expense/summary?month=2026-10")
                .andExpect(jsonPath("$.netSaving").value("-1000000.00"))
                .andExpect(jsonPath("$.totalExpense").value("200000.00"))
                .andExpect(jsonPath("$.savingRate").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void importingAgainAddsNothingAndRepeatsAreCounted() throws Exception {
        run(sample());
        preview(sample()).andExpect(jsonPath("$.added").value(0)).andExpect(jsonPath("$.duplicates").value(5));
        run(sample()).andExpect(jsonPath("$.added").value(0)).andExpect(jsonPath("$.newCategories").isEmpty());
        assertThat(count("expense_entry")).isEqualTo(5);

        Object[] coffee = row("2026-09-04", "Chi", "Ăn uống", 20_000, "cà phê");
        run(transactions(coffee)).andExpect(jsonPath("$.added").value(1));
        run(transactions(coffee, coffee)).andExpect(jsonPath("$.added").value(1))
                .andExpect(jsonPath("$.duplicates").value(1))
                .andExpect(jsonPath("$.months[0].expense").value("40000.00"));
        assertThat(count("expense_entry")).isEqualTo(7);
    }

    @Test
    void blankRowsAndTheTotalsUnderTheTableAreIgnored() throws Exception {
        run(transactions(
                row("2026-09-01", "Chi", "Ăn uống", 1_000, null),
                new Object[0],
                row((Object) "TỔNG KẾT THÁNG", null, null, null, null),
                row((Object) "Tổng thu", null, null, 5_000, null)))
                .andExpect(jsonPath("$.added").value(1)).andExpect(jsonPath("$.problems").isEmpty());
    }

    @Test
    void wrongRowsAreListedAndTheOthersStillComeIn() throws Exception {
        Object day = LocalDate.parse("2026-09-01");
        run(transactions(
                row((Object) "hôm qua", "Chi", "Ăn uống", 1000, null),
                row((Object) null, "Chi", "Ăn uống", 1000, null),
                row(day, "Mượn", "Ăn uống", 1000, null),
                row(day, "Chi", null, 1000, null),
                row(day, "Chi", "Ăn uống", "mười nghìn", null),
                row(day, "Chi", "Ăn uống", -5, null),
                row(day, "Chi", "Tiết kiệm", 0, null),
                row(day, "Thu", "Lương", -5, null),
                row(day, null, "Ăn uống", 1000, null),
                row(day, "Chi", "Ăn uống", 1.005, null),
                row(day, "chi", "Ăn uống", 7000, "được")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.added").value(1))
                .andExpect(jsonPath("$.problems.length()").value(10))
                .andExpect(jsonPath("$.problems[0].row").value(2))
                .andExpect(jsonPath("$.problems[0].reason").value("Ngày bị thiếu hoặc không phải ô kiểu ngày"))
                .andExpect(jsonPath("$.problems[9].row").value(11));
        assertThat(count("expense_entry")).isOne();
    }

    @Test
    void categoriesMatchWithoutCaseAndAnArchivedOneIsStillUsed() throws Exception {
        String body = postJson("/api/v1/categories", "{\"name\":\"Ăn uống\"}").andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        postJson("/api/v1/categories/" + JsonPath.read(body, "$.id") + "/archive", "").andExpect(status().isOk());
        run(transactions(
                row("2026-09-01", "Chi", "ĂN UỐNG", 1_000, null),
                row("2026-09-02", "Chi", "Đi lại", 2_000, null),
                row("2026-09-03", "Chi", "đi lại", 3_000, null)))
                .andExpect(jsonPath("$.added").value(3))
                .andExpect(jsonPath("$.newCategories").value(org.hamcrest.Matchers.contains("Đi lại")));
        assertThat(count("core_category")).isEqualTo(2);
    }

    @Test
    void aFileThatCannotBeReadChangesNothing() throws Exception {
        run("không phải excel".getBytes()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("file"))
                .andExpect(jsonPath("$.detail").value("Không đọc được file. Chỉ nhận file Excel .xlsx"));
        byte[] whole = sample();
        run(java.util.Arrays.copyOf(whole, whole.length / 2)).andExpect(status().isBadRequest());
        run(workbook("Khác", HEADER)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("File không có sheet \"Giao dịch\""));
        run(workbook("Giao dịch", new Object[] {"Ngày", "Loại", "Số tiền"})).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Sheet \"Giao dịch\" thiếu cột: Danh mục, Ghi chú"));
        run(new byte[2 * 1024 * 1024 + 1]).andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.detail").value("File tối đa 2 MB"));
        Object[][] many = new Object[5001][];
        java.util.Arrays.fill(many, row("2026-09-01", "Chi", "Ăn uống", 1_000, null));
        run(transactions(many)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Sheet \"Giao dịch\" có quá 5000 dòng"));
        assertThat(count("expense_entry")).isZero();
        assertThat(count("core_category")).isZero();
    }

    @Test
    void savingsCanBeRecordedByHandAndDoNotCountAgainstBudgets() throws Exception {
        String body = postJson("/api/v1/categories", "{\"name\":\"Tiết kiệm\"}").andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        String id = JsonPath.read(body, "$.id");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .put("/api/v1/expense/budgets/total?month=2026-09").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":\"100\"}"))
                .andExpect(status().is2xxSuccessful());
        for (String kind : List.of("saving", "withdraw")) {
            postJson("/api/v1/expense/entries", "{\"kind\":\"" + kind + "\",\"amount\":\"500\",\"date\":\"2026-09-01\","
                    + "\"categoryId\":\"" + id + "\"}").andExpect(status().isCreated())
                    .andExpect(jsonPath("$.kind").value(kind));
        }
        getJson("/api/v1/expense/summary?month=2026-09")
                .andExpect(jsonPath("$.totalExpense").value("0.00"))
                .andExpect(jsonPath("$.totalIncome").value("0.00"))
                .andExpect(jsonPath("$.expenseByCategory").isEmpty())
                .andExpect(jsonPath("$.incomeByCategory").isEmpty());
        getJson("/api/v1/expense/budgets?month=2026-09").andExpect(jsonPath("$.total.spent").value("0.00"))
                .andExpect(jsonPath("$.total.percent").value(0)).andExpect(jsonPath("$.alerts").isEmpty());
    }

    @Test
    void reportPutsMonthsSideBySide() throws Exception {
        run(sample());
        getJson("/api/v1/expense/report")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-09"))
                .andExpect(jsonPath("$.to").value("2026-10"))
                .andExpect(jsonPath("$.months[0].savingRate").value("30.0"))
                // A month that is over divides by its length; the month of the newest entry only up to that day.
                .andExpect(jsonPath("$.months[0].days").value(30))
                .andExpect(jsonPath("$.months[0].dailyExpense").value("3333.00"))
                .andExpect(jsonPath("$.months[1].days").value(10))
                .andExpect(jsonPath("$.months[1].dailyExpense").value("20000.00"))
                .andExpect(jsonPath("$.months[1].netSaving").value("-1000000.00"))
                .andExpect(jsonPath("$.months[1].savingRate").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.total.expense").value("300000.00"))
                .andExpect(jsonPath("$.total.netSaving").value("2000000.00"))
                .andExpect(jsonPath("$.total.days").value(40))
                .andExpect(jsonPath("$.total.dailyExpense").value("7500.00"))
                .andExpect(jsonPath("$.categories.length()").value(1))
                .andExpect(jsonPath("$.categories[0].name").value("Ăn uống"))
                .andExpect(jsonPath("$.categories[0].byMonth").value(org.hamcrest.Matchers.contains("100000.00", "200000.00")))
                .andExpect(jsonPath("$.categories[0].share").value("100.0"))
                .andExpect(jsonPath("$.categories[0].monthlyAverage").value("150000.00"))
                .andExpect(jsonPath("$.days.length()").value(2))
                .andExpect(jsonPath("$.days[0].date").value("2026-09-03"));
    }

    @Test
    void aMistypedFutureYearDoesNotHideTheRealMonths() throws Exception {
        run(transactions(
                row("2026-09-01", "Chi", "Ăn uống", 1_000, null),
                row("2026-10-20", "Chi", "Ăn uống", 1_000, null),
                row("2062-10-01", "Chi", "Ăn uống", 1_000, null)));
        getJson("/api/v1/expense/report").andExpect(jsonPath("$.from").value("2026-09"))
                .andExpect(jsonPath("$.to").value("2026-10"))
                .andExpect(jsonPath("$.months[1].days").value(20));
    }

    @Test
    void reportKeepsToTwentyFourMonthsAndCopesWithNothing() throws Exception {
        getJson("/api/v1/expense/report").andExpect(status().isOk())
                .andExpect(jsonPath("$.months.length()").value(1))
                .andExpect(jsonPath("$.total.dailyExpense").value("0.00"))
                .andExpect(jsonPath("$.categories").isEmpty());
        run(transactions(
                row("2020-01-01", "Chi", "Ăn uống", 1_000, null),
                row("2026-10-01", "Chi", "Ăn uống", 1_000, null)));
        getJson("/api/v1/expense/report").andExpect(jsonPath("$.from").value("2024-11"))
                .andExpect(jsonPath("$.months.length()").value(24));
        getJson("/api/v1/expense/report?from=2020-01&to=2026-10").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("from"));
        getJson("/api/v1/expense/report?from=2026-10&to=2026-09").andExpect(status().isBadRequest());
        getJson("/api/v1/expense/report?from=abc").andExpect(status().isBadRequest());
    }
}
