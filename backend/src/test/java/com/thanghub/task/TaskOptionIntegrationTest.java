package com.thanghub.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ClassPathResource;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Story 5.2: editing the values of the choice columns. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class TaskOptionIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;
    @Autowired Flyway flyway;

    String bearer;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from task_item");
        jdbc.update("delete from task_creation");
        // Every test starts from the values the migration seeds.
        jdbc.update("delete from task_option");
        String sql = new ClassPathResource("db/migration/V13__task.sql").getContentAsString(StandardCharsets.UTF_8);
        jdbc.execute(sql.substring(sql.indexOf("insert into task_option")));
        bearer = "Bearer " + accessToken();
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

    static final String NOT_STARTED = "019b0000-0000-7000-8000-000000000001";
    static final String IN_PROGRESS = "019b0000-0000-7000-8000-000000000002";
    static final String DONE = "019b0000-0000-7000-8000-000000000003";
    static final String LOW = "019b0000-0000-7000-8000-000000000004";
    static final String HIGH = "019b0000-0000-7000-8000-000000000006";
    static final String SMALL = "019b0000-0000-7000-8000-000000000007";
    static final String FEATURE = "019b0000-0000-7000-8000-00000000000a";

    private ResultActions auth(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private ResultActions send(MockHttpServletRequestBuilder req, String json) throws Exception {
        return auth(req.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String idOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private String value(String property, String name) throws Exception {
        return idOf(send(post("/api/v1/task/options"), "{\"property\":\"" + property + "\",\"name\":\"" + name + "\"}")
                .andExpect(status().isCreated()));
    }

    private String task(String json) throws Exception {
        String id = idOf(auth(post("/api/v1/task/tasks")).andExpect(status().isCreated()));
        send(patch("/api/v1/task/tasks/" + id), json).andExpect(status().isOk());
        return id;
    }

    private ResultActions change(String option, String json) throws Exception {
        return send(patch("/api/v1/task/options/" + option), json);
    }

    private ResultActions remove(String option, String replacement) throws Exception {
        var req = delete("/api/v1/task/options/" + option);
        return auth(replacement == null ? req : req.param("replacement", replacement));
    }

    private ResultActions values() throws Exception {
        return auth(get("/api/v1/task/options")).andExpect(status().isOk());
    }

    private ResultActions tasks() throws Exception {
        return auth(get("/api/v1/task/tasks")).andExpect(status().isOk());
    }

    private ResultActions usage(String option) throws Exception {
        return auth(get("/api/v1/task/options/" + option + "/usage"));
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    @ParameterizedTest
    @CsvSource({"status", "tags", "priority", "type", "effort"})
    void addsAValueAtTheEndOfAnyChoiceColumn(String property) throws Exception {
        String id = value(property, "  Mới   toanh ");
        values().andExpect(jsonPath("$[?(@.property=='" + property + "')].id", hasItem(id)));
        assertThat(jdbc.queryForObject("select id::text from task_option where property = ? order by position desc, id desc limit 1",
                String.class, property)).isEqualTo(id);
        send(post("/api/v1/task/options"), "{\"property\":\"" + property + "\",\"name\":\"mới TOANH\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id)).andExpect(jsonPath("$.name").value("Mới toanh"));
        send(post("/api/v1/task/options"), "{\"property\":\"" + property + "\",\"name\":\" \"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("name"));
        send(post("/api/v1/task/options"), "{\"property\":\"" + property + "\",\"name\":\"" + "a".repeat(51) + "\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("name"));
    }

    @Test
    void renamesAndRecoloursForEveryTaskThatUsesIt() throws Exception {
        task("{\"priority\":\"" + HIGH + "\"}");
        change(HIGH, "{\"name\":\"  Gấp \",\"color\":\"purple\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Gấp")).andExpect(jsonPath("$.color").value("purple"));
        tasks().andExpect(jsonPath("$[0].priority").value(HIGH));
        change(HIGH, "{\"name\":\"GẤP\"}").andExpect(status().isOk()).andExpect(jsonPath("$.name").value("GẤP"));
        change(HIGH, "{\"name\":\" low \"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("name"));
        change(HIGH, "{\"name\":\"\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("name"));
        change(HIGH, "{\"name\":\"" + "a".repeat(51) + "\"}").andExpect(status().isBadRequest());
        change(HIGH, "{\"name\":\"x\",\"color\":\"red\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("color"));
        values().andExpect(jsonPath("$[?(@.id=='" + HIGH + "')].name", contains("GẤP")));
        // The same name in another column is no clash.
        change(SMALL, "{\"name\":\"Low\"}").andExpect(status().isOk());
    }

    @Test
    void givesOneNameToOnlyOneOfTwoRenamesAtOnce() throws Exception {
        for (int round = 0; round < 5; round++) {
            String name = "same" + round;
            var statuses = atOnce(() -> change(HIGH, "{\"name\":\"" + name + "\"}"), () -> change(LOW, "{\"name\":\"" + name + "\"}"));
            assertThat(statuses).containsExactlyInAnyOrder(200, 400);
        }
    }

    @SafeVarargs
    private static List<Integer> atOnce(java.util.concurrent.Callable<ResultActions>... calls) throws Exception {
        var pool = java.util.concurrent.Executors.newFixedThreadPool(calls.length);
        try {
            var statuses = new java.util.ArrayList<Integer>();
            for (var future : pool.invokeAll(List.of(calls))) {
                statuses.add(future.get().andReturn().getResponse().getStatus());
            }
            return statuses;
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void movesValuesAndGivesNewTasksTheFirstStatus() throws Exception {
        String old = task("{\"title\":\"old\"}");
        String review = value("status", "Review");
        change(review, "{\"move\":\"up\"}").andExpect(status().isOk());
        values().andExpect(jsonPath("$[?(@.property=='status')].name", contains("Not started", "In progress", "Review", "Done")));
        change(review, "{\"move\":\"up\"}");
        change(review, "{\"move\":\"up\"}");
        change(review, "{\"move\":\"up\"}").andExpect(status().isOk());
        values().andExpect(jsonPath("$[?(@.property=='status')].name", contains("Review", "Not started", "In progress", "Done")));
        change(DONE, "{\"move\":\"down\"}").andExpect(status().isOk());
        change(review, "{\"move\":\"left\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("move"));
        auth(post("/api/v1/task/tasks")).andExpect(jsonPath("$.status").value(review));
        tasks().andExpect(jsonPath("$[?(@.id=='" + old + "')].status", contains(NOT_STARTED)));
    }

    @Test
    void marksAnyNumberOfStatusesAsDone() throws Exception {
        change(IN_PROGRESS, "{\"done\":true}").andExpect(status().isOk());
        values().andExpect(jsonPath("$[?(@.done==true)].id", contains(IN_PROGRESS, DONE)));
        change(IN_PROGRESS, "{\"done\":false}");
        change(DONE, "{\"done\":false}").andExpect(status().isOk());
        values().andExpect(jsonPath("$[?(@.done==true)]").isEmpty());
        change(HIGH, "{\"done\":true}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("done"));
        change(DONE, "{\"done\":\"yes\"}").andExpect(status().isBadRequest());
    }

    @Test
    void deletesAnUnusedValueWithoutAReplacement() throws Exception {
        usage(HIGH).andExpect(status().isOk()).andExpect(jsonPath("$.tasks").value(0));
        remove(HIGH, null).andExpect(status().isNoContent());
        values().andExpect(jsonPath("$[?(@.id=='" + HIGH + "')]").isEmpty());
    }

    @Test
    void movesTasksToTheReplacementAndTouchesNothingElse() throws Exception {
        for (int i = 0; i < 3; i++) {
            task("{\"status\":\"" + IN_PROGRESS + "\",\"priority\":\"" + HIGH + "\"}");
        }
        task("{\"status\":\"" + DONE + "\",\"priority\":\"" + LOW + "\",\"effort\":\"" + SMALL + "\"}");
        usage(IN_PROGRESS).andExpect(jsonPath("$.tasks").value(3));
        remove(IN_PROGRESS, null).andExpect(status().isConflict()).andExpect(jsonPath("$.field").value("replacement"))
                .andExpect(jsonPath("$.detail").value(containsString("Có 3 task")));
        assertThat(count("select count(*) from task_item where status_id = ?::uuid", IN_PROGRESS)).isEqualTo(3);
        remove(IN_PROGRESS, NOT_STARTED).andExpect(status().isNoContent());
        assertThat(count("select count(*) from task_item")).isEqualTo(4);
        assertThat(count("select count(*) from task_item where status_id = ?::uuid", NOT_STARTED)).isEqualTo(3);
        assertThat(count("select count(*) from task_item where status_id = ?::uuid", DONE)).isOne();
        assertThat(count("select count(*) from task_item where priority_id = ?::uuid", HIGH)).isEqualTo(3);
        assertThat(count("select count(*) from task_item where priority_id = ?::uuid", LOW)).isOne();
        assertThat(count("select count(*) from task_item where effort_id = ?::uuid", SMALL)).isOne();
    }

    @ParameterizedTest
    @CsvSource({"priority", "effort", "type"})
    void replacesOrEmptiesACellThatMayBeEmpty(String property) throws Exception {
        String a = value(property, "a");
        String b = value(property, "b");
        task("{\"" + property + "\":\"" + a + "\"}");
        remove(a, b).andExpect(status().isNoContent());
        tasks().andExpect(jsonPath("$[0]." + property).value(b));
        remove(b, "none").andExpect(status().isNoContent());
        tasks().andExpect(jsonPath("$[0]." + property).doesNotExist());
    }

    @Test
    void replacesATagWithoutDoublingItAndCanJustTakeItOff() throws Exception {
        String a = value("tags", "a");
        String b = value("tags", "b");
        String c = value("tags", "c");
        String both = task("{\"tags\":[\"" + a + "\",\"" + b + "\",\"" + c + "\"]}");
        String one = task("{\"tags\":[\"" + a + "\"]}");
        usage(a).andExpect(jsonPath("$.tasks").value(2));
        remove(a, b).andExpect(status().isNoContent());
        assertThat(count("select count(*) from task_item_tag where task_id = ?::uuid", both)).isEqualTo(2);
        tasks().andExpect(jsonPath("$[?(@.id=='" + one + "')].tags[0]", contains(b)));
        remove(b, "none").andExpect(status().isNoContent());
        assertThat(count("select count(*) from task_item_tag where task_id = ?::uuid", one)).isZero();
        assertThat(jdbc.queryForObject("select option_id::text from task_item_tag where task_id = ?::uuid", String.class, both)).isEqualTo(c);
    }

    @Test
    void refusesAWrongReplacementAndChangesNothing() throws Exception {
        task("{\"priority\":\"" + HIGH + "\"}");
        for (String bad : List.of(HIGH, SMALL, java.util.UUID.randomUUID().toString(), "abc")) {
            remove(HIGH, bad).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("replacement"));
        }
        remove(NOT_STARTED, "none").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("replacement"));
        tasks().andExpect(jsonPath("$[0].priority").value(HIGH)).andExpect(jsonPath("$[0].status").value(NOT_STARTED));
        values().andExpect(jsonPath("$.length()").value(10));
    }

    @Test
    void keepsAtLeastOneStatusButLetsOtherColumnsEmpty() throws Exception {
        remove(NOT_STARTED, null).andExpect(status().isNoContent());
        remove(IN_PROGRESS, null).andExpect(status().isNoContent());
        remove(DONE, null).andExpect(status().isConflict());
        remove(FEATURE, null).andExpect(status().isNoContent());
        value("type", "Bug");
        auth(post("/api/v1/task/tasks")).andExpect(jsonPath("$.status").value(DONE));
    }

    @Test
    void keepsOneStatusWhenTheLastTwoAreDeletedAtOnce() throws Exception {
        remove(NOT_STARTED, null).andExpect(status().isNoContent());
        var statuses = atOnce(() -> remove(IN_PROGRESS, null), () -> remove(DONE, null));
        assertThat(statuses).containsExactlyInAnyOrder(204, 409);
        assertThat(count("select count(*) from task_option where property = 'status'")).isOne();
    }

    @Test
    void doesNotBringStartingValuesBackWhenTheSchemaIsMigratedAgain() throws Exception {
        change(HIGH, "{\"name\":\"Gấp\"}").andExpect(status().isOk());
        remove(FEATURE, null).andExpect(status().isNoContent());
        flyway.migrate();
        values().andExpect(jsonPath("$.length()").value(9)).andExpect(jsonPath("$[?(@.id=='" + HIGH + "')].name", contains("Gấp")));
    }

    @Test
    void reportsAValueThatIsGone() throws Exception {
        String id = java.util.UUID.randomUUID().toString();
        change(id, "{\"name\":\"x\"}").andExpect(status().isNotFound());
        remove(id, null).andExpect(status().isNotFound());
        usage(id).andExpect(status().isNotFound());
    }

    @Test
    void neverFailsATaskWriteThatMeetsTheDeletionOfItsValue() throws Exception {
        for (int round = 0; round < 20; round++) {
            String doomed = value("priority", "doomed" + round);
            String id = idOf(auth(post("/api/v1/task/tasks")));
            var statuses = atOnce(
                    () -> send(patch("/api/v1/task/tasks/" + id), "{\"priority\":\"" + doomed + "\"}"),
                    () -> remove(doomed, "none"));
            assertThat(statuses.get(0)).isIn(200, 400);
            assertThat(statuses.get(1)).isEqualTo(204);
        }
        assertThat(count("select count(*) from task_item t left join task_option o on o.id = t.priority_id"
                + " where t.priority_id is not null and o.id is null")).isZero();
    }

    @Test
    void replacesAValueOnFiveHundredTasksQuickly() throws Exception {
        String a = value("tags", "a");
        String b = value("tags", "b");
        jdbc.batchUpdate("insert into task_item (id, title, status_id, created_at) values (?, ?, ?::uuid, now())",
                java.util.stream.IntStream.range(0, 500)
                        .mapToObj(i -> new Object[] {com.thanghub.core.common.UuidV7.next(), "Task " + i, IN_PROGRESS}).toList());
        jdbc.update("insert into task_item_tag select id, ?::uuid from task_item", a);
        long start = System.nanoTime();
        remove(IN_PROGRESS, DONE).andExpect(status().isNoContent());
        remove(a, b).andExpect(status().isNoContent());
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(3000);
        assertThat(count("select count(*) from task_item where status_id = ?::uuid", DONE)).isEqualTo(500);
        assertThat(count("select count(*) from task_item_tag where option_id = ?::uuid", b)).isEqualTo(500);
    }

    @Test
    void rejectsRequestsWithoutAToken() throws Exception {
        for (var req : List.of(patch("/api/v1/task/options/" + HIGH), get("/api/v1/task/options/" + HIGH + "/usage"),
                delete("/api/v1/task/options/" + HIGH))) {
            mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        }
    }
}
