package com.thanghub.fbpage;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Facebook pages, and tasks tied to them. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class FbPageIntegrationTest {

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
        jdbc.update("delete from fb_page");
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

    private ResultActions auth(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private ResultActions send(MockHttpServletRequestBuilder req, String json) throws Exception {
        return auth(req.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String make(String path, String json) throws Exception {
        String body = send(post(path), json).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private static final String PAGES = "/api/v1/fbpage/pages";

    @Test
    void pagesAreAddedChangedAndRemoved() throws Exception {
        String id = make(PAGES, "{\"name\":\"Shop\",\"url\":\"facebook.com/shop\"}");
        auth(get(PAGES)).andExpect(jsonPath("$[0].url").value("https://facebook.com/shop"));
        send(put(PAGES + "/" + id), "{\"name\":\"Shop 2\",\"note\":\"n\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Shop 2")).andExpect(jsonPath("$.url").value(nullValue()));
        auth(delete(PAGES + "/" + id)).andExpect(status().isNoContent());
        auth(get(PAGES)).andExpect(jsonPath("$", hasSize(0)));
        auth(delete(PAGES + "/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void namesAreRequiredAndUniqueAndLinksAreWebAddresses() throws Exception {
        make(PAGES, "{\"name\":\"Shop\"}");
        send(post(PAGES), "{\"name\":\" \"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("name"));
        send(post(PAGES), "{\"name\":\"shop\"}").andExpect(status().isConflict());
        send(post(PAGES), "{\"name\":\"x\",\"url\":\"javascript:alert(1)\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("url"));
    }

    @Test
    void aTaskBelongsToAPageAndOutlivesIt() throws Exception {
        String page = make(PAGES, "{\"name\":\"Shop\"}");
        String id = make("/api/v1/task/tasks", "{\"title\":\"t\",\"fbPage\":\"" + page + "\"}");
        auth(get("/api/v1/task/tasks")).andExpect(jsonPath("$[0].fbPage").value(page));
        send(patch("/api/v1/task/tasks/" + id), "{\"fbPage\":\"" + java.util.UUID.randomUUID() + "\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("fbPage"));
        auth(delete(PAGES + "/" + page)).andExpect(status().isNoContent());
        auth(get("/api/v1/task/tasks")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fbPage").value(nullValue()));
        assertThat(jdbc.queryForObject("select count(*) from task_item", Long.class)).isEqualTo(1);
    }
}
