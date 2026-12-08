package com.thanghub.calendar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Events go one way to Google Calendar, against a stand-in that remembers what it was asked. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    "app.google-calendar.scan-ms=3600000",
    "spring.security.oauth2.client.registration.google.client-id=test-client",
    "spring.security.oauth2.client.registration.google.client-secret=test-client-secret"
})
class GoogleSyncIntegrationTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    record Call(String method, String path, String body, String auth) {}

    static final List<Call> CALLS = new ArrayList<>();
    static final List<String> HELD = new ArrayList<>();
    static volatile boolean revoked;
    static volatile boolean down;
    static final HttpServer GOOGLE = start();

    static HttpServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                String path = exchange.getRequestURI().getPath();
                String method = exchange.getRequestMethod();
                int status = 200;
                String answer = "{}";
                if (path.equals("/token")) {
                    if (revoked) {
                        status = 400;
                        answer = "{\"error\":\"invalid_grant\"}";
                    } else {
                        answer = "{\"access_token\":\"access-1\",\"refresh_token\":\"refresh-secret\",\"scope\":\""
                                + GoogleClient.SCOPE + "\"}";
                    }
                } else {
                    CALLS.add(new Call(method, path, body, exchange.getRequestHeaders().getFirst("Authorization")));
                    String id = path.substring(path.lastIndexOf('/') + 1);
                    if (down) {
                        status = 500;
                    } else if (method.equals("POST")) {
                        String posted = JSON.readTree(body).get("id").asText();
                        if (HELD.contains(posted)) {
                            status = 409;
                        } else {
                            HELD.add(posted);
                        }
                    } else if (method.equals("DELETE")) {
                        status = HELD.remove(id) ? 204 : 410;
                    }
                }
                byte[] out = answer.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, status == 204 ? -1 : out.length);
                if (status != 204) {
                    exchange.getResponseBody().write(out);
                }
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void google(DynamicPropertyRegistry registry) {
        String url = "http://127.0.0.1:" + GOOGLE.getAddress().getPort();
        registry.add("app.google-calendar.token-url", () -> url + "/token");
        registry.add("app.google-calendar.api-url", () -> url);
    }

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;
    @Autowired GoogleSync sync;

    String bearer;

    @BeforeEach
    void setUp() throws Exception {
        for (String table : List.of("task_item", "cal_event", "cal_google_link", "cal_google_account", "cal_google_state", "core_reminder")) {
            jdbc.update("delete from " + table);
        }
        CALLS.clear();
        HELD.clear();
        revoked = false;
        down = false;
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

    private String beginState() throws Exception {
        String body = mvc.perform(post("/api/v1/calendar/google/connect").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String url = JsonPath.read(body, "$.url");
        assertThat(url).contains("access_type=offline", "client_id=test-client", "calendar.events",
                "redirect_uri=http%3A%2F%2Flocalhost%3A5173%2Fapi%2Fv1%2Fcalendar%2Fgoogle%2Fcallback");
        return url.substring(url.indexOf("state=") + 6);
    }

    private void connect() throws Exception {
        mvc.perform(get("/api/v1/calendar/google/callback").param("code", "c").param("state", beginState()))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://localhost:5173/calendar?google=connected"));
    }

    private static String draft(String title, String date, String repeat) {
        return "{\"title\":\"" + title + "\",\"date\":\"" + date + "\",\"time\":\"22:00\",\"note\":\"n\","
                + "\"lead\":\"10\",\"repeat\":\"" + repeat + "\"}";
    }

    private String create(String title, String date, String repeat) throws Exception {
        String body = mvc.perform(post("/api/v1/calendar/events").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(draft(title, date, repeat)))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    @Test
    void anAddedEventIsSentOnceThenChangesAndDeletionFollow() throws Exception {
        connect();
        String id = create("Họp", "2099-01-05", "none");
        String googleId = id.replace("-", "");

        sync.sync();
        sync.sync();

        assertThat(CALLS).hasSize(1);
        JsonNode sent = JSON.readTree(CALLS.get(0).body());
        assertThat(CALLS.get(0).auth()).isEqualTo("Bearer access-1");
        assertThat(sent.get("id").asText()).isEqualTo(googleId);
        assertThat(sent.get("summary").asText()).isEqualTo("Họp");
        assertThat(sent.at("/start/dateTime").asText()).isEqualTo("2099-01-05T22:00:00+07:00");
        assertThat(sent.at("/end/dateTime").asText()).isEqualTo("2099-01-05T23:00:00+07:00");
        assertThat(sent.at("/reminders/overrides/0/minutes").asInt()).isEqualTo(10);
        assertThat(sent.has("recurrence")).isFalse();

        CALLS.clear();
        mvc.perform(put("/api/v1/calendar/events/" + id).header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(draft("Họp dời", "2099-01-06", "none")))
                .andExpect(status().isOk());
        sync.sync();
        assertThat(CALLS).extracting(Call::method).containsExactly("POST", "PUT");
        assertThat(CALLS.get(1).path()).endsWith("/events/" + googleId);
        assertThat(CALLS.get(1).body()).contains("Họp dời");

        CALLS.clear();
        mvc.perform(delete("/api/v1/calendar/events/" + id).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        sync.sync();
        sync.sync();
        assertThat(CALLS).extracting(Call::method).containsExactly("DELETE");
        assertThat(HELD).isEmpty();
    }

    private UUID task(String title, String date, String time, boolean done) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into task_item (id, title, status_id, due_at, due_has_time, created_at)"
                + " values (?, ?, ?::uuid, (?::timestamp at time zone 'Asia/Ho_Chi_Minh'), ?, now())", id, title,
                done ? "019b0000-0000-7000-8000-000000000003" : "019b0000-0000-7000-8000-000000000001",
                date + " " + (time == null ? "00:00" : time), time != null);
        return id;
    }

    @Test
    void aTaskWithADateIsSentAllDayOrAtItsHourThenTickedAndRemoved() throws Exception {
        connect();
        UUID day = task("Nộp báo cáo", "2099-01-05", null, false);
        task("Gọi điện", "2099-01-05", "14:30", false);
        task("Xong từ trước", "2099-01-05", null, true);
        task("Quá hạn", "2020-01-05", null, false);

        sync.sync();
        sync.sync();

        assertThat(CALLS).hasSize(2);
        JsonNode allDay = sent("Task: Nộp báo cáo");
        assertThat(allDay.at("/start/date").asText()).isEqualTo("2099-01-05");
        assertThat(allDay.at("/end/date").asText()).isEqualTo("2099-01-06");
        assertThat(sent("Task: Gọi điện").at("/start/dateTime").asText()).isEqualTo("2099-01-05T14:30:00+07:00");

        CALLS.clear();
        jdbc.update("update task_item set status_id = '019b0000-0000-7000-8000-000000000003' where id = ?", day);
        sync.sync();
        assertThat(CALLS.get(CALLS.size() - 1).body()).contains("✓ Task: Nộp báo cáo");

        CALLS.clear();
        jdbc.update("update task_item set due_at = null where id = ?", day);
        sync.sync();
        assertThat(CALLS).extracting(Call::method).containsExactly("DELETE");
    }

    private static JsonNode sent(String summary) throws Exception {
        for (Call call : CALLS) {
            JsonNode body = JSON.readTree(call.body());
            if (summary.equals(body.path("summary").asText())) {
                return body;
            }
        }
        throw new AssertionError("not sent: " + summary);
    }

    @Test
    void aFailedSendWaitsAndIsTriedAgain() throws Exception {
        connect();
        create("Họp", "2099-01-05", "weekly");
        down = true;
        sync.sync();
        mvc.perform(get("/api/v1/calendar/google").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$.connected").value(true)).andExpect(jsonPath("$.waiting").value(1));

        down = false;
        sync.sync();

        mvc.perform(get("/api/v1/calendar/google").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$.waiting").value(0));
        assertThat(CALLS.get(CALLS.size() - 1).body()).contains("RRULE:FREQ=WEEKLY");
    }

    @Test
    void nothingIsSentBeforeConnectingAndAPastOneOffNeverIs() throws Exception {
        create("Cũ", "2020-01-05", "none");
        create("Sắp tới", "2099-01-05", "none");
        sync.sync();
        assertThat(CALLS).isEmpty();

        connect();
        sync.sync();

        assertThat(CALLS).hasSize(1);
        assertThat(CALLS.get(0).body()).contains("Sắp tới");
    }

    @Test
    void aRevokedGrantAsksToConnectAgainAndConnectingSendsEverything() throws Exception {
        connect();
        create("Họp", "2099-01-05", "none");
        sync.sync();
        create("Khác", "2099-01-07", "none");
        revoked = true;
        sync.sync();
        mvc.perform(get("/api/v1/calendar/google").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$.broken").value(true));

        revoked = false;
        CALLS.clear();
        connect();
        sync.sync();

        assertThat(CALLS.stream().filter(c -> c.method().equals("POST"))).hasSize(2);
    }

    @Test
    void theTokenIsStoredEncryptedAndDisconnectStopsSending() throws Exception {
        connect();
        assertThat(jdbc.queryForObject("select refresh_token from cal_google_account", String.class))
                .doesNotContain("refresh-secret");

        mvc.perform(delete("/api/v1/calendar/google").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        create("Họp", "2099-01-05", "none");
        sync.sync();

        assertThat(CALLS).isEmpty();
    }

    @Test
    void theCallbackOnlyAcceptsAStateTheOwnerStartedAndOnlyOnce() throws Exception {
        mvc.perform(get("/api/v1/calendar/google/callback").param("code", "c").param("state", "forged"))
                .andExpect(header().string("Location", "http://localhost:5173/calendar?google=failed"));
        String state = beginState();
        mvc.perform(get("/api/v1/calendar/google/callback").param("code", "c").param("state", state));
        mvc.perform(get("/api/v1/calendar/google/callback").param("code", "c").param("state", state))
                .andExpect(header().string("Location", "http://localhost:5173/calendar?google=failed"));
        mvc.perform(get("/api/v1/calendar/google")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/calendar/google/connect")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/calendar/google")).andExpect(status().isUnauthorized());
    }

    @Test
    void aMonthlySeriesLateInTheMonthFallsOnTheLastDayLikeItDoesHere() {
        assertThat(GoogleSync.rule("monthly", 15)).isEqualTo("RRULE:FREQ=MONTHLY");
        assertThat(GoogleSync.rule("monthly", 31)).isEqualTo("RRULE:FREQ=MONTHLY;BYMONTHDAY=28,29,30,31;BYSETPOS=-1");
        assertThat(GoogleSync.rule("daily", 31)).isEqualTo("RRULE:FREQ=DAILY");
        assertThat(GoogleSync.rule("none", 1)).isNull();
    }
}
