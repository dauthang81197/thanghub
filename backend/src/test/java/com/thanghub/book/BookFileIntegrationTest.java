package com.thanghub.book;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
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

/** PDF files of books: import, attach, read, remember the page. The file store is kept in memory. */
@Testcontainers
@AutoConfigureMockMvc
@Import(BookFileIntegrationTest.Stores.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class BookFileIntegrationTest {

    static class MemoryStore implements BookFileStore {
        final Map<String, byte[]> files = new ConcurrentHashMap<>();
        boolean configured = true;
        boolean failPut;
        boolean failOpen;
        boolean failDelete;

        @Override
        public boolean configured() {
            return configured;
        }

        @Override
        public void put(String key, Source source, long size) {
            if (failPut) {
                throw new IllegalStateException("down");
            }
            try (InputStream in = source.open()) {
                files.put(key, in.readAllBytes());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public InputStream open(String key) {
            if (failOpen) {
                throw new IllegalStateException("down");
            }
            return new ByteArrayInputStream(files.get(key));
        }

        @Override
        public void delete(String key) {
            if (failDelete) {
                throw new IllegalStateException("down");
            }
            files.remove(key);
        }
    }

    @TestConfiguration
    static class Stores {
        @Bean
        @Primary
        MemoryStore memoryStore() {
            return new MemoryStore();
        }
    }

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;
    @Autowired MemoryStore store;
    @LocalServerPort int port;

    String bearer;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from book_book");
        store.files.clear();
        store.configured = true;
        store.failPut = store.failOpen = store.failDelete = false;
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
        String set = login.getHeader(HttpHeaders.SET_COOKIE);
        String cookie = set.substring("refresh_token=".length(), set.indexOf(';'));
        String body = mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", cookie)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private static byte[] pdf(String text) {
        return ("%PDF-1.7\n" + text).getBytes(StandardCharsets.UTF_8);
    }

    private static MockMultipartFile file(String name, byte[] bytes) {
        return new MockMultipartFile("file", name, "application/pdf", bytes);
    }

    private ResultActions call(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private ResultActions importPdf(String name, byte[] bytes) throws Exception {
        return call(multipart("/api/v1/book/books/import").file(file(name, bytes)));
    }

    private ResultActions attach(String id, String name, byte[] bytes) throws Exception {
        return call(multipart(org.springframework.http.HttpMethod.PUT, "/api/v1/book/books/" + id + "/file")
                .file(file(name, bytes)));
    }

    private static String idOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
    }

    private ResultActions page(String id, String json) throws Exception {
        return call(put("/api/v1/book/books/" + id + "/page").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions list() throws Exception {
        return call(get("/api/v1/book/books"));
    }

    private ResultActions read(String id) throws Exception {
        return call(get("/api/v1/book/books/" + id + "/file"));
    }

    private String addPlain() throws Exception {
        return idOf(call(post("/api/v1/book/books").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Dune\",\"author\":\"Herbert\",\"status\":\"reading\",\"note\":\"hay\"}"))
                .andExpect(status().isCreated()));
    }

    @Test
    void importsAPdfAsANewBookAndGivesTheSameBytesBack() throws Exception {
        String id = idOf(importPdf("Nhà giả kim.PDF", pdf("abc")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Nhà giả kim"))
                .andExpect(jsonPath("$.status").value("want"))
                .andExpect(jsonPath("$.fileName").value("Nhà giả kim.PDF"))
                .andExpect(jsonPath("$.fileSize").value(pdf("abc").length)));
        list().andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].fileName").exists());
        read(id).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().longValue(HttpHeaders.CONTENT_LENGTH, pdf("abc").length))
                .andExpect(content().bytes(pdf("abc")));
        assertThat(store.files.keySet()).singleElement().asString().startsWith("books/" + id + "/").endsWith(".pdf");
    }

    @Test
    void cutsAVeryLongFileNameToATitle() throws Exception {
        importPdf("a".repeat(400) + ".pdf", pdf("x")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("a".repeat(300)));
    }

    @Test
    void attachesAndReplacesKeepingTheBookAndStartingAtPageOne() throws Exception {
        String id = addPlain();
        attach(id, "one.pdf", pdf("one")).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Dune")).andExpect(jsonPath("$.author").value("Herbert"))
                .andExpect(jsonPath("$.status").value("reading")).andExpect(jsonPath("$.note").value("hay"));
        page(id, "{\"page\":7}").andExpect(status().isNoContent());
        // Editing the book leaves its file and page alone.
        call(put("/api/v1/book/books/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Dune 2\",\"status\":\"done\"}"))
                .andExpect(jsonPath("$.fileName").value("one.pdf")).andExpect(jsonPath("$.lastPage").value(7));
        attach(id, "two.pdf", pdf("two")).andExpect(jsonPath("$.fileName").value("two.pdf"))
                .andExpect(jsonPath("$.lastPage").doesNotExist());
        assertThat(store.files).hasSize(1);
        read(id).andExpect(content().bytes(pdf("two")));
    }

    @Test
    void rejectsWhatIsNotAPdf() throws Exception {
        for (byte[] bytes : List.of(new byte[0], "hello".getBytes(), "%PD".getBytes())) {
            importPdf("x.pdf", bytes).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("file"));
        }
        call(multipart("/api/v1/book/books/import")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("file"));
        list().andExpect(jsonPath("$.length()").value(0));
        assertThat(store.files).isEmpty();
    }

    @Test
    void rejectsAFileOver50MbInTheService() throws Exception {
        byte[] big = new byte[(int) BookFileService.MAX_BYTES + 1];
        System.arraycopy(pdf(""), 0, big, 0, 5);
        importPdf("big.pdf", big).andExpect(status().isPayloadTooLarge()).andExpect(jsonPath("$.field").value("file"));
        assertThat(store.files).isEmpty();
    }

    /** Through the real server: the container's own limit, which MockMvc does not apply. */
    @Test
    void theServerAnswers413ToATooLargeUploadAndTakesA40MbOne() throws Exception {
        HttpResponse<String> refused = upload(51 * 1024 * 1024);
        assertThat(refused.statusCode()).isEqualTo(413);
        assertThat(refused.body()).contains("\"field\":\"file\"");
        HttpResponse<String> taken = upload(40 * 1024 * 1024);
        assertThat(taken.statusCode()).isEqualTo(201);
        assertThat(taken.body()).contains("\"title\":\"Truyện Kiều\"");
    }

    private HttpResponse<String> upload(int size) throws Exception {
        byte[] bytes = new byte[size];
        System.arraycopy(pdf(""), 0, bytes, 0, 5);
        byte[] head = ("--b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"Truyện Kiều.pdf\"\r\n"
                + "Content-Type: application/pdf\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/book/books/import"))
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .header(HttpHeaders.CONTENT_TYPE, "multipart/form-data; boundary=b")
                .POST(HttpRequest.BodyPublishers.ofByteArrays(List.of(head, bytes, "\r\n--b--\r\n".getBytes())))
                .build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void leavesNothingHalfDoneWhenTheStoreFails() throws Exception {
        String id = addPlain();
        attach(id, "one.pdf", pdf("one")).andExpect(status().isOk());
        store.failPut = true;
        importPdf("x.pdf", pdf("x")).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.detail").exists());
        attach(id, "two.pdf", pdf("two")).andExpect(status().isServiceUnavailable());
        list().andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].fileName").value("one.pdf"));
        read(id).andExpect(content().bytes(pdf("one")));
        store.failOpen = true;
        read(id).andExpect(status().isServiceUnavailable());
    }

    @Test
    void answers503ToFileCallsWhenNotConfigured() throws Exception {
        String id = idOf(importPdf("x.pdf", pdf("x")));
        store.configured = false;
        importPdf("y.pdf", pdf("y")).andExpect(status().isServiceUnavailable());
        attach(id, "y.pdf", pdf("y")).andExpect(status().isServiceUnavailable());
        read(id).andExpect(status().isServiceUnavailable());
        list().andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void answers404WhenThereIsNoFileOrNoBook() throws Exception {
        String plain = addPlain();
        read(plain).andExpect(status().isNotFound());
        page(plain, "{\"page\":2}").andExpect(status().isNotFound());
        String gone = idOf(importPdf("x.pdf", pdf("x")));
        call(delete("/api/v1/book/books/" + gone)).andExpect(status().isNoContent());
        read(gone).andExpect(status().isNotFound());
        attach(gone, "y.pdf", pdf("y")).andExpect(status().isNotFound());
        assertThat(store.files).isEmpty();
    }

    @Test
    void remembersThePageAndRejectsABadOne() throws Exception {
        String id = idOf(importPdf("x.pdf", pdf("x")));
        page(id, "{\"page\":12}").andExpect(status().isNoContent());
        list().andExpect(jsonPath("$[0].lastPage").value(12));
        for (String bad : List.of("{\"page\":0}", "{\"page\":-3}", "{}")) {
            page(id, bad).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("page"));
        }
        list().andExpect(jsonPath("$[0].lastPage").value(12));
    }

    @Test
    void deletesTheFileWithTheBookAndStillDeletesWhenThatFails() throws Exception {
        String first = idOf(importPdf("a.pdf", pdf("a")));
        call(delete("/api/v1/book/books/" + first)).andExpect(status().isNoContent());
        assertThat(store.files).isEmpty();
        String second = idOf(importPdf("b.pdf", pdf("b")));
        store.failDelete = true;
        call(delete("/api/v1/book/books/" + second)).andExpect(status().isNoContent());
        list().andExpect(jsonPath("$.length()").value(0));
    }

    /** Page turns, edits and replacements arriving together must never leave the row pointing at a removed file. */
    @Test
    void keepsTheRowAndItsFileTogetherUnderConcurrentWrites() throws Exception {
        String id = idOf(importPdf("x.pdf", pdf("x")));
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(6)) {
            for (int round = 0; round < 40; round++) {
                List<java.util.concurrent.Callable<ResultActions>> calls = List.of(
                        () -> attach(id, "y.pdf", pdf("y")),
                        () -> page(id, "{\"page\":3}"),
                        () -> page(id, "{\"page\":4}"),
                        () -> attach(id, "z.pdf", pdf("z")),
                        () -> call(put("/api/v1/book/books/" + id).contentType(MediaType.APPLICATION_JSON)
                                .content("{\"title\":\"x\",\"status\":\"done\"}")),
                        () -> page(id, "{\"page\":5}"));
                for (var done : pool.invokeAll(calls)) {
                    done.get();
                }
                String key = jdbc.queryForObject("select file_key from book_book", String.class);
                assertThat(store.files.keySet()).as("round %s", round).containsExactly(key);
            }
        }
    }

    @Test
    void needsSignIn() throws Exception {
        String id = idOf(importPdf("x.pdf", pdf("x")));
        mvc.perform(multipart("/api/v1/book/books/import").file(file("y.pdf", pdf("y"))))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/book/books/" + id + "/file")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/book/books/" + id + "/page").contentType(MediaType.APPLICATION_JSON)
                .content("{\"page\":2}")).andExpect(status().isUnauthorized());
        assertThat(store.files).hasSize(1);
    }
}
