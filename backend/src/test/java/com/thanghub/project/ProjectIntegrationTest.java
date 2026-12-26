package com.thanghub.project;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

/** Projects, and tasks tied to them. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class ProjectIntegrationTest {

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
        jdbc.update("delete from prj_project");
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

    private String project(String name) throws Exception {
        return make("/api/v1/project/projects", "{\"name\":\"" + name + "\"}");
    }

    private String child(String path, String project, String extra) throws Exception {
        return make("/api/v1/project/" + path, "{\"projectId\":\"" + project + "\"," + extra + "}");
    }

    private ResultActions task(String id, String json) throws Exception {
        return send(patch("/api/v1/task/tasks/" + id), json);
    }

    @Test
    void projectNamesAreRequiredAndUnique() throws Exception {
        project("Alpha");
        send(post("/api/v1/project/projects"), "{\"name\":\"  \"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("name"));
        send(post("/api/v1/project/projects"), "{\"name\":\"alpha\"}").andExpect(status().isConflict());
    }

    @Test
    void aGoalStaysWithinItsProjectAndOutlivesItsStrategy() throws Exception {
        String a = project("A");
        String b = project("B");
        String strategy = child("strategies", a, "\"title\":\"SEO\"");
        send(post("/api/v1/project/goals"),
                "{\"projectId\":\"" + b + "\",\"strategyId\":\"" + strategy + "\",\"title\":\"x\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("strategyId"));
        String goal = child("goals", a, "\"strategyId\":\"" + strategy + "\",\"title\":\"g\",\"dueDate\":\"2027-01-31\"");
        send(put("/api/v1/project/goals/" + goal), "{\"strategyId\":\"" + strategy + "\",\"title\":\"g2\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.projectId").value(a));
        auth(delete("/api/v1/project/strategies/" + strategy)).andExpect(status().isNoContent());
        auth(get("/api/v1/project/goals?project=" + a)).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].strategyId").value(nullValue()));
    }

    @Test
    void aTaskTakesGoalsAndAccountsOfItsProjectOnly() throws Exception {
        String a = project("A");
        String b = project("B");
        String goal = child("goals", a, "\"title\":\"g\"");
        String account = child("accounts", a, "\"name\":\"Host\",\"username\":\"me\",\"password\":\" p w \"");
        auth(get("/api/v1/project/accounts?project=" + a)).andExpect(jsonPath("$[0].password").value(" p w "));
        String id = make("/api/v1/task/tasks", "{\"title\":\"t\",\"goal\":\"" + goal + "\"}");
        auth(get("/api/v1/task/tasks")).andExpect(jsonPath("$[0].project").value(a)).andExpect(jsonPath("$[0].goal").value(goal));
        task(id, "{\"account\":\"" + account + "\"}").andExpect(status().isOk());
        task(id, "{\"project\":\"" + b + "\"}").andExpect(jsonPath("$.goal").value(nullValue()))
                .andExpect(jsonPath("$.account").value(nullValue()));
        task(id, "{\"goal\":\"" + goal + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("goal"));
    }

    @Test
    void deletingAProjectKeepsItsTasks() throws Exception {
        String a = project("A");
        String goal = child("goals", a, "\"title\":\"g\"");
        make("/api/v1/task/tasks", "{\"goal\":\"" + goal + "\"}");
        auth(delete("/api/v1/project/projects/" + a)).andExpect(status().isNoContent());
        auth(get("/api/v1/project/goals")).andExpect(jsonPath("$", hasSize(0)));
        auth(get("/api/v1/task/tasks")).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].project").value(nullValue())).andExpect(jsonPath("$[0].goal").value(nullValue()));
    }
}
