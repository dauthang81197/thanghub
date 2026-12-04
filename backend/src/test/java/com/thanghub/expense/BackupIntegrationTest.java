package com.thanghub.expense;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayInputStream;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Sheet;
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
import org.springframework.context.ApplicationContext;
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

/** Round 3: the exported workbook and its backups, with storage in memory and a movable clock. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class BackupIntegrationTest {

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

    static class MemoryStore implements BackupStore {
        final Map<String, byte[]> files = new ConcurrentHashMap<>();
        int puts;
        boolean configured, failPut, failDelete;

        @Override public boolean configured() { return configured; }

        @Override public void put(String key, byte[] content) {
            if (failPut) {
                throw new IllegalStateException("down");
            }
            puts++;
            files.put(key, content);
        }

        @Override public byte[] get(String key) { return files.get(key); }

        @Override public void delete(String key) {
            if (failDelete) {
                throw new IllegalStateException("down");
            }
            files.remove(key);
        }
    }

    @TestConfiguration
    static class Stores {
        @Bean @Primary MemoryStore memoryStore() { return new MemoryStore(); }
    }

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;
    @Autowired MovableClock clock;
    @Autowired MemoryStore store;
    @Autowired BackupService backups;
    @Autowired ApplicationContext context;

    String bearer;
    String cat;
    String rentCat;

    @BeforeEach
    void setUp() throws Exception {
        clock.now.set(Instant.parse("2026-12-10T05:00:00Z"));
        jdbc.update("delete from expense_backup");
        store.files.clear();
        store.puts = 0;
        store.configured = true;
        store.failPut = store.failDelete = false;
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

    private byte[] bytes(String url) throws Exception {
        return getJson(url).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    }

    private ResultActions backUp() throws Exception {
        return mvc.perform(post("/api/v1/expense/backup").header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private ResultActions importPreview(byte[] file) throws Exception {
        return mvc.perform(multipart("/api/v1/expense/import/preview")
                .file(new MockMultipartFile("file", "so.xlsx", null, file)).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private String firstEntryId() {
        return jdbc.queryForObject("select id::text from expense_entry limit 1", String.class);
    }

    /** Every kind, savings both in the savings category and outside it, decimals and a note that looks like a formula. */
    private void mixedEntries() throws Exception {
        String savings = category("Tiết kiệm");
        entry("income", cat, 20_000_000, "2026-11-05");
        entry("expense", cat, 50_000, "2026-11-06");
        entry("expense", cat, 50_000, "2026-11-06");
        entry("saving", savings, 3_000_000, "2026-11-07");
        entry("withdraw", savings, 500_000, "2026-11-08");
        entry("saving", rentCat, 100_000, "2026-11-09");
        entry("withdraw", rentCat, 40_000, "2026-11-09");
        entry("expense", savings, 10_000, "2026-11-10");
        postJson("/api/v1/expense/entries", "{\"kind\":\"expense\",\"categoryId\":\"" + cat
                + "\",\"amount\":\"1234.56\",\"date\":\"2026-12-01\",\"note\":\"=1+1 ghi chú\"}")
                .andExpect(status().isCreated());
    }

    private List<String> recorded() {
        return jdbc.queryForList("""
                select e.occurred_on || '|' || e.kind || '|' || c.name || '|' || e.amount || '|' || coalesce(e.note, '')
                from expense_entry e join core_category c on c.id = e.category_id order by 1""", String.class);
    }

    @Test
    void theExportedFileComesBackInWithoutNewRowsOrProblems() throws Exception {
        mixedEntries();
        byte[] file = bytes("/api/v1/expense/export");
        importPreview(file).andExpect(status().isOk()).andExpect(jsonPath("$.added").value(0))
                .andExpect(jsonPath("$.duplicates").value(9)).andExpect(jsonPath("$.problems", hasSize(0)));

        List<String> before = recorded();
        jdbc.update("delete from expense_entry");
        mvc.perform(multipart("/api/v1/expense/import").file(new MockMultipartFile("file", "so.xlsx", null, file))
                .header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isOk());
        assertThat(recorded()).isEqualTo(before);
    }

    @Test
    void textStaysTextAndSavingsAreWrittenAsTheOriginalSheetDoes() throws Exception {
        mixedEntries();
        try (XSSFWorkbook book = new XSSFWorkbook(new ByteArrayInputStream(bytes("/api/v1/expense/export")))) {
            Sheet sheet = book.getSheet("Giao dịch");
            assertThat(sheet.getRow(4).getCell(1).getStringCellValue()).isEqualTo("Chi"); // withdraw, savings category
            assertThat(sheet.getRow(5).getCell(1).getStringCellValue()).isEqualTo("Chi");
            assertThat(sheet.getRow(5).getCell(3).getNumericCellValue()).isEqualTo(-500_000d);
            assertThat(sheet.getRow(9).getCell(4).getCellType()).isEqualTo(CellType.STRING);
            assertThat(book.getSheet("Tổng hợp")).isNotNull();
            assertThat(book.getSheet("Chi theo danh mục")).isNotNull();
            assertThat(book.getSheet("Quỹ dự phòng")).isNull(); // no plan yet
        }
    }

    @Test
    void thePlanInTheFileIsReadBackByFillingFromExcel() throws Exception {
        entries();
        Map<String, Object> p = plan();
        p.put("savingPercent", "12.5");
        p.put("notes", "Dòng một\n\n  - ý phụ");
        save(p).andExpect(status().isOk());
        String body = mvc.perform(multipart("/api/v1/expense/plan/read")
                .file(new MockMultipartFile("file", "so.xlsx", null, bytes("/api/v1/expense/export")))
                .header(HttpHeaders.AUTHORIZATION, bearer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.missing", hasSize(0)))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        Map<String, Object> values = JsonPath.read(body, "$.values");
        p.remove("excludedCategoryIds");
        p.remove("dues");
        assertThat(values).isEqualTo(p);
    }

    @Test
    void aBackupFollowsEveryChangeAndNothingElse() throws Exception {
        backups.backUpIfChanged();
        assertThat(store.puts).isZero(); // nothing recorded
        entry("expense", cat, 100_000, "2026-12-10");
        backups.backUpIfChanged();
        assertThat(store.files).containsOnlyKeys("backup/expense/chi-tieu-2026-12-10.xlsx");
        backups.backUpIfChanged();
        today("2026-12-11"); // a new day alone is no change
        backups.backUpIfChanged();
        assertThat(store.puts).isEqualTo(1);
        mvc.perform(put("/api/v1/expense/entries/" + firstEntryId()).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"kind\":\"expense\",\"categoryId\":\"" + cat
                        + "\",\"amount\":\"150000\",\"date\":\"2026-12-10\"}")).andExpect(status().isOk());
        backups.backUpIfChanged();
        assertThat(store.puts).isEqualTo(2);

        mvc.perform(patch("/api/v1/categories/" + cat).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Ăn ngoài\"}")).andExpect(status().isOk());
        backups.backUpIfChanged();
        save(plan()).andExpect(status().isOk());
        backups.backUpIfChanged();
        mvc.perform(delete("/api/v1/expense/entries/" + firstEntryId()).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        backups.backUpIfChanged();
        assertThat(store.puts).isEqualTo(4); // the delete left no entry: the good backup stays
        entry("expense", cat, 200_000, "2026-12-11");
        backups.backUpIfChanged();
        assertThat(store.puts).isEqualTo(5);
        assertThat(store.files).hasSize(2);
        getJson("/api/v1/expense/backup").andExpect(jsonPath("$.upToDate").value(true))
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.auto").value(false))
                .andExpect(jsonPath("$.files", hasSize(2)))
                .andExpect(jsonPath("$.files[0].day").value("2026-12-11"))
                .andExpect(jsonPath("$.files[0].entries").value(1));
        getJson("/api/v1/expense/backup/2026-12-10")
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("chi-tieu-2026-12-10.xlsx")));
        assertThat(bytes("/api/v1/expense/backup/2026-12-10"))
                .isEqualTo(store.files.get("backup/expense/chi-tieu-2026-12-10.xlsx"));
        getJson("/api/v1/expense/backup/2026-01-01").andExpect(status().isNotFound());
    }

    @Test
    void askingForABackupNowNeedsSomethingToKeep() throws Exception {
        backUp().andExpect(status().isBadRequest());
        entry("expense", cat, 100_000, "2026-12-10");
        backUp().andExpect(status().isOk()).andExpect(jsonPath("$.files", hasSize(1)));
        backUp().andExpect(status().isOk()); // unchanged, written again over today's
        assertThat(store.puts).isEqualTo(2);
        assertThat(store.files).hasSize(1);
    }

    @Test
    void onlyTheNewestThirtyDaysAreKeptAndAFailedDeleteIsTriedAgain() throws Exception {
        entry("expense", cat, 100_000, "2026-12-10");
        LocalDate day = LocalDate.parse("2026-12-10");
        for (int i = 0; i < 30; i++) {
            today(day.plusDays(i).toString());
            backUp().andExpect(status().isOk());
        }
        store.failDelete = true;
        today(day.plusDays(30).toString());
        bearer = "Bearer " + accessToken(); // the first session is over after thirty days
        backUp().andExpect(status().isOk()).andExpect(jsonPath("$.files", hasSize(31)));
        store.failDelete = false;
        today(day.plusDays(31).toString());
        bearer = "Bearer " + accessToken(); // the first session is over after thirty days
        backUp().andExpect(status().isOk()).andExpect(jsonPath("$.files", hasSize(30)))
                .andExpect(jsonPath("$.files[29].day").value("2026-12-12"));
        assertThat(store.files).hasSize(30);
    }

    @Test
    void aFailedUploadKeepsWhatWasThereSaysSoAndIsRetried() throws Exception {
        entry("expense", cat, 100_000, "2026-12-10");
        backups.backUpIfChanged();
        entry("expense", cat, 200_000, "2026-12-10");
        store.failPut = true;
        backups.backUpIfChanged();
        getJson("/api/v1/expense/backup").andExpect(jsonPath("$.upToDate").value(false))
                .andExpect(jsonPath("$.failure.reason").value("Không kết nối được nơi sao lưu, hãy thử lại sau"))
                .andExpect(jsonPath("$.files[0].entries").value(1));
        backUp().andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Không kết nối được nơi sao lưu, hãy thử lại sau"));
        store.failPut = false;
        backups.backUpIfChanged();
        getJson("/api/v1/expense/backup").andExpect(jsonPath("$.upToDate").value(true))
                .andExpect(jsonPath("$.failure").value(nullValue()))
                .andExpect(jsonPath("$.files[0].entries").value(2));
    }

    @Test
    void aFailureIsRetriedEvenWhenNothingChangedSince() throws Exception {
        entry("expense", cat, 100_000, "2026-12-10");
        backups.backUpIfChanged();
        store.failPut = true;
        backUp().andExpect(status().isServiceUnavailable());
        store.failPut = false;
        backups.backUpIfChanged();
        getJson("/api/v1/expense/backup").andExpect(jsonPath("$.failure").value(nullValue()));
        assertThat(store.puts).isEqualTo(2);
        backups.backUpIfChanged();
        assertThat(store.puts).isEqualTo(2);
    }

    @Test
    void aDayExcelCannotHoldIsKeptAsText() throws Exception {
        entry("expense", cat, 100_000, "0226-12-10");
        try (XSSFWorkbook book = new XSSFWorkbook(new ByteArrayInputStream(bytes("/api/v1/expense/export")))) {
            assertThat(book.getSheet("Giao dịch").getRow(1).getCell(0).getStringCellValue()).isEqualTo("0226-12-10");
        }
    }

    @Test
    void withoutStorageTheFileCanStillBeDownloaded() throws Exception {
        entry("expense", cat, 100_000, "2026-12-10");
        backups.backUpIfChanged();
        store.configured = false;
        getJson("/api/v1/expense/export").andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        org.hamcrest.Matchers.containsString("chi-tieu-2026-12-10.xlsx")));
        getJson("/api/v1/expense/backup").andExpect(jsonPath("$.configured").value(false));
        backUp().andExpect(status().isServiceUnavailable());
        getJson("/api/v1/expense/backup/2026-12-10").andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/v1/expense/export")).andExpect(status().isUnauthorized());
    }

    @Test
    void nothingUploadsByItselfUnlessAskedFor() {
        assertThat(context.getBeanNamesForType(BackupJob.class)).isEmpty();
    }
}
