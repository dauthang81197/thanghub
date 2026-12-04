package com.thanghub.calendar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Story 5.5: the times events happen within any range of days, for the month grid. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class CalendarRangeIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;

    String bearer;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from cal_event");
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

    private void event(String title, String date, String time, String repeat) throws Exception {
        mvc.perform(post("/api/v1/calendar/events").header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"%s\",\"date\":\"%s\",\"time\":\"%s\",\"repeat\":\"%s\"}".formatted(title, date, time, repeat)))
                .andExpect(status().isCreated());
    }

    private ResultActions list(String query) throws Exception {
        return mvc.perform(get("/api/v1/calendar/events" + query).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    @Test
    void listsEveryTimeInARangeIncludingBothEndDaysInVietnamTime() throws Exception {
        event("before", "2001-03-04", "23:59", "none");
        event("first", "2001-03-05", "00:00", "none");
        event("last", "2001-03-07", "23:59", "none");
        event("after", "2001-03-08", "00:00", "none");
        list("?from=2001-03-05&to=2001-03-07").andExpect(status().isOk())
                .andExpect(jsonPath("$[*].title", contains("first", "last")))
                .andExpect(jsonPath("$[0].date").value("2001-03-05"))
                .andExpect(jsonPath("$[1].date").value("2001-03-07"));
    }

    @Test
    void repeatsASeriesInThePastAndTheFutureButNeverBeforeItsFirstDate() throws Exception {
        event("weekly", "2001-03-07", "09:00", "weekly");
        list("?from=2001-03-01&to=2001-03-21").andExpect(jsonPath("$[*].date", contains("2001-03-07", "2001-03-14", "2001-03-21")))
                .andExpect(jsonPath("$[2].startDate").value("2001-03-07"));
        list("?from=2150-06-01&to=2150-06-07").andExpect(jsonPath("$.length()").value(1));
        list("?from=2001-02-01&to=2001-02-28").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void keepsTheListOfTheNextThirtyDaysWithoutARange() throws Exception {
        event("past", "2001-03-07", "09:00", "none");
        event("series", "2001-03-07", "09:00", "daily");
        list("").andExpect(status().isOk()).andExpect(jsonPath("$[0].title").value("series")).andExpect(jsonPath("$.length()").value(30));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "?from=2001-3-1&to=2001-03-02|from",
        "?from=2001-03-01&to=soon|to",
        "?from=2001-03-01|to",
        "?to=2001-03-01|from",
        "?from=2001-03-02&to=2001-03-01|to",
        "?from=2001-01-01&to=2001-03-04|to"
    })
    void refusesABadRangeByName(String query, String field) throws Exception {
        list(query).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value(field));
    }

    @Test
    void allowsSixtyTwoDaysAndNeedsASignIn() throws Exception {
        list("?from=2001-01-01&to=2001-03-03").andExpect(status().isOk());
        mvc.perform(get("/api/v1/calendar/events?from=2001-01-01&to=2001-01-02")).andExpect(status().isUnauthorized());
    }

    @Test
    void answersAMonthOfTwoHundredEventsInUnderThreeSeconds() throws Exception {
        for (int i = 0; i < 200; i++) {
            event("e" + i, "2001-0%d-0%d".formatted(1 + i % 3, 1 + i % 9), "09:00", i % 2 == 0 ? "daily" : "weekly");
        }
        Instant began = Instant.now();
        list("?from=2001-03-26&to=2001-05-06").andExpect(status().isOk());
        assertThat(java.time.Duration.between(began, Instant.now())).isLessThan(java.time.Duration.ofSeconds(3));
    }
}
