package com.thanghub.course;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

/** The owner connects Google Drive once and a part's Drive video plays through it, against a stand-in for Google. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    "spring.security.oauth2.client.registration.google.client-id=test-client",
    "spring.security.oauth2.client.registration.google.client-secret=test-client-secret"
})
class DriveAccessIntegrationTest {
    static final String FILE = "1AbCdEfGhIjKlMn";
    static final byte[] VIDEO = "0123456789".getBytes(StandardCharsets.UTF_8);

    record Call(String path, String auth, String range) {}

    static final List<Call> CALLS = new ArrayList<>();
    static volatile boolean revoked;
    static volatile boolean driveDown;
    static final HttpServer GOOGLE = start();

    static HttpServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                exchange.getRequestBody().readAllBytes();
                String path = exchange.getRequestURI().getPath();
                if (path.equals("/token")) {
                    boolean bad = revoked;
                    byte[] out = (bad ? "{\"error\":\"invalid_grant\"}"
                            : "{\"access_token\":\"access-1\",\"expires_in\":3600,\"refresh_token\":\"refresh-secret\","
                                    + "\"scope\":\"" + DriveAccess.SCOPE + "\"}").getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().add("Content-Type", "application/json");
                    exchange.sendResponseHeaders(bad ? 400 : 200, out.length);
                    exchange.getResponseBody().write(out);
                } else {
                    if (driveDown) {
                        byte[] err = "{\"error\":{\"code\":403,\"errors\":[{\"reason\":\"accessNotConfigured\"}]}}"
                                .getBytes(StandardCharsets.UTF_8);
                        exchange.sendResponseHeaders(403, err.length);
                        exchange.getResponseBody().write(err);
                        exchange.close();
                        return;
                    }
                    String range = exchange.getRequestHeaders().getFirst("Range");
                    CALLS.add(new Call(path, exchange.getRequestHeaders().getFirst("Authorization"), range));
                    byte[] out = VIDEO;
                    int status = 200;
                    if (range != null) {
                        out = java.util.Arrays.copyOfRange(VIDEO, 2, 6);
                        exchange.getResponseHeaders().add("Content-Range", "bytes 2-5/10");
                        status = 206;
                    }
                    exchange.getResponseHeaders().add("Content-Type", "application/octet-stream");
                    exchange.sendResponseHeaders(status, out.length);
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
        registry.add("app.google-drive.token-url", () -> url + "/token");
        registry.add("app.google-drive.api-url", () -> url);
    }

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @org.springframework.test.context.bean.override.mockito.MockitoBean com.thanghub.core.assistant.TextGenerator ai;

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;

    String bearer;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from crs_drive_account");
        jdbc.update("delete from crs_drive_state");
        CALLS.clear();
        revoked = false;
        driveDown = false;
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

    private String json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder b, String body)
            throws Exception {
        return mvc.perform(b.header(HttpHeaders.AUTHORIZATION, bearer).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
    }

    private String beginState(String returnTo) throws Exception {
        String body = json(post("/api/v1/course/drive/connect"), "{\"returnTo\":\"" + returnTo + "\"}");
        String url = JsonPath.read(body, "$.url");
        assertThat(url).contains("access_type=offline", "client_id=test-client", "drive.readonly",
                "redirect_uri=http%3A%2F%2Flocalhost%3A5173%2Fapi%2Fv1%2Fcourse%2Fdrive%2Fcallback");
        return url.substring(url.indexOf("state=") + 6);
    }

    private void connect() throws Exception {
        mvc.perform(get("/api/v1/course/drive/callback").param("code", "c").param("state", beginState("/courses")))
                .andExpect(status().isFound());
    }

    /** A part whose video is the Drive file. */
    private String partWithDriveVideo() throws Exception {
        String parent = JsonPath.read(json(post("/api/v1/course/courses"), "{\"title\":\"K\"}"), "$.id");
        String child = JsonPath.read(json(post("/api/v1/course/courses"),
                "{\"title\":\"C\",\"parentId\":\"" + parent + "\"}"), "$.id");
        String lesson = JsonPath.read(json(post("/api/v1/course/courses/" + child + "/lessons"), "{\"title\":\"L\"}"), "$.id");
        return JsonPath.read(json(post("/api/v1/course/lessons/" + lesson + "/parts"),
                "{\"title\":\"P\",\"driveUrl\":\"https://drive.google.com/file/d/" + FILE + "/view\"}"), "$.id");
    }

    @Test
    void connectsOnceThenPlaysTheVideoThroughDrive() throws Exception {
        String part = partWithDriveVideo();
        mvc.perform(get("/api/v1/course/drive").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$.configured").value(true)).andExpect(jsonPath("$.connected").value(false));
        mvc.perform(get("/api/v1/course/parts/" + part).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$.driveConnect").value(true)).andExpect(jsonPath("$.driveStreamUrl").doesNotExist());

        mvc.perform(get("/api/v1/course/drive/callback").param("code", "c")
                .param("state", beginState("/courses?course=k&part=p")))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://localhost:5173/courses?course=k&part=p&drive=connected"));
        assertThat(jdbc.queryForObject("select refresh_token from crs_drive_account", String.class))
                .doesNotContain("refresh-secret");

        String view = mvc.perform(get("/api/v1/course/parts/" + part).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$.driveConnect").value(false)).andReturn().getResponse().getContentAsString();
        String link = JsonPath.read(view, "$.driveStreamUrl");
        assertThat(link).startsWith("/api/v1/course/drive/stream/" + FILE + "?exp=");

        // a <video> sends no bearer token: the signed link is enough
        var whole = mvc.perform(get(link)).andExpect(status().isOk()).andReturn().getResponse();
        assertThat(whole.getContentAsByteArray()).isEqualTo(VIDEO);
        assertThat(whole.getContentType()).isEqualTo("video/mp4");
        assertThat(CALLS.get(0).auth()).isEqualTo("Bearer access-1");

        var ranged = mvc.perform(get(link).header("Range", "bytes=2-5")).andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", "bytes 2-5/10")).andReturn().getResponse();
        assertThat(ranged.getContentAsString()).isEqualTo("2345");
        assertThat(CALLS.get(1).range()).isEqualTo("bytes=2-5");
    }

    @Test
    void showsAPdfThroughTheSameConnectionInAFrameOfOurOwnPage() throws Exception {
        String part = partWithDriveVideo();
        json(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/course/parts/" + part),
                "{\"title\":\"P\",\"pdfUrl\":\"https://drive.google.com/file/d/" + FILE + "/view\"}");
        mvc.perform(get("/api/v1/course/parts/" + part).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$.driveConnect").value(true)).andExpect(jsonPath("$.pdfStreamUrl").doesNotExist());
        connect();
        String view = mvc.perform(get("/api/v1/course/parts/" + part).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$.driveConnect").value(false)).andReturn().getResponse().getContentAsString();
        String link = JsonPath.read(view, "$.pdfStreamUrl");
        assertThat(link).startsWith("/api/v1/course/drive/pdf/" + FILE + "?exp=");
        var pdf = mvc.perform(get(link)).andExpect(status().isOk())
                .andExpect(header().string("X-Frame-Options", "SAMEORIGIN")).andReturn().getResponse();
        assertThat(pdf.getContentType()).isEqualTo("application/pdf");
        assertThat(pdf.getHeader("Content-Disposition")).isEqualTo("inline");
        assertThat(pdf.getContentAsByteArray()).isEqualTo(VIDEO);
        // a video link does not open the PDF path, nor the other way round
        mvc.perform(get(link.replace("/pdf/", "/stream/"))).andExpect(status().isForbidden());
        mvc.perform(get(link.replaceFirst("\\?.*", "") + "?exp=9999999999&sig=x")).andExpect(status().isForbidden());
    }

    @Test
    void aStreamLinkThatIsForgedOrForAnotherFileIsRefused() throws Exception {
        String part = partWithDriveVideo();
        connect();
        String view = mvc.perform(get("/api/v1/course/parts/" + part).header(HttpHeaders.AUTHORIZATION, bearer))
                .andReturn().getResponse().getContentAsString();
        String link = JsonPath.read(view, "$.driveStreamUrl");
        mvc.perform(get(link.replaceFirst("sig=.*", "sig=forged"))).andExpect(status().isForbidden());
        mvc.perform(get(link.replace(FILE, "1ZzZzZzZzZzZzZz"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/course/drive/stream/" + FILE).param("exp", "9999999999").param("sig", "x"))
                .andExpect(status().isForbidden());
        assertThat(CALLS).isEmpty();
    }

    @Test
    void theCallbackChecksItsStateAndOnlyReturnsInsideTheApp() throws Exception {
        mvc.perform(get("/api/v1/course/drive/callback").param("code", "c").param("state", "forged"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://localhost:5173/courses?drive=failed"));
        assertThat(jdbc.queryForObject("select count(*) from crs_drive_account", Integer.class)).isZero();

        String state = beginState("//evil.example/x");
        mvc.perform(get("/api/v1/course/drive/callback").param("code", "c").param("state", state))
                .andExpect(header().string("Location", "http://localhost:5173/courses?drive=connected"));
        mvc.perform(get("/api/v1/course/drive/callback").param("code", "c").param("state", state))
                .andExpect(header().string("Location", "http://localhost:5173/courses?drive=failed"));
        mvc.perform(post("/api/v1/course/drive/connect")).andExpect(status().isUnauthorized());
    }

    @Test
    void disconnectingAsksAgainAndARevokedGrantIsReported() throws Exception {
        String part = partWithDriveVideo();
        connect();
        mvc.perform(delete("/api/v1/course/drive").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/course/parts/" + part).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$.driveConnect").value(true));

        connect();
        String link = JsonPath.read(mvc.perform(get("/api/v1/course/parts/" + part)
                .header(HttpHeaders.AUTHORIZATION, bearer)).andReturn().getResponse().getContentAsString(),
                "$.driveStreamUrl");
        revoked = true;
        // Google no longer accepts the grant: playing is refused and the owner is asked to connect again
        mvc.perform(get(link)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/course/drive").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$.broken").value(true)).andExpect(jsonPath("$.connected").value(false));
        mvc.perform(get("/api/v1/course/parts/" + part).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(jsonPath("$.driveConnect").value(true));
    }

    private org.springframework.test.web.servlet.ResultActions generate(String pdfUrl) throws Exception {
        return mvc.perform(post("/api/v1/course/exercise/generate").header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"pdfUrl\":" + (pdfUrl == null ? "null" : "\"" + pdfUrl + "\"") + "}"));
    }

    private static final String PDF = "https://drive.google.com/file/d/" + FILE + "/view";

    @Test
    void writesAnExerciseFromThePdfForTheOwnerToReview() throws Exception {
        org.mockito.Mockito.when(ai.generate(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any(byte[].class),
                org.mockito.ArgumentMatchers.anyString())).thenReturn("TITLE: Fill in the blanks.\nI [[am|'m]] here.");
        generate(PDF).andExpect(status().isConflict()).andExpect(jsonPath("$.field").value("drive"));
        connect();
        generate(PDF).andExpect(status().isOk()).andExpect(jsonPath("$.exerciseTitle").value("Fill in the blanks."))
                .andExpect(jsonPath("$.exerciseText").value("I [[am|'m]] here."));
        org.mockito.Mockito.verify(ai).generate(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.eq(VIDEO), org.mockito.ArgumentMatchers.anyString());
        assertThat(CALLS.get(0).auth()).isEqualTo("Bearer access-1");
    }

    @Test
    void refusesWhatItCannotTurnIntoAnExercise() throws Exception {
        connect();
        generate(null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("pdfUrl"));
        generate("https://evil.example/file/d/" + FILE + "/view").andExpect(status().isBadRequest());
        org.mockito.Mockito.when(ai.generate(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any(byte[].class),
                org.mockito.ArgumentMatchers.anyString())).thenReturn("Nothing to blank here");
        generate(PDF).andExpect(status().isBadGateway());
        org.mockito.Mockito.when(ai.generate(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any(byte[].class),
                org.mockito.ArgumentMatchers.anyString())).thenThrow(new com.thanghub.core.assistant.TextGenerator.Unavailable());
        generate(PDF).andExpect(status().isServiceUnavailable());
        mvc.perform(post("/api/v1/course/exercise/generate").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sayswhyDriveRefusedWithGooglesOwnErrorCode() throws Exception {
        String part = partWithDriveVideo();
        connect();
        String link = JsonPath.read(mvc.perform(get("/api/v1/course/parts/" + part)
                .header(HttpHeaders.AUTHORIZATION, bearer)).andReturn().getResponse().getContentAsString(),
                "$.driveStreamUrl");
        driveDown = true;
        var refused = mvc.perform(get(link)).andExpect(status().isForbidden()).andReturn().getResponse();
        assertThat(refused.getContentAsString()).isEqualTo("drive:403:accessNotConfigured");
        driveDown = false;
        mvc.perform(delete("/api/v1/course/drive").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        assertThat(mvc.perform(get(link)).andExpect(status().isForbidden()).andReturn().getResponse()
                .getContentAsString()).isEqualTo("not-connected");
    }
}
