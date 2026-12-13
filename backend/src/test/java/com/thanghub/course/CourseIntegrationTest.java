package com.thanghub.course;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.thanghub.core.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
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
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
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

/** Courses, lessons, videos, covers and hand-ins. The file store is kept in memory. */
@Testcontainers
@AutoConfigureMockMvc
@Import(CourseIntegrationTest.Stores.class)
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class CourseIntegrationTest {

    static class MemoryStore implements CourseFileStore {
        final Map<String, byte[]> files = new ConcurrentHashMap<>();
        final Map<String, String> types = new ConcurrentHashMap<>();
        boolean configured = true;
        boolean failPut;

        @Override
        public boolean configured() {
            return configured;
        }

        @Override
        public void put(String key, String contentType, Source source, long size) {
            if (failPut) {
                throw new IllegalStateException("down");
            }
            try (InputStream in = source.open()) {
                files.put(key, in.readAllBytes());
                types.put(key, contentType);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public String link(String key, Duration ttl) {
            return "https://files.example/" + key + "?ttl=" + ttl.toSeconds();
        }

        @Override
        public void delete(String key) {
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

    private static final byte[] MP4 = {0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm', 1, 2, 3};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4};

    @Autowired MockMvc mvc;
    @Autowired OidcLoginSuccessHandler handler;
    @Autowired JdbcTemplate jdbc;
    @Autowired MemoryStore store;
    @Autowired ObjectMapper json;

    String bearer;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("delete from crs_course");
        store.files.clear();
        store.types.clear();
        store.configured = true;
        store.failPut = false;
        bearer = "Bearer " + accessToken();
    }

    @Test
    void needsASession() throws Exception {
        mvc.perform(get("/api/v1/course/courses")).andExpect(status().isUnauthorized());
    }

    @Test
    void makesACourseWithLessonsInOrder() throws Exception {
        String course = addCourse("Nghe chép chính tả", "IELTS Nền tảng");
        String one = addLesson(course, "Bài 1", null);
        String two = addLesson(course, "Bài 2", "[[a]] [[b]]");
        String three = addLesson(course, "Bài 3", null);

        call(get("/api/v1/course/courses")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Nghe chép chính tả"))
                .andExpect(jsonPath("$[0].level").value("IELTS Nền tảng"))
                .andExpect(jsonPath("$[0].lessonCount").value(3))
                .andExpect(jsonPath("$[0].coverUrl").doesNotExist());
        detail(course).andExpect(jsonPath("$.lessons[*].title", org.hamcrest.Matchers.contains("Bài 1", "Bài 2", "Bài 3")))
                .andExpect(jsonPath("$.lessons[*].position", org.hamcrest.Matchers.contains(1, 2, 3)))
                .andExpect(jsonPath("$.lessons[1].blanks").value(2))
                .andExpect(jsonPath("$.lessons[1].bestScore").doesNotExist());

        call(put("/api/v1/course/courses/" + course + "/order"), Map.of("lessonIds", List.of(three, one, two)))
                .andExpect(status().isOk());
        detail(course).andExpect(jsonPath("$.lessons[*].title", org.hamcrest.Matchers.contains("Bài 3", "Bài 1", "Bài 2")));

        call(delete("/api/v1/course/lessons/" + three)).andExpect(status().isNoContent());
        detail(course).andExpect(jsonPath("$.lessons[*].title", org.hamcrest.Matchers.contains("Bài 1", "Bài 2")))
                .andExpect(jsonPath("$.lessons[*].position", org.hamcrest.Matchers.contains(1, 2)));
    }

    @Test
    void refusesAnOrderThatDoesNotNameEveryLessonOnce() throws Exception {
        String course = addCourse("K", null);
        String one = addLesson(course, "1", null);
        addLesson(course, "2", null);
        call(put("/api/v1/course/courses/" + course + "/order"), Map.of("lessonIds", List.of(one, one)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("lessonIds"));
    }

    @Test
    void validatesCourseAndLesson() throws Exception {
        call(post("/api/v1/course/courses"), Map.of("title", " ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("title"));
        String course = addCourse("K", null);
        call(post("/api/v1/course/courses/" + course + "/lessons"), Map.of("title", "B", "exerciseText", "x [[ y"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("exercise"));
        call(post("/api/v1/course/courses/" + course + "/lessons"), Map.of("title", "B", "exerciseText", "x [[]] y"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("exercise"));
        detail(course).andExpect(jsonPath("$.lessons.length()").value(0));
    }

    @Test
    void theLessonHidesItsAnswersUntilHandedIn() throws Exception {
        String course = addCourse("K", null);
        String lesson = addLesson(course, "Part 1", "Boy: to take [[photos|pictures]] and [[forgot]] it.");

        String body = call(get("/api/v1/course/lessons/" + lesson)).andExpect(status().isOk())
                .andExpect(jsonPath("$.blanks").value(2))
                .andExpect(jsonPath("$.parts[1].blank").value(1))
                .andExpect(jsonPath("$.videoUrl").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("photos").doesNotContain("forgot");

        call(post("/api/v1/course/lessons/" + lesson + "/attempts"), Map.of("answers", List.of(" Pictures ", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(1))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.results[0].correct").value(true))
                .andExpect(jsonPath("$.results[1].correct").value(false))
                .andExpect(jsonPath("$.results[1].answers[0]").value("forgot"));
        call(post("/api/v1/course/lessons/" + lesson + "/attempts"), Map.of("answers", List.of("photos", "forgot")))
                .andExpect(jsonPath("$.score").value(2));

        detail(course).andExpect(jsonPath("$.lessons[0].bestScore").value(2))
                .andExpect(jsonPath("$.lessons[0].total").value(2))
                .andExpect(jsonPath("$.lessons[0].attempts").value(2));

        call(post("/api/v1/course/lessons/" + lesson + "/attempts"), Map.of("answers", List.of("photos")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("answers"));
        assertThat(jdbc.queryForObject("select count(*) from crs_attempt", Integer.class)).isEqualTo(2);

        call(get("/api/v1/course/lessons/" + lesson + "/source"))
                .andExpect(jsonPath("$.exerciseText").value("Boy: to take [[photos|pictures]] and [[forgot]] it."));
    }

    @Test
    void theBestScoreKeepsTheTotalOfItsOwnHandIn() throws Exception {
        String course = addCourse("K", null);
        String lesson = addLesson(course, "B", "[[a]]");
        call(post("/api/v1/course/lessons/" + lesson + "/attempts"), Map.of("answers", List.of("a")));
        call(put("/api/v1/course/lessons/" + lesson), Map.of("title", "B", "exerciseText", "[[a]] [[b]] [[c]]"));
        call(post("/api/v1/course/lessons/" + lesson + "/attempts"), Map.of("answers", List.of("a", "b", "x")));
        detail(course).andExpect(jsonPath("$.lessons[0].bestScore").value(1))
                .andExpect(jsonPath("$.lessons[0].total").value(1))
                .andExpect(jsonPath("$.lessons[0].attempts").value(2))
                .andExpect(jsonPath("$.lessons[0].cups").value(3));
    }

    @Test
    void cupsFollowTheShareOfBlanksRight() {
        assertThat(CourseService.cups(1, 2)).isEqualTo(1);
        assertThat(CourseService.cups(4, 5)).isEqualTo(2);
        assertThat(CourseService.cups(5, 5)).isEqualTo(3);
        assertThat(CourseService.cups(1, 3)).isZero();
        assertThat(CourseService.cups(0, 0)).isZero();
    }

    @Test
    void aWorseHandInNeverTakesACupAway() throws Exception {
        String course = addCourse("K", null);
        String lesson = addLesson(course, "B", "[[a]] [[b]] [[c]] [[d]] [[e]]");
        hand(lesson, "a", "b", "c", "d", "x").andExpect(jsonPath("$.cups").value(2)).andExpect(jsonPath("$.bestCups").value(2))
                .andExpect(jsonPath("$.improved").value(true));
        hand(lesson, "a", "b", "c", "d", "x").andExpect(jsonPath("$.improved").value(false));
        hand(lesson, "a", "b", "c", "d", "e").andExpect(jsonPath("$.cups").value(3)).andExpect(jsonPath("$.bestCups").value(3));
        hand(lesson, "x", "x", "x", "x", "x").andExpect(jsonPath("$.cups").value(0)).andExpect(jsonPath("$.bestCups").value(3));
        detail(course).andExpect(jsonPath("$.lessons[0].cups").value(3))
                .andExpect(jsonPath("$.course.cups").value(3));
    }

    @Test
    void aLessonNotYetDoneHasNoCups() throws Exception {
        String course = addCourse("K", null);
        addLesson(course, "B", "[[a]]");
        detail(course).andExpect(jsonPath("$.lessons[0].cups").value(0))
                .andExpect(jsonPath("$.course.cups").value(0))
                .andExpect(jsonPath("$.course.doneLessons").value(0))
                .andExpect(jsonPath("$.course.gradedLessons").value(1));
    }

    @Test
    void courseProgressCountsOnlyLessonsWithAnExercise() throws Exception {
        String course = addCourse("K", "A1");
        String one = addLesson(course, "Một", "[[a]] [[b]]");
        String two = addLesson(course, "Hai", "[[a]]");
        addLesson(course, "Chỉ video", null);
        hand(one, "a", "b");
        hand(two, "x");
        call(get("/api/v1/course/courses")).andExpect(jsonPath("$[0].cups").value(3))
                .andExpect(jsonPath("$[0].doneLessons").value(1))
                .andExpect(jsonPath("$[0].gradedLessons").value(2))
                .andExpect(jsonPath("$[0].lessonCount").value(3));
    }

    @Test
    void aCourseWithoutExercisesHasNoProgressToShow() throws Exception {
        String course = addCourse("K", null);
        addLesson(course, "Chỉ video", null);
        call(get("/api/v1/course/courses")).andExpect(jsonPath("$[0].gradedLessons").value(0))
                .andExpect(jsonPath("$[0].doneLessons").value(0)).andExpect(jsonPath("$[0].cups").value(0));
    }

    @Test
    void deletingALessonTakesItsCupsOffTheCourse() throws Exception {
        String course = addCourse("K", null);
        String one = addLesson(course, "Một", "[[a]]");
        String two = addLesson(course, "Hai", "[[a]]");
        hand(one, "a");
        hand(two, "a");
        call(delete("/api/v1/course/lessons/" + one)).andExpect(status().isNoContent());
        detail(course).andExpect(jsonPath("$.course.cups").value(3)).andExpect(jsonPath("$.course.doneLessons").value(1))
                .andExpect(jsonPath("$.course.gradedLessons").value(1));
    }

    private ResultActions hand(String lesson, String... answers) throws Exception {
        return call(post("/api/v1/course/lessons/" + lesson + "/attempts"), Map.of("answers", List.of(answers)));
    }

    @Test
    void aLessonWithoutBlanksTakesNoHandIn() throws Exception {
        String lesson = addLesson(addCourse("K", null), "Chỉ video", null);
        call(get("/api/v1/course/lessons/" + lesson)).andExpect(jsonPath("$.blanks").value(0));
        call(post("/api/v1/course/lessons/" + lesson + "/attempts"), Map.of("answers", List.of()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void storesTheVideoAndReplacesIt() throws Exception {
        String lesson = addLesson(addCourse("K", null), "B", null);
        upload("/api/v1/course/lessons/" + lesson + "/video", "Bài một.mp4", MP4).andExpect(status().isOk())
                .andExpect(jsonPath("$.videoName").value("Bài một.mp4"))
                .andExpect(jsonPath("$.videoSize").value(MP4.length));
        assertThat(store.files).hasSize(1);
        String first = store.files.keySet().iterator().next();
        assertThat(store.types.get(first)).isEqualTo("video/mp4");
        call(get("/api/v1/course/lessons/" + lesson)).andExpect(jsonPath("$.videoUrl").value(
                "https://files.example/" + first + "?ttl=" + CourseFileService.LINK_TTL.toSeconds()));

        upload("/api/v1/course/lessons/" + lesson + "/video", "two.mp4", MP4).andExpect(status().isOk());
        assertThat(store.files).hasSize(1).doesNotContainKey(first);
    }

    @Test
    void refusesAFileThatIsNotAVideo() throws Exception {
        String lesson = addLesson(addCourse("K", null), "B", null);
        upload("/api/v1/course/lessons/" + lesson + "/video", "a.mp4", "hello world!".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("file"));
        upload("/api/v1/course/lessons/" + lesson + "/video", "a.mp4", new byte[0])
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("file"));
        assertThat(store.files).isEmpty();
    }

    @Test
    void keepsTheOldVideoWhenTheNewFileIsNotAVideo() throws Exception {
        String lesson = addLesson(addCourse("K", null), "B", null);
        upload("/api/v1/course/lessons/" + lesson + "/video", "one.mp4", MP4).andExpect(status().isOk());
        upload("/api/v1/course/lessons/" + lesson + "/video", "two.mp4", PNG).andExpect(status().isBadRequest());
        call(get("/api/v1/course/lessons/" + lesson + "/source")).andExpect(jsonPath("$.videoName").value("one.mp4"));
        assertThat(store.files).hasSize(1);
    }

    @Test
    void refusesAVideoOver500Mb() throws Exception {
        String lesson = addLesson(addCourse("K", null), "B", null);
        MockMultipartFile big = new MockMultipartFile("file", "big.mp4", "video/mp4", MP4) {
            @Override
            public long getSize() {
                return CourseFileService.MAX_VIDEO + 1;
            }
        };
        call(multipart(HttpMethod.PUT, "/api/v1/course/lessons/" + lesson + "/video").file(big))
                .andExpect(status().isPayloadTooLarge()).andExpect(jsonPath("$.field").value("file"));
        assertThat(store.files).isEmpty();
    }

    @Test
    void storesACoverAndShowsItsLink() throws Exception {
        String course = addCourse("K", null);
        upload("/api/v1/course/courses/" + course + "/cover", "cover.png", PNG).andExpect(status().isOk())
                .andExpect(jsonPath("$.coverUrl").value(org.hamcrest.Matchers.startsWith("https://files.example/courses/covers/")));
        upload("/api/v1/course/courses/" + course + "/cover", "cover.mp4", MP4)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("file"));
        assertThat(store.types.values()).containsExactly("image/png");
    }

    @Test
    void keepsTheOldVideoWhenTheStoreFails() throws Exception {
        String lesson = addLesson(addCourse("K", null), "B", null);
        upload("/api/v1/course/lessons/" + lesson + "/video", "one.mp4", MP4).andExpect(status().isOk());
        store.failPut = true;
        upload("/api/v1/course/lessons/" + lesson + "/video", "two.mp4", MP4).andExpect(status().isServiceUnavailable());
        call(get("/api/v1/course/lessons/" + lesson + "/source")).andExpect(jsonPath("$.videoName").value("one.mp4"));
    }

    @Test
    void answers503ToFilesWhenNotConfiguredButTheRestWorks() throws Exception {
        String course = addCourse("K", null);
        String lesson = addLesson(course, "B", "[[a]]");
        store.configured = false;
        upload("/api/v1/course/lessons/" + lesson + "/video", "a.mp4", MP4).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").exists());
        upload("/api/v1/course/courses/" + course + "/cover", "c.png", PNG).andExpect(status().isServiceUnavailable());
        call(get("/api/v1/course/courses")).andExpect(status().isOk());
        call(get("/api/v1/course/lessons/" + lesson)).andExpect(status().isOk());
        call(post("/api/v1/course/lessons/" + lesson + "/attempts"), Map.of("answers", List.of("a")))
                .andExpect(jsonPath("$.score").value(1));
    }

    @Test
    void deletingACourseRemovesItsLessonsHandInsAndFiles() throws Exception {
        String course = addCourse("K", null);
        String lesson = addLesson(course, "B", "[[a]]");
        upload("/api/v1/course/lessons/" + lesson + "/video", "a.mp4", MP4).andExpect(status().isOk());
        upload("/api/v1/course/courses/" + course + "/cover", "c.png", PNG).andExpect(status().isOk());
        call(post("/api/v1/course/lessons/" + lesson + "/attempts"), Map.of("answers", List.of("a")));
        assertThat(store.files).hasSize(2);

        call(delete("/api/v1/course/courses/" + course)).andExpect(status().isNoContent());
        call(get("/api/v1/course/courses")).andExpect(jsonPath("$.length()").value(0));
        call(get("/api/v1/course/lessons/" + lesson)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select count(*) from crs_attempt", Integer.class)).isZero();
        assertThat(store.files).isEmpty();
    }

    @Test
    void editsACourseAndALesson() throws Exception {
        String course = addCourse("K", null);
        call(put("/api/v1/course/courses/" + course), Map.of("title", "Khóa mới", "level", "  IELTS   Cơ bản "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.level").value("IELTS Cơ bản"));
        String lesson = addLesson(course, "B", null);
        call(put("/api/v1/course/lessons/" + lesson),
                Map.of("title", "Part 1", "exerciseTitle", "Fill in the blanks.", "exerciseText", "I [[am]]"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Part 1"));
        call(get("/api/v1/course/lessons/" + lesson)).andExpect(jsonPath("$.exerciseTitle").value("Fill in the blanks."))
                .andExpect(jsonPath("$.blanks").value(1));
    }

    private String addCourse(String title, String level) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("title", title);
        body.put("level", level);
        String res = call(post("/api/v1/course/courses"), body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(res, "$.id");
    }

    private String addLesson(String course, String title, String exercise) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("title", title);
        body.put("exerciseText", exercise);
        String res = call(post("/api/v1/course/courses/" + course + "/lessons"), body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(res, "$.id");
    }

    private ResultActions detail(String course) throws Exception {
        return call(get("/api/v1/course/courses/" + course)).andExpect(status().isOk());
    }

    private ResultActions upload(String path, String name, byte[] bytes) throws Exception {
        return call(multipart(HttpMethod.PUT, path).file(new MockMultipartFile("file", name, "application/octet-stream", bytes)));
    }

    private ResultActions call(MockHttpServletRequestBuilder req) throws Exception {
        return mvc.perform(req.header(HttpHeaders.AUTHORIZATION, bearer));
    }

    private ResultActions call(MockHttpServletRequestBuilder req, Object body) throws Exception {
        return call(req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)));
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
}
