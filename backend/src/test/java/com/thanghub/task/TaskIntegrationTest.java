package com.thanghub.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Story 5.1: the task table. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class TaskIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;

    String bearer;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from task_item");
        jdbc.update("delete from task_creation");
        jdbc.update("delete from task_option where id::text not like '019b0000-%'");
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
    static final String DONE = "019b0000-0000-7000-8000-000000000003";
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

    private String newTask() throws Exception {
        return idOf(auth(post("/api/v1/task/tasks")).andExpect(status().isCreated()));
    }

    private ResultActions change(String id, String json) throws Exception {
        return send(patch("/api/v1/task/tasks/" + id), json);
    }

    private ResultActions list() throws Exception {
        return auth(get("/api/v1/task/tasks")).andExpect(status().isOk());
    }

    private ResultActions addOption(String property, String name) throws Exception {
        return send(post("/api/v1/task/options"), "{\"property\":\"" + property + "\",\"name\":\"" + name + "\"}");
    }

    @Test
    void seedsTheValuesOfThePicture() throws Exception {
        auth(get("/api/v1/task/options")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.property=='status')].name", contains("Not started", "In progress", "Done")))
                .andExpect(jsonPath("$[?(@.done==true)].name", contains("Done")))
                .andExpect(jsonPath("$[?(@.property=='priority')].name", contains("Low", "Medium", "High")))
                .andExpect(jsonPath("$[?(@.property=='effort')].name", contains("Small", "Medium", "Large")))
                .andExpect(jsonPath("$[?(@.property=='type')].name", contains("Feature request")));
    }

    @Test
    void createsAnEmptyNotStartedTaskAtTheEnd() throws Exception {
        String first = newTask();
        String second = newTask();
        list().andExpect(jsonPath("$[0].id").value(first)).andExpect(jsonPath("$[1].id").value(second))
                .andExpect(jsonPath("$[1].title").value("")).andExpect(jsonPath("$[1].status").value(NOT_STARTED))
                .andExpect(jsonPath("$[1].tags.length()").value(0)).andExpect(jsonPath("$[1].due").doesNotExist());
    }

    @Test
    void changesOnlyTheCellSent() throws Exception {
        String id = newTask();
        String tag = idOf(addOption("tags", "[BE]-[AUTH]").andExpect(status().isCreated()));
        change(id, "{\"title\":\"  Create Login \",\"description\":\"Spring Boot\",\"priority\":\"" + HIGH + "\",\"effort\":\""
                + SMALL + "\",\"type\":\"" + FEATURE + "\",\"tags\":[\"" + tag + "\"]}").andExpect(status().isOk());
        change(id, "{\"status\":\"" + DONE + "\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Create Login")).andExpect(jsonPath("$.tags[0]").value(tag));
        list().andExpect(jsonPath("$[0].status").value(DONE)).andExpect(jsonPath("$[0].description").value("Spring Boot"))
                .andExpect(jsonPath("$[0].priority").value(HIGH)).andExpect(jsonPath("$[0].effort").value(SMALL))
                .andExpect(jsonPath("$[0].type").value(FEATURE)).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void clearsCellsWithNullButNeverTheStatus() throws Exception {
        String id = newTask();
        String tag = idOf(addOption("tags", "x"));
        change(id, "{\"priority\":\"" + HIGH + "\",\"tags\":[\"" + tag + "\"],\"description\":\"d\",\"due\":{\"date\":\"2026-12-10\"}}")
                .andExpect(status().isOk());
        change(id, "{\"priority\":null,\"effort\":null,\"type\":null,\"tags\":null,\"description\":null,\"due\":null,\"title\":null}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.priority").doesNotExist())
                .andExpect(jsonPath("$.tags.length()").value(0)).andExpect(jsonPath("$.description").doesNotExist())
                .andExpect(jsonPath("$.due").doesNotExist()).andExpect(jsonPath("$.title").value(""));
        change(id, "{\"status\":null}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("status"));
        list().andExpect(jsonPath("$[0].status").value(NOT_STARTED));
    }

    @ParameterizedTest
    @CsvSource({"status", "priority", "effort", "type", "tags"})
    void refusesAValueOfAnotherColumnOrAnUnknownOne(String field) throws Exception {
        String id = newTask();
        String wrong = field.equals("priority") ? SMALL : HIGH;
        for (String value : List.of(wrong, java.util.UUID.randomUUID().toString(), "abc")) {
            String json = field.equals("tags") ? "[\"" + value + "\"]" : "\"" + value + "\"";
            change(id, "{\"title\":\"changed\",\"" + field + "\":" + json + "}")
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value(field));
        }
        list().andExpect(jsonPath("$[0].title").value(""));
    }

    @Test
    void createsAValueByNameAndReusesItWhateverTheCase() throws Exception {
        String id = idOf(addOption("tags", "  FE   User ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("FE User")).andExpect(jsonPath("$.color").value("purple")));
        addOption("tags", "fe user").andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        addOption("tags", "second").andExpect(status().isCreated()).andExpect(jsonPath("$.color").value("blue"));
        addOption("type", "Bug").andExpect(status().isCreated());
        addOption("type", "feature REQUEST").andExpect(status().isOk()).andExpect(jsonPath("$.id").value(FEATURE));
    }

    @Test
    void createsOneValueWhenTheSameNameArrivesAtOnce() throws Exception {
        var pool = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            var calls = java.util.stream.IntStream.range(0, 8)
                    .mapToObj(i -> (java.util.concurrent.Callable<String>) () -> idOf(addOption("tags", "same")))
                    .toList();
            var ids = new java.util.HashSet<String>();
            for (var future : pool.invokeAll(calls)) {
                ids.add(future.get());
            }
            assertThat(ids).hasSize(1);
        } finally {
            pool.shutdown();
        }
        assertThat(jdbc.queryForObject("select count(*) from task_option where name = 'same'", Integer.class)).isOne();
    }

    @Test
    void refusesABadNewValue() throws Exception {
        addOption("tags", "   ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("name"));
        addOption("tags", "a".repeat(51)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("name"));
        addOption("tags", "a".repeat(50)).andExpect(status().isCreated());
        addOption("nope", "x").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("property"));
    }

    @Test
    void readsDatesBackAsEnteredInVietnamTime() throws Exception {
        String id = newTask();
        change(id, "{\"start\":{\"date\":\"2025-04-25\",\"time\":\"09:00\"},\"due\":{\"date\":\"2026-05-10\",\"time\":null}}")
                .andExpect(status().isOk());
        list().andExpect(jsonPath("$[0].start.date").value("2025-04-25")).andExpect(jsonPath("$[0].start.time").value("09:00"))
                .andExpect(jsonPath("$[0].due.date").value("2026-05-10")).andExpect(jsonPath("$[0].due.time").doesNotExist());
        assertThat(jdbc.queryForObject("select to_char(start_at at time zone 'UTC', 'YYYY-MM-DD HH24:MI') from task_item", String.class))
                .isEqualTo("2025-04-25 02:00");
        assertThat(jdbc.queryForObject("select to_char(due_at at time zone 'UTC', 'YYYY-MM-DD HH24:MI') from task_item", String.class))
                .isEqualTo("2026-05-09 17:00");
        change(id, "{\"start\":{\"date\":\"2027-01-01\"}}").andExpect(status().isOk());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "start|{\"time\":\"09:00\"}", "due|{\"date\":\"2026-02-30\"}", "due|{\"date\":\"2026-02-01\",\"time\":\"25:00\"}",
        "start|{\"date\":\"1800-01-01\"}", "due|{\"date\":\"2026-02-01\",\"time\":\"24:00\"}", "due|\"tomorrow\""
    })
    void refusesABadDate(String field, String json) throws Exception {
        String id = newTask();
        change(id, "{\"" + field + "\":" + json + "}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value(field));
    }

    @Test
    void refusesTextThatIsTooLong() throws Exception {
        String id = newTask();
        change(id, "{\"title\":\"" + "a".repeat(300) + "\",\"description\":\"" + "b".repeat(5000) + "\"}").andExpect(status().isOk());
        change(id, "{\"title\":\"" + "a".repeat(301) + "\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("title"));
        change(id, "{\"description\":\"" + "b".repeat(5001) + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("description"));
        change(id, "{\"title\":5}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("title"));
    }

    @Test
    void keepsBothCellsWhenTwoEditsArriveAtOnce() throws Exception {
        String id = newTask();
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 10; round++) {
                String title = "t" + round;
                String description = "d" + round;
                var calls = List.<java.util.concurrent.Callable<ResultActions>>of(
                        () -> change(id, "{\"title\":\"" + title + "\"}"),
                        () -> change(id, "{\"description\":\"" + description + "\"}"));
                for (var future : pool.invokeAll(calls)) {
                    future.get().andExpect(status().isOk());
                }
                list().andExpect(jsonPath("$[0].title").value(title)).andExpect(jsonPath("$[0].description").value(description));
            }
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void deletesForGoodAndThenReportsItGone() throws Exception {
        String id = newTask();
        change(id, "{\"tags\":[\"" + idOf(addOption("tags", "x")) + "\"]}").andExpect(status().isOk());
        auth(delete("/api/v1/task/tasks/" + id)).andExpect(status().isNoContent());
        list().andExpect(jsonPath("$.length()").value(0));
        assertThat(jdbc.queryForObject("select count(*) from task_item", Integer.class)).isZero();
        auth(delete("/api/v1/task/tasks/" + id)).andExpect(status().isNotFound());
        change(id, "{\"title\":\"x\"}").andExpect(status().isNotFound());
    }

    @Test
    void countsTheDaysWithNewTasksEvenAfterADelete() throws Exception {
        String a = newTask();
        newTask();
        newTask();
        jdbc.update("update task_creation set created_at = now() - interval '2 days' where task_id = ?::uuid", a);
        jdbc.update("update task_creation set created_at = now() - interval '1 day' where task_id <> ?::uuid"
                + " and task_id = (select task_id from task_creation where task_id <> ?::uuid limit 1)", a, a);
        auth(delete("/api/v1/task/tasks/" + a)).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(distinct (created_at at time zone 'Asia/Ho_Chi_Minh')::date) from task_creation",
                Integer.class)).isEqualTo(3);
    }

    @Test
    void listsFiveHundredTasksQuickly() throws Exception {
        String tag = idOf(addOption("tags", "bulk"));
        jdbc.batchUpdate("insert into task_item (id, title, status_id, created_at) values (?, ?, ?::uuid, now())",
                java.util.stream.IntStream.range(0, 500)
                        .mapToObj(i -> new Object[] {com.thanghub.core.common.UuidV7.next(), "Task " + i, NOT_STARTED}).toList());
        jdbc.update("insert into task_item_tag select id, ?::uuid from task_item", tag);
        long start = System.nanoTime();
        list().andExpect(jsonPath("$.length()").value(500)).andExpect(jsonPath("$[499].tags[0]").value(tag));
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(3000);
    }

    @Test
    void rejectsRequestsWithoutAToken() throws Exception {
        String id = java.util.UUID.randomUUID().toString();
        for (var req : List.of(get("/api/v1/task/tasks"), post("/api/v1/task/tasks"), patch("/api/v1/task/tasks/" + id),
                delete("/api/v1/task/tasks/" + id), get("/api/v1/task/options"), post("/api/v1/task/options"))) {
            mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void createsATaskThatAlreadyCarriesItsNameAndDue() throws Exception {
        String id = idOf(send(post("/api/v1/task/tasks"), "{\"title\":\"  Đặt vé \",\"due\":{\"date\":\"2026-12-24\",\"time\":null}}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Đặt vé"))
                .andExpect(jsonPath("$.status").value(NOT_STARTED))
                .andExpect(jsonPath("$.due.date").value("2026-12-24"))
                .andExpect(jsonPath("$.due.time").doesNotExist()));
        auth(get("/api/v1/task/tasks")).andExpect(jsonPath("$[0].id").value(id)).andExpect(jsonPath("$[0].due.date").value("2026-12-24"));
        send(post("/api/v1/task/tasks"), "{\"title\":\"\",\"due\":{\"date\":\"2026-12-25\"}}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.title").value(""));
        assertThat(jdbc.queryForObject("select count(*) from task_creation", Integer.class)).isEqualTo(2);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "{\"due\":{\"date\":\"2026-13-01\"}}|due",
        "{\"title\":5}|title",
        "[1]|body"
    })
    void createsNothingFromABadBody(String body, String field) throws Exception {
        send(post("/api/v1/task/tasks"), body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value(field));
        auth(get("/api/v1/task/tasks")).andExpect(jsonPath("$.length()").value(0));
        assertThat(jdbc.queryForObject("select count(*) from task_creation", Integer.class)).isZero();
    }
}
