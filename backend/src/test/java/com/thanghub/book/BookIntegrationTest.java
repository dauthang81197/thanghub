package com.thanghub.book;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

/** Story 3.1: the reading list. */
@Testcontainers
@AutoConfigureMockMvc
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class BookIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;

    String bearer;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from book_book");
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

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,
            String json) throws Exception {
        return mvc.perform(req.header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions add(String json) throws Exception {
        return send(post("/api/v1/book/books"), json);
    }

    private String addBook(String title, String status) throws Exception {
        String body = add("{\"title\":\"" + title + "\",\"status\":\"" + status + "\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private ResultActions list(String query) throws Exception {
        return mvc.perform(get("/api/v1/book/books" + query).header(HttpHeaders.AUTHORIZATION, bearer));
    }

    @Test
    void addsABookWithDefaultStatusAndKeepsItAfterReload() throws Exception {
        add("{\"title\":\"Sapiens\"}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Sapiens"))
                .andExpect(jsonPath("$.status").value("want"))
                .andExpect(jsonPath("$.author").doesNotExist())
                .andExpect(jsonPath("$.note").doesNotExist());
        list("").andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].title").value("Sapiens"));
    }

    @ParameterizedTest
    @CsvSource({"reading", "done"})
    void addsABookWithAChosenStatus(String chosen) throws Exception {
        add("{\"title\":\"Dune\",\"author\":\"Herbert\",\"status\":\"" + chosen + "\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value(chosen))
                .andExpect(jsonPath("$.author").value("Herbert"));
    }

    @Test
    void rejectsBadInputNamingTheField() throws Exception {
        add("{\"title\":\"\"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("title"));
        add("{\"title\":\"   \"}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("title"));
        add("{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("title"));
        add("{\"title\":\"" + "a".repeat(301) + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("title"));
        add("{\"title\":\"x\",\"author\":\"" + "a".repeat(201) + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("author"));
        add("{\"title\":\"x\",\"note\":\"" + "a".repeat(5001) + "\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("note"));
        add("{\"title\":\"x\",\"status\":\"finished\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("status"));
        list("").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void changesStatusBackAndForth() throws Exception {
        String id = addBook("Sapiens", "want");
        for (String next : List.of("reading", "done", "want")) {
            send(put("/api/v1/book/books/" + id), "{\"title\":\"Sapiens\",\"status\":\"" + next + "\"}")
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value(next));
            list("").andExpect(jsonPath("$[0].status").value(next));
        }
    }

    @Test
    void keepsEditsToTheNoteAndClearsItWhenBlank() throws Exception {
        String id = addBook("Sapiens", "reading");
        send(put("/api/v1/book/books/" + id), "{\"title\":\"Sapiens\",\"status\":\"reading\",\"note\":\"Chương 3 hay\"}")
                .andExpect(status().isOk());
        list("").andExpect(jsonPath("$[0].note").value("Chương 3 hay"));
        send(put("/api/v1/book/books/" + id), "{\"title\":\"Sapiens\",\"status\":\"reading\",\"note\":\"  \"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.note").doesNotExist());
        list("").andExpect(jsonPath("$[0].note").doesNotExist());
    }

    @Test
    void filtersByStatusAndSearchesByTitleAnyCase() throws Exception {
        addBook("Sapiens", "want");
        addBook("Dune", "reading");
        addBook("Sapphire", "done");
        list("").andExpect(jsonPath("$.length()").value(3));
        list("?status=reading").andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].title").value("Dune"));
        list("?status=want").andExpect(jsonPath("$.length()").value(1));
        list("?q=SAP").andExpect(jsonPath("$.length()").value(2));
        list("?q=sap&status=done").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Sapphire"));
        list("?q=%25").andExpect(jsonPath("$.length()").value(0));
        list("?q=zzz").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        list("?status=nope").andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("status"));
    }

    private String addWithCategory(String title, String category) throws Exception {
        String body = add("{\"title\":\"" + title + "\",\"category\":\"" + category + "\"}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private ResultActions setCategory(String id, String title, String category) throws Exception {
        return send(put("/api/v1/book/books/" + id),
                "{\"title\":\"" + title + "\",\"status\":\"want\",\"category\":\"" + category + "\"}");
    }

    @Test
    void keepsACategoryWithTidiedSpaces() throws Exception {
        addWithCategory("Hanon", "  Sách   piano ");
        list("").andExpect(jsonPath("$[0].category").value("Sách piano"));
    }

    @Test
    void leavesABookWithoutACategoryWhenBlank() throws Exception {
        String id = addWithCategory("Hanon", "   ");
        list("").andExpect(jsonPath("$[0].category").doesNotExist());
        setCategory(id, "Hanon", "Piano").andExpect(jsonPath("$.category").value("Piano"));
        setCategory(id, "Hanon", "").andExpect(status().isOk()).andExpect(jsonPath("$.category").doesNotExist());
    }

    @Test
    void reusesTheSpellingAnotherBookAlreadyHas() throws Exception {
        addWithCategory("Hanon", "Kỹ thuật");
        add("{\"title\":\"Czerny\",\"category\":\"KỸ THUẬT\"}").andExpect(jsonPath("$.category").value("Kỹ thuật"));
        String id = addBook("Dune", "want");
        setCategory(id, "Dune", "kỹ thuật").andExpect(jsonPath("$.category").value("Kỹ thuật"));
    }

    @Test
    void letsTheOnlyBookOfACategoryChangeItsCapitals() throws Exception {
        String id = addWithCategory("Hanon", "piano");
        setCategory(id, "Hanon", "Piano").andExpect(jsonPath("$.category").value("Piano"));
        list("").andExpect(jsonPath("$[0].category").value("Piano"));
    }

    @Test
    void rejectsATooLongCategoryAndChangesNothing() throws Exception {
        String id = addWithCategory("Hanon", "a".repeat(50));
        setCategory(id, "Khác", "a".repeat(51)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("category"));
        list("").andExpect(jsonPath("$[0].title").value("Hanon")).andExpect(jsonPath("$[0].category").value("a".repeat(50)));
    }

    @Test
    void listsNewestFirst() throws Exception {
        addBook("Cũ", "want");
        addBook("Mới", "want");
        list("").andExpect(jsonPath("$[0].title").value("Mới")).andExpect(jsonPath("$[1].title").value("Cũ"));
    }

    @Test
    void editsTitleAndAuthor() throws Exception {
        String id = addBook("Sapien", "want");
        send(put("/api/v1/book/books/" + id), "{\"title\":\"Sapiens\",\"author\":\"Harari\",\"status\":\"want\"}")
                .andExpect(status().isOk());
        list("").andExpect(jsonPath("$[0].title").value("Sapiens")).andExpect(jsonPath("$[0].author").value("Harari"));
        send(put("/api/v1/book/books/" + id), "{\"title\":\"\",\"status\":\"want\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("title"));
        list("").andExpect(jsonPath("$[0].title").value("Sapiens"));
    }

    @Test
    void deletesForGoodAndThenReportsItGone() throws Exception {
        String id = addBook("Sapiens", "want");
        mvc.perform(delete("/api/v1/book/books/" + id).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNoContent());
        list("").andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete("/api/v1/book/books/" + id).header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isNotFound());
        send(put("/api/v1/book/books/" + id), "{\"title\":\"x\",\"status\":\"want\"}").andExpect(status().isNotFound());
    }

    @Test
    void allowsTwoBooksWithTheSameTitle() throws Exception {
        addBook("Sapiens", "want");
        addBook("Sapiens", "want");
        list("").andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void rejectsRequestsWithoutAToken() throws Exception {
        mvc.perform(get("/api/v1/book/books")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/book/books").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"x\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/book/books/" + java.util.UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"x\"}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/book/books/" + java.util.UUID.randomUUID())).andExpect(status().isUnauthorized());
    }

    @Test
    void storesTheCreationTimeSoActiveDaysCanBeCounted() throws Exception {
        addBook("A", "want");
        addBook("B", "want");
        addBook("C", "want");
        jdbc.update("update book_book set created_at = now() - interval '2 days' where title = 'A'");
        jdbc.update("update book_book set created_at = now() - interval '1 day' where title = 'B'");
        Integer days = jdbc.queryForObject("""
                select count(distinct (created_at at time zone 'UTC')::date) from book_book
                where created_at >= now() - interval '7 days'""", Integer.class);
        assertThat(days).isEqualTo(3);
        assertThat(jdbc.queryForObject("select count(*) from book_book where created_at is null", Integer.class)).isZero();
    }

    @Test
    void storesTablePrefixedByModule() {
        Integer n = jdbc.queryForObject(
                "select count(*) from information_schema.tables where table_name = 'book_book'", Integer.class);
        assertThat(n).isEqualTo(1);
    }

    @Test
    void listsFiveHundredBooksQuickly() throws Exception {
        jdbc.batchUpdate("insert into book_book (id, title, status, created_at) values (?, ?, 'want', now())",
                java.util.stream.IntStream.range(0, 500)
                        .mapToObj(i -> new Object[] {com.thanghub.core.common.UuidV7.next(), "Sách " + i}).toList());
        long start = System.nanoTime();
        list("?q=sách").andExpect(jsonPath("$.length()").value(500));
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(3000);
    }
}
