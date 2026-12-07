package com.thanghub.core.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** The chat end to end with a scripted model: nothing changes without confirmation, and analysis cannot write. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    "app.assistant.api-key=test-key",
    "app.assistant.query-password=read-only-pass'word"
})
class ChatIntegrationTest {
    private static final String URL = "/api/v1/assistant/messages";
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};
    private static final FakeClaude CLAUDE = new FakeClaude();

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void claude(DynamicPropertyRegistry registry) {
        registry.add("app.assistant.base-url", CLAUDE::url);
    }

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;
    @Autowired QueryTool query;

    String bearer;
    final String today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString();

    @BeforeEach
    void loginAndCleanUp() throws Exception {
        for (String table : List.of("expense_goal_deposit", "expense_goal", "expense_income_target",
                "expense_alert_dismissal", "expense_budget", "expense_entry", "core_category", "core_chat_message")) {
            jdbc.update("delete from " + table);
        }
        CLAUDE.reset();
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

    private static String quote(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    private String sent(String text) throws Exception {
        return send(UUID.randomUUID().toString(), text, null, null).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private String act(String message, String action) throws Exception {
        return mvc.perform(post(URL + "/" + JsonPath.read(message, "$.id") + "/" + action)
                        .header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static String state(String message) {
        return JsonPath.read(message, "$.status");
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private static Map<String, String> args(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }

    private String recordPho() throws Exception {
        CLAUDE.calls("add_entry", args("kind", "expense", "amount", "45000", "category", "Ăn uống", "note", "phở"));
        CLAUDE.says("Bạn xem rồi xác nhận.");
        String message = sent("ăn phở 45k");
        act(message, "confirm");
        CLAUDE.reset();
        return jdbc.queryForObject("select id::text from expense_entry", String.class);
    }

    @Test
    void aNewEntryWaitsForConfirmationAndIsWrittenOnce() throws Exception {
        CLAUDE.calls("add_entry", args("kind", "expense", "amount", "45000", "category", "Ăn uống", "note", "phở"));
        CLAUDE.says("Bạn xem rồi xác nhận.");
        String message = sent("ăn phở 45k");

        assertThat(state(message)).isEqualTo("pending");
        assertThat(message).contains("Ghi khoản mới", "45.000 ₫", "Ăn uống (mới)");
        assertThat(count("expense_entry")).isZero();
        assertThat(count("core_category")).isZero();
        assertThat(CLAUDE.sent.get(0)).contains("\"add_entry\"", "\"query_data\"", "ai.expense_entries",
                "\"effort\":\"low\"", "\"fallbacks\":\"default\"");
        assertThat(CLAUDE.betas.get(0)).contains("server-side-fallback-2026-07-01");
        assertThat(CLAUDE.sent.get(1)).contains("tool_result", "Dữ liệu chưa thay đổi");

        assertThat(state(act(message, "confirm"))).isEqualTo("done");
        assertThat(state(act(message, "confirm"))).isEqualTo("done");
        assertThat(state(act(message, "cancel"))).isEqualTo("done");
        assertThat(count("expense_entry")).isOne();
        assertThat(jdbc.queryForObject("select occurred_on::text from expense_entry", String.class)).isEqualTo(today);
    }

    @Test
    void movingMoneyToSavingsIsRecordedAsSavingNotSpending() throws Exception {
        CLAUDE.calls("add_entry", args("kind", "saving", "amount", "1000000", "category", "Tiết kiệm"));
        CLAUDE.says("Xác nhận nhé.");
        String message = sent("gửi tiết kiệm 1tr");
        assertThat(message).contains("Gửi tiết kiệm", "1.000.000 ₫");
        assertThat(state(act(message, "confirm"))).isEqualTo("done");
        assertThat(jdbc.queryForObject("select kind from expense_entry", String.class)).isEqualTo("saving");
    }

    @Test
    void aCancelledCardWritesNothingAndTheModelRemembersIt() throws Exception {
        CLAUDE.calls("add_entry", args("kind", "expense", "amount", "80000", "category", "Ăn uống"));
        CLAUDE.says("Xác nhận nhé.");
        String message = sent("đi ăn 80k");
        assertThat(state(act(message, "cancel"))).isEqualTo("cancelled");
        assertThat(state(act(message, "confirm"))).isEqualTo("cancelled");
        assertThat(count("expense_entry")).isZero();

        CLAUDE.reset();
        CLAUDE.says("Ừ.");
        sent("còn nhớ không");
        assertThat(CLAUDE.sent.get(0)).contains("đi ăn 80k", "Xác nhận nhé.", "đã bị hủy", "80.000");
    }

    @Test
    void severalChangesAreOneCardAllOrNothing() throws Exception {
        CLAUDE.calls("create_category", args("name", "Du lịch"));
        CLAUDE.calls("add_entry", args("kind", "expense", "amount", "500000", "category", "Du lịch"));
        CLAUDE.calls("set_budget", args("category", "Du lịch", "amount", "2000000"));
        CLAUDE.says("Ba thay đổi.");
        String message = sent("tạo danh mục du lịch, ghi 500k, ngân sách 2tr");
        assertThat(JsonPath.<List<?>>read(message, "$.changes")).hasSize(3);
        assertThat(count("core_category")).isZero();

        assertThat(state(act(message, "confirm"))).isEqualTo("done");
        assertThat(count("core_category")).isOne();
        assertThat(count("expense_entry")).isOne();
        assertThat(count("expense_budget")).isOne();

        CLAUDE.reset();
        CLAUDE.calls("create_category", args("name", "Sức khỏe"));
        CLAUDE.calls("create_category", args("name", "Quà"));
        CLAUDE.says("Hai danh mục.");
        String second = sent("thêm sức khỏe và quà");
        jdbc.update("insert into core_category (id, name) values (gen_random_uuid(), 'Quà')");
        String failed = act(second, "confirm");
        assertThat(state(failed)).isEqualTo("failed");
        assertThat(failed).contains("Chưa ghi gì");
        assertThat(count("core_category")).isEqualTo(2);
    }

    @Test
    void editingAndDeletingShowOldValuesAndRefuseIfTheEntryMoved() throws Exception {
        String entry = recordPho();
        CLAUDE.calls("search_entries", args("text", "phở"));
        CLAUDE.calls("update_entry", args("entry_id", entry, "amount", "50000"));
        CLAUDE.says("Sửa nhé.");
        String edit = sent("sửa phở thành 50k");
        assertThat(CLAUDE.sent.get(1)).contains(entry);
        assertThat(edit).contains("45.000 ₫", "50.000 ₫");
        act(edit, "confirm");
        assertThat(jdbc.queryForObject("select amount::int from expense_entry", Integer.class)).isEqualTo(50000);

        CLAUDE.reset();
        CLAUDE.calls("delete_entry", args("entry_id", entry));
        CLAUDE.says("Xóa nhé.");
        String removal = sent("xóa khoản phở");
        assertThat(count("expense_entry")).isOne();
        jdbc.update("update expense_entry set amount = 60000");
        String refused = act(removal, "confirm");
        assertThat(state(refused)).isEqualTo("failed");
        assertThat(refused).contains("Dữ liệu đã đổi");
        assertThat(count("expense_entry")).isOne();

        CLAUDE.reset();
        CLAUDE.calls("delete_entry", args("entry_id", entry));
        CLAUDE.says("Xóa nhé.");
        act(sent("xóa lại"), "confirm");
        assertThat(count("expense_entry")).isZero();
    }

    @Test
    void goalsAndDepositsGoThroughTheCardToo() throws Exception {
        CLAUDE.calls("create_goal", args("name", "Mua xe", "target", "10000000"));
        CLAUDE.says("Tạo nhé.");
        act(sent("mục tiêu mua xe 10tr"), "confirm");
        String goal = jdbc.queryForObject("select id::text from expense_goal", String.class);

        CLAUDE.reset();
        CLAUDE.calls("add_deposit", args("goal_id", goal, "amount", "100000"));
        CLAUDE.calls("add_deposit", args("goal_id", goal, "amount", "200000"));
        CLAUDE.says("Hai khoản.");
        assertThat(state(act(sent("dành 100k và 200k"), "confirm"))).isEqualTo("done");
        assertThat(count("expense_goal_deposit")).isEqualTo(2);

        CLAUDE.reset();
        CLAUDE.calls("set_income_target", args("amount", "20000000"));
        CLAUDE.calls("delete_goal", args("goal_id", goal));
        CLAUDE.says("Ok.");
        String message = sent("mục tiêu thu 20tr, bỏ mua xe");
        assertThat(message).contains("300.000 ₫", "20.000.000 ₫");
        act(message, "confirm");
        assertThat(count("expense_goal")).isZero();
        assertThat(count("expense_income_target")).isOne();
    }

    @Test
    void aBrokenRuleMakesNoCardAndTheModelIsTold() throws Exception {
        CLAUDE.calls("add_entry", args("kind", "expense", "amount", "45.000", "category", "Ăn uống"));
        CLAUDE.calls("set_budget", args("category", "Không có", "amount", "1000"));
        CLAUDE.calls("delete_entry", args("entry_id", UUID.randomUUID().toString()));
        CLAUDE.says("Mình chưa làm được.");
        String message = sent("x");
        assertThat(state(message)).isEqualTo("none");
        assertThat(CLAUDE.sent.get(3)).contains("is_error\":true", "không dấu phân cách", "Không có danh mục");
        assertThat(count("core_category")).isZero();
    }

    @Test
    void lookupsAnswerFromTheData() throws Exception {
        recordPho();
        CLAUDE.calls("month_overview", args());
        CLAUDE.calls("query_data", args("sql", "select category, sum(amount) as total from ai.expense_entries group by 1;"));
        CLAUDE.says("45 nghìn.");
        assertThat(state(sent("tháng này ăn uống hết bao nhiêu"))).isEqualTo("none");
        assertThat(CLAUDE.sent.get(1)).contains("totalExpense", "45000.00");
        assertThat(CLAUDE.sent.get(2)).contains("columns", "45000.00");
    }

    @Test
    void thePlanAndTheBalanceCanBeAskedAbout() throws Exception {
        jdbc.update("delete from expense_plan");
        CLAUDE.calls("plan_overview", args());
        CLAUDE.says("Chưa có kế hoạch.");
        sent("mỗi ngày nên tiêu bao nhiêu");
        assertThat(CLAUDE.sent.get(1)).contains("balance").doesNotContain("salary");

        StringBuilder plan = new StringBuilder("{\"notes\":null,\"excludedCategoryIds\":[],\"dues\":[]");
        args("salary", "20000000", "rent", "4000000", "savingPercent", "25", "dailySpend", "200000", "payday", "5",
                "balanceDate", "2026-01-01", "totalMoney", "30000000", "savingsBalance", "12000000",
                "emergencyRent", "4000000", "emergencyLiving", "4000000", "emergencyMonths", "3",
                "emergencyTight", "6000000", "emergencyBonus", "0", "emergencyTetSpend", "0",
                "forecastFrom", "2026-01-01", "tetDate", "2027-02-06", "tetBonus", "0", "tetBudget", "0")
                .forEach((name, value) -> plan.append(",").append(quote(name)).append(":").append(quote(value)));
        mvc.perform(put("/api/v1/expense/plan").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(plan.append("}").toString()))
                .andExpect(status().isOk());
        CLAUDE.reset();
        CLAUDE.calls("plan_overview", args());
        CLAUDE.says("200 nghìn.");
        sent("mỗi ngày nên tiêu bao nhiêu");
        assertThat(CLAUDE.sent.get(1)).contains("salary", "20000000", "perDay", "emergency", "30000000.00");
        jdbc.update("delete from expense_plan");
    }

    @Test
    void analysisQueriesCannotWriteOrReadOutsideTheViews() {
        jdbc.update("insert into core_category (id, name) values (gen_random_uuid(), 'A')");
        for (String sql : List.of("delete from core_category", "select 1; delete from core_category",
                "with d as (delete from core_category returning *) select * from d",
                "with d as (delete from ai.categories returning *) select * from d",
                "select * from core_user", "select * from public.expense_entry", "select * from core_chat_message",
                "select pg_sleep(8)", "select lo_create(0)", "select repeat('x', 5000000)")) {
            assertThatThrownBy(() -> query.query(sql)).as(sql).isInstanceOf(ToolError.class);
        }
        assertThat(count("core_category")).isOne();
        Map<String, Object> many = query.query("select * from generate_series(1, 500)");
        assertThat((List<?>) many.get("rows")).hasSize(QueryTool.MAX_ROWS);
        assertThat(many.get("truncated")).isEqualTo(true);
        assertThat(jdbc.queryForObject("select rolsuper or rolcreaterole or rolcreatedb from pg_roles where rolname = ?",
                Boolean.class, QueryTool.ROLE)).isFalse();
    }

    @Test
    void aCardGoesStaleWhenItsDestinationCategoryIsRenamed() throws Exception {
        String entry = recordPho();
        CLAUDE.calls("add_entry", args("kind", "expense", "amount", "1000", "category", "ăn uống"));
        CLAUDE.says("Ok.");
        String added = sent("thêm 1k");
        CLAUDE.calls("update_entry", args("entry_id", entry, "category", "Quà"));
        CLAUDE.says("Ok.");
        String moved = sent("chuyển sang quà");
        assertThat(moved).contains("Quà (mới)");
        jdbc.update("update core_category set name = 'Ăn ngoài'");
        assertThat(state(act(added, "confirm"))).isEqualTo("failed");
        jdbc.update("insert into core_category (id, name, created_at) values (gen_random_uuid(), 'Quà', now())");
        assertThat(state(act(moved, "confirm"))).isEqualTo("failed");
        assertThat(count("core_category")).isEqualTo(2);
        assertThat(count("expense_entry")).isOne();
    }

    @Test
    void anEndDateAloneReachesBackAndADeadlineCanBeRemoved() throws Exception {
        recordPho();
        jdbc.update("update expense_entry set occurred_on = '2020-01-15'");
        jdbc.update("insert into expense_goal (id, name, target, deadline, created_at) "
                + "values (gen_random_uuid(), 'Xe', 1000, '2030-01-01', now())");
        String goal = jdbc.queryForObject("select id::text from expense_goal", String.class);
        CLAUDE.calls("search_entries", args("to", "2020-12-31"));
        CLAUDE.calls("update_goal", args("goal_id", goal, "deadline", "none"));
        CLAUDE.says("Ok.");
        String message = sent("bỏ hạn");
        assertThat(CLAUDE.sent.get(1)).contains("count\\\":1");
        act(message, "confirm");
        assertThat(jdbc.queryForObject("select deadline from expense_goal", java.sql.Date.class)).isNull();
    }

    @Test
    void theReadOnlyLoginKeepsFailedStatementsOutOfTheLog() {
        assertThat(jdbc.queryForObject("select array_to_string(rolconfig, ',') from pg_roles where rolname = ?",
                String.class, QueryTool.ROLE)).contains("log_min_error_statement=panic");
    }

    @Test
    void aModelThatNeverFinishesOrFailsStoresNothing() throws Exception {
        for (int i = 0; i < ChatService.MAX_CALLS; i++) {
            CLAUDE.calls("list_categories", args());
        }
        send(UUID.randomUUID().toString(), "lặp", null, null).andExpect(status().isBadGateway());
        assertThat(CLAUDE.sent).hasSize(ChatService.MAX_CALLS);
        for (String reason : List.of("refusal", "max_tokens")) {
            CLAUDE.stops(reason);
            send(UUID.randomUUID().toString(), "x", null, null).andExpect(status().isBadGateway());
        }
        CLAUDE.fails(500);
        send(UUID.randomUUID().toString(), "x", null, null).andExpect(status().isBadGateway());
        assertThat(count("core_chat_message")).isZero();
    }

    @Test
    void picturesRepeatsHistoryAndAccess() throws Exception {
        CLAUDE.says("Thấy ảnh rồi.");
        String id = UUID.randomUUID().toString();
        send(id, null, "image/jpeg", JPEG).andExpect(status().isCreated());
        send(id, null, "image/jpeg", JPEG).andExpect(status().isCreated());
        assertThat(CLAUDE.sent).hasSize(1);
        assertThat(CLAUDE.sent.get(0)).contains("\"media_type\":\"image/jpeg\"", "/9j/AQID");
        mvc.perform(get(URL + "/" + id + "/image").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk()).andExpect(content().bytes(JPEG));
        send(UUID.randomUUID().toString(), null, "image/png", JPEG).andExpect(status().isBadRequest());
        send(UUID.randomUUID().toString(), " ", null, null).andExpect(status().isBadRequest());

        for (int i = 0; i < ChatService.PAGE; i++) {
            jdbc.update("insert into core_chat_message (id, text, reply, created_at) "
                    + "values (gen_random_uuid(), 'cũ', 'ok', now() - interval '1 day')");
        }
        String page = mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, bearer))
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<?>>read(page, "$.messages")).hasSize(ChatService.PAGE);
        assertThat(JsonPath.<Boolean>read(page, "$.hasMore")).isTrue();
        String older = mvc.perform(get(URL).param("before", JsonPath.<String>read(page, "$.messages[0].id"))
                .header(HttpHeaders.AUTHORIZATION, bearer)).andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<?>>read(older, "$.messages")).hasSize(1);

        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(post(URL + "/" + id + "/confirm")).andExpect(status().isUnauthorized());
    }
}
