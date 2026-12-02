package com.thanghub.core.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.thanghub.core.AppProperties;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=Owner@Example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class AuthIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired AppProperties props;
    @Autowired CoreUserRepository users;

    /** Pretends Google just confirmed this identity, which is all the success handler sees. */
    private MockHttpServletResponse googleLogin(String email, boolean verified) throws Exception {
        Instant now = Instant.now();
        OidcIdToken idToken = OidcIdToken.withTokenValue("t")
                .claim("sub", "g-" + email).claim("email", email).claim("email_verified", verified)
                .claim("name", "Owner").issuedAt(now).expiresAt(now.plusSeconds(3600)).build();
        DefaultOidcUser principal = new DefaultOidcUser(List.of(new OidcUserAuthority(idToken)), idToken);
        var auth = new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");
        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, auth);
        return response;
    }

    private static String refreshCookieValue(MockHttpServletResponse response) {
        String header = response.getHeader(HttpHeaders.SET_COOKIE);
        assertThat(header).as("Set-Cookie").isNotNull().startsWith("refresh_token=");
        return header.substring("refresh_token=".length(), header.indexOf(';'));
    }

    private String accessTokenFor(String cookie) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", cookie)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(body, "$.accessToken");
    }

    @Test
    void allowedEmailGetsSessionAndSeesMe_AC1() throws Exception {
        MockHttpServletResponse response = googleLogin("owner@example.com", true);
        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:5173");
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("HttpOnly").contains("SameSite=Lax")
                .contains("Path=/api/v1/auth").contains("Max-Age=").contains("Secure");

        String token = accessTokenFor(refreshCookieValue(response));
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("owner@example.com"));
        // Refreshing again (page reload) keeps the person logged in.
        assertThat(accessTokenFor(refreshCookieValue(response))).isNotBlank();
    }

    @Test
    void otherEmailIsRejectedWithoutSession_AC2() throws Exception {
        MockHttpServletResponse response = googleLogin("stranger@example.com", true);
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).isNull();
        assertThat(users.findByEmail("stranger@example.com")).isEmpty();
    }

    @Test
    void unverifiedEmailIsRejected_AC2() throws Exception {
        MockHttpServletResponse response = googleLogin("owner@example.com", false);
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).isNull();
    }

    @Test
    void apiWithoutTokenIs401ProblemDetails_AC3() throws Exception {
        mvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(get("/api/v1/anything-else")).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutEndsSessionSoOldTokenNoLongerWorks_AC3() throws Exception {
        String cookie = refreshCookieValue(googleLogin("owner@example.com", true));
        String token = accessTokenFor(cookie);

        mvc.perform(post("/api/v1/auth/logout").cookie(new Cookie("refresh_token", cookie)))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("Max-Age=0"),
                                org.hamcrest.Matchers.containsString("Path=/api/v1/auth"))));

        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", cookie)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expiredAccessTokenIs401ButRefreshIssuesNewOne() throws Exception {
        MockHttpServletResponse response = googleLogin("owner@example.com", true);
        String cookie = refreshCookieValue(response);
        UUID userId = users.findByEmail("owner@example.com").orElseThrow().getId();
        UUID sessionId = new SessionServiceProbe().sessionOf(cookie);

        Clock past = Clock.fixed(Instant.now().minusSeconds(3600), ZoneOffset.UTC);
        String expired = new JwtService(props, past).accessToken(userId, sessionId);
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());

        String fresh = accessTokenFor(cookie);
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + fresh))
                .andExpect(status().isOk());
    }

    @Test
    void invalidRefreshCookieIs401() throws Exception {
        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", "bogus")))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized());
    }

    @Autowired SessionService sessions;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Test
    void expiredSessionCannotRefreshAndItsAccessTokenStopsWorking() throws Exception {
        String cookie = refreshCookieValue(googleLogin("owner@example.com", true));
        String token = accessTokenFor(cookie);

        jdbc.update("update core_refresh_token set expires_at = now() - interval '1 minute'");

        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", cookie)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sessionOfAnAccountThatIsNoLongerAllowedCannotRefresh() throws Exception {
        CoreUser former = users.save(new CoreUser(
                com.thanghub.core.common.UuidV7.next(), "former@example.com", "Former"));
        String raw = sessions.start(former.getId()).rawToken();
        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", raw)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void staleAuthorizationHeaderDoesNotBreakRefreshOrLogout() throws Exception {
        String cookie = refreshCookieValue(googleLogin("owner@example.com", true));
        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", cookie))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer stale.token.value"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/auth/logout").cookie(new Cookie("refresh_token", cookie))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer stale.token.value"))
                .andExpect(status().isNoContent());
    }

    @Test
    void healthIsOpenAndOtherNonApiPathsAreClosed() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/foo")).andExpect(result ->
                assertThat(result.getResponse().getStatus()).isGreaterThanOrEqualTo(300));
        mvc.perform(get("/actuator/env")).andExpect(result ->
                assertThat(result.getResponse().getStatus()).isGreaterThanOrEqualTo(300));
    }

    @Test
    void failedGoogleLoginRedirectsHomeWithError() throws Exception {
        mvc.perform(get("/login/oauth2/code/google").param("error", "access_denied"))
                .andExpect(redirectedUrl("/?error=login_failed"));
    }

    @Test
    void unknownApiPathFailsAsProblemDetails() throws Exception {
        String token = accessTokenFor(refreshCookieValue(googleLogin("owner@example.com", true)));
        mvc.perform(get("/api/v1/nope").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    /** Finds the session id behind a raw refresh token. */
    class SessionServiceProbe {
        UUID sessionOf(String rawCookie) {
            return sessions.findActive(rawCookie).orElseThrow().getId();
        }
    }
}
