package com.thanghub.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;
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
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Story 5.6: columns the owner adds, what tasks hold in them, and hiding columns. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class TaskColumnIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler loginHandler;
    @Autowired JdbcTemplate jdbc;

    String access;

    @BeforeEach
    void signIn() throws Exception {
        jdbc.update("delete from task_value_choice");
        jdbc.update("delete from task_item");
        jdbc.update("delete from task_creation");
        jdbc.update("delete from task_column");
        jdbc.update("delete from task_hidden_column");
        jdbc.update("delete from task_default_tag");
        jdbc.update("delete from core_refresh_token");
        jdbc.update("delete from core_user");
        var user = new DefaultOidcUser(List.of(new OidcUserAuthority(new OidcIdToken("t", Instant.now(),
                Instant.now().plusSeconds(60), Map.of("sub", "g-1", "email", "owner@example.com", "email_verified", true)))),
                new OidcIdToken("t", Instant.now(), Instant.now().plusSeconds(60),
                        Map.of("sub", "g-1", "email", "owner@example.com", "email_verified", true)));
        var response = new MockHttpServletResponse();
        loginHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response,
                new OAuth2AuthenticationToken(user, user.getAuthorities(), "google"));
        Cookie refresh = response.getCookie("refresh_token");
        var body = mvc.perform(post("/api/v1/auth/refresh").cookie(refresh)).andReturn().getResponse().getContentAsString();
        access = JsonPath.read(body, "$.accessToken");
    }

    ResultActions send(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
    }

    ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
        return send(request.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    static String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    String column(String name, String kind) throws Exception {
        return JsonPath.read(body(send(post("/api/v1/task/columns"), "{\"name\":\"%s\",\"kind\":\"%s\"}".formatted(name, kind))
                .andExpect(status().isCreated())), "$.id");
    }

    String task() throws Exception {
        return JsonPath.read(body(send(post("/api/v1/task/tasks")).andExpect(status().isCreated())), "$.id");
    }

    String option(String property, String name) throws Exception {
        return JsonPath.read(body(send(post("/api/v1/task/options"), "{\"property\":\"%s\",\"name\":\"%s\"}".formatted(property, name))
                .andExpect(status().isCreated())), "$.id");
    }

    ResultActions cell(String task, String column, String json) throws Exception {
        return send(patch("/api/v1/task/tasks/" + task), "{\"values\":{\"%s\":%s}}".formatted(column, json));
    }

    Object stored(String task, String column) throws Exception {
        List<Object> found = JsonPath.read(body(send(get("/api/v1/task/tasks"))), "$[?(@.id=='%s')].values['%s']".formatted(task, column));
        return found.isEmpty() ? null : found.getFirst();
    }

    long count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Long.class);
    }

    @Test
    void aNewColumnStandsLastAndEveryTaskHasItEmpty() throws Exception {
        String old = task();
        column("Người làm", "text");
        column("Điểm", "number");
        send(get("/api/v1/task/columns")).andExpect(jsonPath("$.columns[0].name").value("Người làm"))
                .andExpect(jsonPath("$.columns[1].kind").value("number")).andExpect(jsonPath("$.hidden").isEmpty());
        send(get("/api/v1/task/tasks")).andExpect(jsonPath("$[0].id").value(old)).andExpect(jsonPath("$[0].values").isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"''", "'   '", "status", "' task   NAME '", "'người  làm'",
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
    void refusesABadColumnName(String name) throws Exception {
        column("Người làm", "text");
        send(post("/api/v1/task/columns"), "{\"name\":\"%s\",\"kind\":\"text\"}".formatted(name))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("name"));
        String other = column("Khác", "text");
        send(patch("/api/v1/task/columns/" + other), "{\"name\":\"%s\"}".formatted(name))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("name"));
        assertThat(count("task_column")).isEqualTo(2);
    }

    @Test
    void refusesAnUnknownKindAndRenamesKeepingValues() throws Exception {
        send(post("/api/v1/task/columns"), "{\"name\":\"X\",\"kind\":\"money\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("kind"));
        String column = column("X", "text");
        String task = task();
        cell(task, column, "\"giữ\"").andExpect(status().isOk());
        send(patch("/api/v1/task/columns/" + column), "{\"name\":\"x\"}").andExpect(status().isOk()).andExpect(jsonPath("$.name").value("x"));
        assertThat(stored(task, column)).isEqualTo("giữ");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "text|\"  ghi chú  \"|ghi chú", "number|\"-12,50\"|-12.5", "number|\"3.25\"|3.25", "number|7|7",
            "link|\"https://example.com/a?b=1\"|https://example.com/a?b=1", "link|\"HTTP://example.com\"|HTTP://example.com",
            "checkbox|true|true"})
    void keepsAValueOfEachSimpleKind(String kind, String sent, String kept) throws Exception {
        String column = column("C", kind);
        String task = task();
        cell(task, column, sent).andExpect(status().isOk());
        assertThat(String.valueOf(stored(task, column))).isEqualTo(kept);
        cell(task, column, "null").andExpect(status().isOk());
        assertThat(stored(task, column)).isNull();
        assertThat(count("task_value")).isZero();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "number|\"abc\"", "number|\"1.2.3\"", "number|\"1234567890123456\"", "number|true",
            "link|\"javascript:alert(1)\"", "link|\"example.com\"", "link|\"http://\"", "link|\"https://a b\"", "link|\"http://@\"", "link|\"http://:80\"", "link|\"https://user@\"",
            "checkbox|\"yes\"", "date|{\"date\":\"2026-13-01\"}", "date|{\"time\":\"09:00\"}", "text|5",
            "select|\"abc\"", "multi|\"abc\""})
    void refusesABadValueNamingTheCellAndChangesNothing(String kind, String sent) throws Exception {
        String column = column("C", kind);
        String task = task();
        send(patch("/api/v1/task/tasks/" + task), "{\"title\":\"mới\",\"values\":{\"%s\":%s}}".formatted(column, sent))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("values." + column));
        send(get("/api/v1/task/tasks")).andExpect(jsonPath("$[0].title").value("")).andExpect(jsonPath("$[0].values").isEmpty());
    }

    @Test
    void limitsLongTextAndBlankEmptiesTheCell() throws Exception {
        String column = column("C", "text");
        String task = task();
        cell(task, column, "\"" + "a".repeat(5000) + "\"").andExpect(status().isOk());
        cell(task, column, "\"" + "a".repeat(5001) + "\"").andExpect(status().isBadRequest());
        cell(task, column, "\"   \"").andExpect(status().isOk());
        assertThat(stored(task, column)).isNull();
    }

    @Test
    void keepsADateInVietnamWithOrWithoutATime() throws Exception {
        String column = column("Ngày họp", "date");
        String task = task();
        cell(task, column, "{\"date\":\"2026-12-31\",\"time\":\"00:30\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.values['%s'].date".formatted(column)).value("2026-12-31"))
                .andExpect(jsonPath("$.values['%s'].time".formatted(column)).value("00:30"));
        assertThat(jdbc.queryForObject("select at_value at time zone 'UTC' from task_value", String.class)).startsWith("2026-12-30 17:30");
        cell(task, column, "{\"date\":\"2026-12-31\",\"time\":null}").andExpect(jsonPath("$.values['%s'].time".formatted(column)).doesNotExist());
    }

    @Test
    void choiceColumnsHaveTheirOwnValuesWorkingLikeTheBuiltInOnes() throws Exception {
        String one = column("Khu vực", "select");
        String many = column("Nhãn", "multi");
        String north = option(one, "Bắc");
        String south = option(one, "Nam");
        String a = option(many, "A");
        String b = option(many, "B");
        String task = task();
        cell(task, one, "\"%s\"".formatted(north)).andExpect(status().isOk());
        cell(task, many, "[\"%s\",\"%s\"]".formatted(b, a)).andExpect(jsonPath("$.values['%s'].length()".formatted(many)).value(2));
        cell(task, one, "\"%s\"".formatted(a)).andExpect(status().isBadRequest());
        send(patch("/api/v1/task/tasks/" + task), "{\"priority\":\"%s\"}".formatted(north)).andExpect(status().isBadRequest());

        send(patch("/api/v1/task/options/" + south), "{\"name\":\"Miền Nam\",\"color\":\"pink\",\"move\":\"up\"}").andExpect(status().isOk());
        send(patch("/api/v1/task/options/" + south), "{\"done\":true}").andExpect(status().isBadRequest());
        send(get("/api/v1/task/options/" + north + "/usage")).andExpect(jsonPath("$.tasks").value(1));
        send(delete("/api/v1/task/options/" + north)).andExpect(status().isConflict()).andExpect(jsonPath("$.field").value("replacement"));
        send(delete("/api/v1/task/options/" + north + "?replacement=" + south)).andExpect(status().isNoContent());
        assertThat(stored(task, one)).isEqualTo(south);
        send(delete("/api/v1/task/options/" + a + "?replacement=" + b)).andExpect(status().isNoContent());
        assertThat(String.valueOf(stored(task, many))).contains(b).doesNotContain(a);
        send(delete("/api/v1/task/options/" + south + "?replacement=none")).andExpect(status().isNoContent());
        assertThat(stored(task, one)).isNull();
        send(post("/api/v1/task/options"), "{\"property\":\"%s\",\"name\":\"x\"}".formatted(column("Chữ", "text")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("property"));
    }

    @Test
    void deletingAColumnTakesItsValuesAndNothingElse() throws Exception {
        String gone = column("Bỏ", "multi");
        String kept = column("Giữ", "select");
        String text = column("Chữ", "text");
        String x = option(gone, "x");
        String y = option(kept, "y");
        String tag = option("tags", "bền");
        String first = task();
        String second = task();
        task();
        cell(first, gone, "[\"%s\"]".formatted(x)).andExpect(status().isOk());
        cell(second, gone, "[\"%s\"]".formatted(x)).andExpect(status().isOk());
        send(patch("/api/v1/task/tasks/" + first),
                "{\"tags\":[\"%s\"],\"values\":{\"%s\":\"%s\",\"%s\":\"còn\"}}".formatted(tag, kept, y, text)).andExpect(status().isOk());
        send(put("/api/v1/task/hidden/" + gone), "{\"hidden\":true}").andExpect(status().isNoContent());
        long tasks = count("task_item");
        long options = count("task_option");
        long tags = count("task_item_tag");
        long values = count("task_value");

        send(get("/api/v1/task/columns/" + gone + "/usage")).andExpect(jsonPath("$.tasks").value(2));
        send(delete("/api/v1/task/columns/" + gone)).andExpect(status().isNoContent());

        assertThat(count("task_item")).isEqualTo(tasks);
        assertThat(count("task_option")).isEqualTo(options - 1);
        assertThat(count("task_item_tag")).isEqualTo(tags);
        assertThat(count("task_value")).isEqualTo(values);
        assertThat(count("task_value_choice")).isEqualTo(1);
        assertThat(count("task_hidden_column")).isZero();
        assertThat(stored(first, kept)).isEqualTo(y);
        assertThat(stored(first, text)).isEqualTo("còn");
        String again = column("Bỏ", "multi");
        assertThat(stored(first, again)).isNull();
        send(delete("/api/v1/task/columns/" + text)).andExpect(status().isNoContent());
        assertThat(count("task_value")).isZero();
    }

    @Test
    void aDeletionThatFailsPartWayChangesNothing() throws Exception {
        String column = column("Giữ", "select");
        String value = option(column, "v");
        String task = task();
        cell(task, column, "\"%s\"".formatted(value)).andExpect(status().isOk());
        send(put("/api/v1/task/hidden/" + column), "{\"hidden\":true}").andExpect(status().isNoContent());
        // The last of the three steps is made to fail.
        jdbc.execute("create function refuse() returns trigger language plpgsql as 'begin raise exception ''no''; end'");
        jdbc.execute("create trigger refuse before delete on task_column for each row execute function refuse()");
        try {
            org.assertj.core.api.Assertions.assertThatThrownBy(() -> send(delete("/api/v1/task/columns/" + column))
                    .andExpect(status().isNoContent())).isInstanceOf(Throwable.class);
        } finally {
            jdbc.execute("drop trigger refuse on task_column");
            jdbc.execute("drop function refuse");
        }
        assertThat(count("task_column")).isEqualTo(1);
        assertThat(count("task_value_choice")).isEqualTo(1);
        assertThat(count("task_hidden_column")).isEqualTo(1);
        assertThat(stored(task, column)).isEqualTo(value);
    }

    @Test
    void idsWrittenInAnotherCaseAreTheSameColumn() throws Exception {
        String column = column("C", "select");
        send(put("/api/v1/task/hidden/" + column.toUpperCase()), "{\"hidden\":true}").andExpect(status().isNoContent());
        send(get("/api/v1/task/columns")).andExpect(jsonPath("$.hidden[0]").value(column));
        send(post("/api/v1/task/options"), "{\"property\":\"%s\",\"name\":\"v\"}".formatted(column.toUpperCase()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.property").value(column));
    }

    @Test
    void aColumnDeletedElsewhereIsSaidSoAndLeavesNothingBehind() throws Exception {
        String column = column("Tạm", "select");
        String value = option(column, "v");
        String task = task();
        send(delete("/api/v1/task/columns/" + column)).andExpect(status().isNoContent());
        for (var result : List.of(
                cell(task, column, "\"x\""),
                send(patch("/api/v1/task/columns/" + column), "{\"name\":\"mới\"}"),
                send(get("/api/v1/task/columns/" + column + "/usage")),
                send(delete("/api/v1/task/columns/" + column)),
                send(put("/api/v1/task/hidden/" + column), "{\"hidden\":true}"),
                send(post("/api/v1/task/options"), "{\"property\":\"%s\",\"name\":\"y\"}".formatted(column)))) {
            result.andExpect(status().isConflict()).andExpect(jsonPath("$.field").value("column"));
        }
        send(patch("/api/v1/task/options/" + value), "{\"name\":\"z\"}").andExpect(status().isNotFound());
        assertThat(count("task_hidden_column")).isZero();
        assertThat(count("task_value")).isZero();
    }

    @Test
    void hidesAndShowsEveryColumnButTheTitle() throws Exception {
        String column = column("Riêng", "text");
        String task = task();
        cell(task, column, "\"còn\"").andExpect(status().isOk());
        for (String key : List.of("status", "status", "due", column)) {
            send(put("/api/v1/task/hidden/" + key), "{\"hidden\":true}").andExpect(status().isNoContent());
        }
        send(get("/api/v1/task/columns")).andExpect(jsonPath("$.hidden.length()").value(3));
        assertThat(stored(task, column)).isEqualTo("còn");
        send(post("/api/v1/task/tasks")).andExpect(status().isCreated()).andExpect(jsonPath("$.status").isNotEmpty());
        send(put("/api/v1/task/hidden/status"), "{\"hidden\":false}").andExpect(status().isNoContent());
        send(get("/api/v1/task/columns")).andExpect(jsonPath("$.hidden.length()").value(2));
        send(put("/api/v1/task/hidden/title"), "{\"hidden\":true}").andExpect(status().isBadRequest());
        send(put("/api/v1/task/hidden/nothing"), "{\"hidden\":true}").andExpect(status().isConflict());
        send(put("/api/v1/task/hidden/due"), "{}").andExpect(status().isBadRequest());
    }

    @Test
    void addingTheTablesLeavesWhatWasRecordedAsItWas() {
        jdbc.execute("create database upgrade");
        String url = POSTGRES.getJdbcUrl().replace("/" + POSTGRES.getDatabaseName(), "/upgrade");
        var data = new DriverManagerDataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword());
        Flyway.configure().dataSource(data).target("17").load().migrate();
        var old = new JdbcTemplate(data);
        old.update("insert into task_item (id, title, status_id, created_at) values (gen_random_uuid(), 'cũ',"
                + " '019b0000-0000-7000-8000-000000000003', now())");
        old.update("insert into task_item_tag (task_id, option_id) select id, '019b0000-0000-7000-8000-00000000000a' from task_item");
        // the columns the table had then; later migrations may add more
        var kept = "select id, title, description, status_id, priority_id, effort_id, type_id, start_at, start_has_time,"
                + " due_at, due_has_time, created_at from task_item";
        var before = old.queryForList(kept);
        var values = old.queryForList("select id, property, name, color, position, done from task_option order by id");

        Flyway.configure().dataSource(data).load().migrate();

        assertThat(old.queryForList(kept)).isEqualTo(before);
        assertThat(old.queryForList("select id, property, name, color, position, done from task_option order by id")).isEqualTo(values);
        assertThat(old.queryForObject("select count(*) from task_item_tag", Long.class)).isEqualTo(1);
    }

    @Test
    void needsSignIn() throws Exception {
        mvc.perform(get("/api/v1/task/columns")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/task/columns").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/task/hidden/due").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/task/columns/019b0000-0000-7000-8000-000000000001")).andExpect(status().isUnauthorized());
    }

    @Test
    void fiveHundredTasksWithTenColumnsStayQuick() throws Exception {
        String first = null;
        for (int i = 0; i < 10; i++) {
            String id = column("C" + i, "text");
            first = first == null ? id : first;
        }
        jdbc.update("insert into task_item (id, status_id, created_at)"
                + " select gen_random_uuid(), '019b0000-0000-7000-8000-000000000001', now() from generate_series(1, 500)");
        jdbc.update("insert into task_value (task_id, column_id, text_value) select t.id, c.id, 'x' from task_item t cross join task_column c");
        long began = System.nanoTime();
        send(get("/api/v1/task/tasks")).andExpect(jsonPath("$.length()").value(500));
        assertThat((System.nanoTime() - began) / 1_000_000).isLessThan(3000);
        began = System.nanoTime();
        send(delete("/api/v1/task/columns/" + first)).andExpect(status().isNoContent());
        assertThat((System.nanoTime() - began) / 1_000_000).isLessThan(3000);
        assertThat(count("task_value")).isEqualTo(4500);
    }

    @Test
    void theDefaultTagsAreKeptReplacedAndDroppedWithTheirTag() throws Exception {
        String work = option("tags", "work");
        String home = option("tags", "home");
        send(get("/api/v1/task/default-tags")).andExpect(jsonPath("$").isEmpty());

        send(put("/api/v1/task/default-tags"), "{\"tags\":[\"%s\",\"%s\",\"%s\"]}".formatted(work, home, work))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        send(put("/api/v1/task/default-tags"), "{\"tags\":[\"%s\"]}".formatted(home))
                .andExpect(jsonPath("$[0]").value(home));

        send(delete("/api/v1/task/options/" + home + "?replacement=none")).andExpect(status().isNoContent());
        send(get("/api/v1/task/default-tags")).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void aDefaultTagMustBeATagThatExists() throws Exception {
        String status = option("status", "Blocked");
        send(put("/api/v1/task/default-tags"), "{\"tags\":[\"%s\"]}".formatted(status)).andExpect(status().isBadRequest());
        send(put("/api/v1/task/default-tags"), "{\"tags\":[\"%s\"]}".formatted(java.util.UUID.randomUUID())).andExpect(status().isBadRequest());
        send(put("/api/v1/task/default-tags"), "{}").andExpect(status().isBadRequest());
        assertThat(count("task_default_tag")).isZero();
    }
}
