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
    String parent;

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
    void makesAParentWithChildrenLessonsAndPartsInOrder() throws Exception {
        String top = id(call(post("/api/v1/course/courses"), Map.of("title", "IELTS", "level", "Cơ bản", "subjectId", subject()))
                .andExpect(status().isCreated()));
        String listening = addChild(top, "Nghe");
        addChild(top, "Đọc");
        String one = addLesson(listening, "Bài 1");
        String two = addLesson(listening, "Bài 2");
        String three = addLesson(listening, "Bài 3");
        String a = addPartTo(one, "Part 1", "[[a]]");
        String b = addPartTo(one, "Part 2", null);

        call(get("/api/v1/course/courses")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("IELTS")).andExpect(jsonPath("$[0].childCount").value(2))
                .andExpect(jsonPath("$[0].lessonCount").value(3)).andExpect(jsonPath("$[0].parentId").doesNotExist());
        detail(top).andExpect(jsonPath("$.children[*].title", org.hamcrest.Matchers.contains("Nghe", "Đọc")))
                .andExpect(jsonPath("$.lessons.length()").value(0)).andExpect(jsonPath("$.parent").doesNotExist());
        detail(listening).andExpect(jsonPath("$.parent.title").value("IELTS"))
                .andExpect(jsonPath("$.lessons[*].title", org.hamcrest.Matchers.contains("Bài 1", "Bài 2", "Bài 3")))
                .andExpect(jsonPath("$.lessons[0].parts[*].title", org.hamcrest.Matchers.contains("Part 1", "Part 2")))
                .andExpect(jsonPath("$.lessons[0].parts[0].blanks").value(1))
                .andExpect(jsonPath("$.lessons[0].parts[0].bestScore").doesNotExist())
                .andExpect(jsonPath("$.lessons[1].parts.length()").value(0));

        call(put("/api/v1/course/courses/" + listening + "/order"), Map.of("lessonIds", List.of(three, one, two)))
                .andExpect(status().isOk());
        detail(listening).andExpect(jsonPath("$.lessons[*].title", org.hamcrest.Matchers.contains("Bài 3", "Bài 1", "Bài 2")));
        call(put("/api/v1/course/lessons/" + one + "/order"), Map.of("partIds", List.of(b, a))).andExpect(status().isOk());
        detail(listening).andExpect(jsonPath("$.lessons[1].parts[*].title", org.hamcrest.Matchers.contains("Part 2", "Part 1")));

        call(delete("/api/v1/course/lessons/" + three)).andExpect(status().isNoContent());
        detail(listening).andExpect(jsonPath("$.lessons[*].position", org.hamcrest.Matchers.contains(1, 2)));
        call(delete("/api/v1/course/parts/" + b)).andExpect(status().isNoContent());
        detail(listening).andExpect(jsonPath("$.lessons[0].parts[*].position", org.hamcrest.Matchers.contains(1)));
    }

    @Test
    void holdsOnlyTwoLevelsOfCourses() throws Exception {
        String child = addCourse("K", null);
        call(post("/api/v1/course/courses"), Map.of("title", "Con của con", "parentId", child))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("parentId"));
        call(post("/api/v1/course/courses"), Map.of("title", "Mồ côi", "parentId", java.util.UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
        call(post("/api/v1/course/courses/" + parent + "/lessons"), Map.of("title", "Bài"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("courseId"));
        call(get("/api/v1/course/courses")).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void refusesAnOrderThatDoesNotNameEveryLessonOrPartOnce() throws Exception {
        String course = addCourse("K", null);
        String one = addLesson(course, "1");
        addLesson(course, "2");
        call(put("/api/v1/course/courses/" + course + "/order"), Map.of("lessonIds", List.of(one, one)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("lessonIds"));
        call(put("/api/v1/course/courses/" + course + "/order"), Map.of("lessonIds", List.of(java.util.UUID.randomUUID().toString(), one)))
                .andExpect(status().isBadRequest());
        String a = addPartTo(one, "a", null);
        addPartTo(one, "b", null);
        call(put("/api/v1/course/lessons/" + one + "/order"), Map.of("partIds", List.of(a)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("partIds"));
    }

    @Test
    void validatesCourseLessonAndPart() throws Exception {
        call(post("/api/v1/course/courses"), Map.of("title", " ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("title"));
        String course = addCourse("K", null);
        call(post("/api/v1/course/courses/" + course + "/lessons"), Map.of("title", " ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("title"));
        String lesson = addLesson(course, "B");
        call(post("/api/v1/course/lessons/" + lesson + "/parts"), Map.of("title", "P", "exerciseText", "x [[ y"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("exercise"));
        call(post("/api/v1/course/lessons/" + lesson + "/parts"), Map.of("title", "P", "exerciseText", "x [[]] y"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("exercise"));
        detail(course).andExpect(jsonPath("$.lessons[0].parts.length()").value(0));
    }

    @Test
    void addsManyLessonsAtOnceAfterTheOnesThereAreAndNoneWhenOneIsBad() throws Exception {
        String course = addCourse("K", null);
        addLesson(course, "Lesson 1");
        call(post("/api/v1/course/courses/" + course + "/lessons/bulk"), Map.of("titles", List.of("Danh từ", " Mind map 1 ", "Mini Test")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].position").value(2)).andExpect(jsonPath("$[2].title").value("Mini Test"));
        detail(course).andExpect(jsonPath("$.lessons.length()").value(4))
                .andExpect(jsonPath("$.lessons[2].title").value("Mind map 1")).andExpect(jsonPath("$.lessons[3].position").value(4));

        call(post("/api/v1/course/courses/" + course + "/lessons/bulk"), Map.of("titles", List.of("Ok", " ")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("titles"));
        call(post("/api/v1/course/courses/" + course + "/lessons/bulk"), Map.of("titles", List.of()))
                .andExpect(status().isBadRequest());
        call(post("/api/v1/course/courses/" + parent + "/lessons/bulk"), Map.of("titles", List.of("A")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("courseId"));
        detail(course).andExpect(jsonPath("$.lessons.length()").value(4));
    }

    @Test
    void attachesDriveDocumentsToALessonAndKeepsThemWithIt() throws Exception {
        String course = addCourse("K", null);
        String lesson = addLesson(course, "Bài");
        String link = "https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQr/view?usp=sharing";
        String doc = id(call(post("/api/v1/course/lessons/" + lesson + "/documents"), Map.of("title", "Slide", "driveUrl", link))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").value("https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQr/view")));
        call(post("/api/v1/course/lessons/" + lesson + "/documents"),
                Map.of("title", "Bài tập", "driveUrl", "https://docs.google.com/open?id=ZyXwVuTsRqPoNmLkJi")).andExpect(status().isCreated());
        detail(course).andExpect(jsonPath("$.lessons[0].documents.length()").value(2))
                .andExpect(jsonPath("$.lessons[0].documents[0].title").value("Slide"))
                .andExpect(jsonPath("$.lessons[0].documents[1].title").value("Bài tập"));

        call(put("/api/v1/course/documents/" + doc), Map.of("title", "Slide mới", "driveUrl", link)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Slide mới"));
        call(delete("/api/v1/course/documents/" + doc)).andExpect(status().isNoContent());
        call(delete("/api/v1/course/documents/" + doc)).andExpect(status().isNotFound());
        detail(course).andExpect(jsonPath("$.lessons[0].documents.length()").value(1));

        call(delete("/api/v1/course/lessons/" + lesson)).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from crs_lesson_file", Long.class)).isZero();
    }

    @Test
    void refusesADocumentWithoutATitleOrADriveLink() throws Exception {
        String lesson = addLesson(addCourse("K", null), "Bài");
        String url = "/api/v1/course/lessons/" + lesson + "/documents";
        call(post(url), Map.of("title", " ", "driveUrl", "https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQr/view"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("title"));
        call(post(url), Map.of("title", "T", "driveUrl", " ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("driveUrl"));
        call(post(url), Map.of("title", "T", "driveUrl", "https://example.com/a.pdf")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("driveUrl"));
        call(post("/api/v1/course/lessons/" + java.util.UUID.randomUUID() + "/documents"),
                Map.of("title", "T", "driveUrl", "https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQr/view")).andExpect(status().isNotFound());
    }

    @Test
    void aPartKnowsItsLessonAndCourse() throws Exception {
        String course = addCourse("K", null);
        String lesson = addLesson(course, "Bài");
        String part = addPartTo(lesson, "Part 1", "[[a]]");
        call(get("/api/v1/course/parts/" + part)).andExpect(jsonPath("$.lessonId").value(lesson))
                .andExpect(jsonPath("$.courseId").value(course));
        call(get("/api/v1/course/lessons/" + lesson)).andExpect(jsonPath("$.course.id").value(course))
                .andExpect(jsonPath("$.parent.id").value(parent)).andExpect(jsonPath("$.lesson.parts[0].id").value(part));
        call(put("/api/v1/course/lessons/" + lesson), Map.of("title", "Đổi tên")).andExpect(jsonPath("$.title").value("Đổi tên"));
    }

    @Test
    void progressAddsUpFromPartsToChildToParent() throws Exception {
        String top = id(call(post("/api/v1/course/courses"), Map.of("title", "IELTS", "subjectId", subject())).andExpect(status().isCreated()));
        String one = addChild(top, "Nghe");
        String two = addChild(top, "Đọc");
        String p1 = addPart(one, "A", "[[a]]");
        addPart(one, "B", "[[a]]");
        String p3 = addPart(two, "C", "[[a]] [[b]]");
        hand(p1, "a");
        hand(p3, "a", "b");
        detail(one).andExpect(jsonPath("$.course.cups").value(3)).andExpect(jsonPath("$.course.doneParts").value(1))
                .andExpect(jsonPath("$.course.gradedParts").value(2));
        detail(top).andExpect(jsonPath("$.course.cups").value(6)).andExpect(jsonPath("$.course.doneParts").value(2))
                .andExpect(jsonPath("$.course.gradedParts").value(3));
        call(get("/api/v1/course/courses")).andExpect(jsonPath("$[0].cups").value(6));
    }

    @Test
    void deletingALessonRemovesItsPartsAndVideos() throws Exception {
        String course = addCourse("K", null);
        String lesson = addLesson(course, "Bài");
        String part = addPartTo(lesson, "P", "[[a]]");
        upload("/api/v1/course/parts/" + part + "/video", "a.mp4", MP4).andExpect(status().isOk());
        hand(part, "a");
        call(delete("/api/v1/course/lessons/" + lesson)).andExpect(status().isNoContent());
        assertThat(store.files).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from crs_part", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from crs_attempt", Integer.class)).isZero();
    }

    @Test
    void deletingAParentRemovesItsChildrenAndTheirFiles() throws Exception {
        String child = addCourse("K", null);
        String part = addPart(child, "P", "[[a]]");
        upload("/api/v1/course/parts/" + part + "/video", "a.mp4", MP4).andExpect(status().isOk());
        upload("/api/v1/course/courses/" + child + "/cover", "c.png", PNG).andExpect(status().isOk());
        upload("/api/v1/course/courses/" + parent + "/cover", "c.png", PNG).andExpect(status().isOk());
        assertThat(store.files).hasSize(3);
        call(delete("/api/v1/course/courses/" + parent)).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from crs_course", Integer.class)).isZero();
        assertThat(store.files).isEmpty();
    }

    @Test
    void thePartHidesItsAnswersUntilHandedIn() throws Exception {
        String course = addCourse("K", null);
        String part = addPart(course, "Part 1", "Boy: to take [[photos|pictures]] and [[forgot]] it.");

        String body = call(get("/api/v1/course/parts/" + part)).andExpect(status().isOk())
                .andExpect(jsonPath("$.blanks").value(2))
                .andExpect(jsonPath("$.parts[1].blank").value(1))
                .andExpect(jsonPath("$.videoUrl").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("photos").doesNotContain("forgot");

        call(post("/api/v1/course/parts/" + part + "/attempts"), Map.of("answers", List.of(" Pictures ", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(1))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.results[0].correct").value(true))
                .andExpect(jsonPath("$.results[1].correct").value(false))
                .andExpect(jsonPath("$.results[1].answers[0]").value("forgot"));
        call(post("/api/v1/course/parts/" + part + "/attempts"), Map.of("answers", List.of("photos", "forgot")))
                .andExpect(jsonPath("$.score").value(2));

        detail(course).andExpect(jsonPath("$.lessons[0].parts[0].bestScore").value(2))
                .andExpect(jsonPath("$.lessons[0].parts[0].total").value(2))
                .andExpect(jsonPath("$.lessons[0].parts[0].attempts").value(2));

        call(post("/api/v1/course/parts/" + part + "/attempts"), Map.of("answers", List.of("photos")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("answers"));
        assertThat(jdbc.queryForObject("select count(*) from crs_attempt", Integer.class)).isEqualTo(2);

        call(get("/api/v1/course/parts/" + part + "/source"))
                .andExpect(jsonPath("$.exerciseText").value("Boy: to take [[photos|pictures]] and [[forgot]] it."));
    }

    @Test
    void theBestScoreKeepsTheTotalOfItsOwnHandIn() throws Exception {
        String course = addCourse("K", null);
        String part = addPart(course, "B", "[[a]]");
        call(post("/api/v1/course/parts/" + part + "/attempts"), Map.of("answers", List.of("a")));
        call(put("/api/v1/course/parts/" + part), Map.of("title", "B", "exerciseText", "[[a]] [[b]] [[c]]"));
        call(post("/api/v1/course/parts/" + part + "/attempts"), Map.of("answers", List.of("a", "b", "x")));
        detail(course).andExpect(jsonPath("$.lessons[0].parts[0].bestScore").value(1))
                .andExpect(jsonPath("$.lessons[0].parts[0].total").value(1))
                .andExpect(jsonPath("$.lessons[0].parts[0].attempts").value(2))
                .andExpect(jsonPath("$.lessons[0].parts[0].cups").value(3));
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
        String part = addPart(course, "B", "[[a]] [[b]] [[c]] [[d]] [[e]]");
        hand(part, "a", "b", "c", "d", "x").andExpect(jsonPath("$.cups").value(2)).andExpect(jsonPath("$.bestCups").value(2))
                .andExpect(jsonPath("$.improved").value(true));
        hand(part, "a", "b", "c", "d", "x").andExpect(jsonPath("$.improved").value(false));
        hand(part, "a", "b", "c", "d", "e").andExpect(jsonPath("$.cups").value(3)).andExpect(jsonPath("$.bestCups").value(3));
        hand(part, "x", "x", "x", "x", "x").andExpect(jsonPath("$.cups").value(0)).andExpect(jsonPath("$.bestCups").value(3));
        detail(course).andExpect(jsonPath("$.lessons[0].parts[0].cups").value(3))
                .andExpect(jsonPath("$.course.cups").value(3));
    }

    @Test
    void aPartNotYetDoneHasNoCups() throws Exception {
        String course = addCourse("K", null);
        addPart(course, "B", "[[a]]");
        detail(course).andExpect(jsonPath("$.lessons[0].parts[0].cups").value(0))
                .andExpect(jsonPath("$.course.cups").value(0))
                .andExpect(jsonPath("$.course.doneParts").value(0))
                .andExpect(jsonPath("$.course.gradedParts").value(1));
    }

    @Test
    void courseProgressCountsOnlyPartsWithAnExercise() throws Exception {
        String course = addCourse("K", "A1");
        String one = addPart(course, "Một", "[[a]] [[b]]");
        String two = addPart(course, "Hai", "[[a]]");
        addPart(course, "Chỉ video", null);
        hand(one, "a", "b");
        hand(two, "x");
        call(get("/api/v1/course/courses")).andExpect(jsonPath("$[0].cups").value(3))
                .andExpect(jsonPath("$[0].doneParts").value(1))
                .andExpect(jsonPath("$[0].gradedParts").value(2))
                .andExpect(jsonPath("$[0].lessonCount").value(3));
    }

    @Test
    void aCourseWithoutExercisesHasNoProgressToShow() throws Exception {
        String course = addCourse("K", null);
        addPart(course, "Chỉ video", null);
        call(get("/api/v1/course/courses")).andExpect(jsonPath("$[0].gradedParts").value(0))
                .andExpect(jsonPath("$[0].doneParts").value(0)).andExpect(jsonPath("$[0].cups").value(0));
    }

    @Test
    void deletingAPartTakesItsCupsOffTheCourse() throws Exception {
        String course = addCourse("K", null);
        String one = addPart(course, "Một", "[[a]]");
        String two = addPart(course, "Hai", "[[a]]");
        hand(one, "a");
        hand(two, "a");
        call(delete("/api/v1/course/parts/" + one)).andExpect(status().isNoContent());
        detail(course).andExpect(jsonPath("$.course.cups").value(3)).andExpect(jsonPath("$.course.doneParts").value(1))
                .andExpect(jsonPath("$.course.gradedParts").value(1));
    }

    private ResultActions hand(String part, String... answers) throws Exception {
        return call(post("/api/v1/course/parts/" + part + "/attempts"), Map.of("answers", List.of(answers)));
    }

    @Test
    void aPartWithoutBlanksTakesNoHandIn() throws Exception {
        String part = addPart(addCourse("K", null), "Chỉ video", null);
        call(get("/api/v1/course/parts/" + part)).andExpect(jsonPath("$.blanks").value(0));
        call(post("/api/v1/course/parts/" + part + "/attempts"), Map.of("answers", List.of()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void storesTheVideoAndReplacesIt() throws Exception {
        String part = addPart(addCourse("K", null), "B", null);
        upload("/api/v1/course/parts/" + part + "/video", "Bài một.mp4", MP4).andExpect(status().isOk())
                .andExpect(jsonPath("$.videoName").value("Bài một.mp4"))
                .andExpect(jsonPath("$.videoSize").value(MP4.length));
        assertThat(store.files).hasSize(1);
        String first = store.files.keySet().iterator().next();
        assertThat(store.types.get(first)).isEqualTo("video/mp4");
        call(get("/api/v1/course/parts/" + part)).andExpect(jsonPath("$.videoUrl").value(
                "https://files.example/" + first + "?ttl=" + CourseFileService.LINK_TTL.toSeconds()));

        upload("/api/v1/course/parts/" + part + "/video", "two.mp4", MP4).andExpect(status().isOk());
        assertThat(store.files).hasSize(1).doesNotContainKey(first);
    }

    @Test
    void refusesAFileThatIsNotAVideo() throws Exception {
        String part = addPart(addCourse("K", null), "B", null);
        upload("/api/v1/course/parts/" + part + "/video", "a.mp4", "hello world!".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("file"));
        upload("/api/v1/course/parts/" + part + "/video", "a.mp4", new byte[0])
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("file"));
        assertThat(store.files).isEmpty();
    }

    @Test
    void keepsTheOldVideoWhenTheNewFileIsNotAVideo() throws Exception {
        String part = addPart(addCourse("K", null), "B", null);
        upload("/api/v1/course/parts/" + part + "/video", "one.mp4", MP4).andExpect(status().isOk());
        upload("/api/v1/course/parts/" + part + "/video", "two.mp4", PNG).andExpect(status().isBadRequest());
        call(get("/api/v1/course/parts/" + part + "/source")).andExpect(jsonPath("$.videoName").value("one.mp4"));
        assertThat(store.files).hasSize(1);
    }

    @Test
    void refusesAVideoOver500Mb() throws Exception {
        String part = addPart(addCourse("K", null), "B", null);
        MockMultipartFile big = new MockMultipartFile("file", "big.mp4", "video/mp4", MP4) {
            @Override
            public long getSize() {
                return CourseFileService.MAX_VIDEO + 1;
            }
        };
        call(multipart(HttpMethod.PUT, "/api/v1/course/parts/" + part + "/video").file(big))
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
        String part = addPart(addCourse("K", null), "B", null);
        upload("/api/v1/course/parts/" + part + "/video", "one.mp4", MP4).andExpect(status().isOk());
        store.failPut = true;
        upload("/api/v1/course/parts/" + part + "/video", "two.mp4", MP4).andExpect(status().isServiceUnavailable());
        call(get("/api/v1/course/parts/" + part + "/source")).andExpect(jsonPath("$.videoName").value("one.mp4"));
    }

    @Test
    void answers503ToFilesWhenNotConfiguredButTheRestWorks() throws Exception {
        String course = addCourse("K", null);
        String part = addPart(course, "B", "[[a]]");
        store.configured = false;
        upload("/api/v1/course/parts/" + part + "/video", "a.mp4", MP4).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").exists());
        upload("/api/v1/course/courses/" + course + "/cover", "c.png", PNG).andExpect(status().isServiceUnavailable());
        call(get("/api/v1/course/courses")).andExpect(status().isOk());
        call(get("/api/v1/course/parts/" + part)).andExpect(status().isOk());
        call(post("/api/v1/course/parts/" + part + "/attempts"), Map.of("answers", List.of("a")))
                .andExpect(jsonPath("$.score").value(1));
    }

    @Test
    void deletingACourseRemovesItsLessonsPartsHandInsAndFiles() throws Exception {
        String course = addCourse("K", null);
        String part = addPart(course, "B", "[[a]]");
        upload("/api/v1/course/parts/" + part + "/video", "a.mp4", MP4).andExpect(status().isOk());
        upload("/api/v1/course/courses/" + course + "/cover", "c.png", PNG).andExpect(status().isOk());
        call(post("/api/v1/course/parts/" + part + "/attempts"), Map.of("answers", List.of("a")));
        assertThat(store.files).hasSize(2);

        call(delete("/api/v1/course/courses/" + parent)).andExpect(status().isNoContent());
        call(get("/api/v1/course/courses")).andExpect(jsonPath("$.length()").value(0));
        call(get("/api/v1/course/parts/" + part)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select count(*) from crs_attempt", Integer.class)).isZero();
        assertThat(store.files).isEmpty();
    }

    @Test
    void editsACourseAndAPart() throws Exception {
        String course = addCourse("K", null);
        call(put("/api/v1/course/courses/" + course), Map.of("title", "Khóa mới", "level", "  IELTS   Cơ bản "))
                .andExpect(status().isOk()).andExpect(jsonPath("$.level").value("IELTS Cơ bản"));
        String part = addPart(course, "B", null);
        call(put("/api/v1/course/parts/" + part),
                Map.of("title", "Part 1", "exerciseTitle", "Fill in the blanks.", "exerciseText", "I [[am]]"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Part 1"));
        call(get("/api/v1/course/parts/" + part)).andExpect(jsonPath("$.exerciseTitle").value("Fill in the blanks."))
                .andExpect(jsonPath("$.blanks").value(1));
    }

    @Test
    void playsAPartFromGoogleDrive() throws Exception {
        String part = addPart(addCourse("K", null), "B", null);
        call(put("/api/v1/course/parts/" + part), Map.of("title", "B",
                "driveUrl", "https://drive.google.com/file/d/1AbCdEfGhIjKlMn/view?usp=sharing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.driveUrl").value("https://drive.google.com/file/d/1AbCdEfGhIjKlMn/view"));
        call(get("/api/v1/course/parts/" + part))
                .andExpect(jsonPath("$.driveEmbedUrl").value("https://drive.google.com/file/d/1AbCdEfGhIjKlMn/preview"));
        call(put("/api/v1/course/parts/" + part), Map.of("title", "B", "driveUrl", "https://drive.google.com/open?id=1AbCdEfGhIjKlMn"))
                .andExpect(status().isOk());
        call(put("/api/v1/course/parts/" + part), Map.of("title", "B", "driveUrl", "https://evil.example/file/d/1AbCdEfGhIjKlMn/view"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("driveUrl"));
        call(put("/api/v1/course/parts/" + part), Map.of("title", "B", "driveUrl", " "))
                .andExpect(status().isOk());
        call(get("/api/v1/course/parts/" + part)).andExpect(jsonPath("$.driveEmbedUrl").doesNotExist());
    }

    @Test
    void addsManyPartsAtOnceAfterTheOnesThereAreAndNoneWhenOneIsBad() throws Exception {
        String course = addCourse("K", null);
        String lesson = addLesson(course, "Bài");
        addPartTo(lesson, "Part 1", null);
        String url = "/api/v1/course/lessons/" + lesson + "/parts/bulk";
        call(post(url), Map.of("titles", List.of("Nghe", " Đọc ", "Viết")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].position").value(2)).andExpect(jsonPath("$[1].title").value("Đọc"));
        detail(course).andExpect(jsonPath("$.lessons[0].parts.length()").value(4))
                .andExpect(jsonPath("$.lessons[0].parts[3].title").value("Viết"));

        call(post(url), Map.of("titles", List.of("Ok", " "))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("titles"));
        call(post(url), Map.of("titles", List.of())).andExpect(status().isBadRequest());
        call(post("/api/v1/course/lessons/" + java.util.UUID.randomUUID() + "/parts/bulk"), Map.of("titles", List.of("A")))
                .andExpect(status().isNotFound());
        detail(course).andExpect(jsonPath("$.lessons[0].parts.length()").value(4));
    }

    @Test
    void aPartCanHoldOnlyAPdfOrAVideoAndAPdf() throws Exception {
        String course = addCourse("K", null);
        String lesson = addLesson(course, "Bài");
        String pdf = "https://drive.google.com/file/d/PdfPdfPdf12345/view?usp=sharing";
        String only = id(call(post("/api/v1/course/lessons/" + lesson + "/parts"), Map.of("title", "Tài liệu", "pdfUrl", pdf))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pdfUrl").value("https://drive.google.com/file/d/PdfPdfPdf12345/view")));
        String both = id(call(post("/api/v1/course/lessons/" + lesson + "/parts"), Map.of("title", "Cả hai", "pdfUrl", pdf,
                "driveUrl", "https://drive.google.com/file/d/1AbCdEfGhIjKlMn/view")).andExpect(status().isCreated()));

        call(get("/api/v1/course/parts/" + only)).andExpect(jsonPath("$.pdfEmbedUrl").value("https://drive.google.com/file/d/PdfPdfPdf12345/preview"))
                .andExpect(jsonPath("$.pdfUrl").value("https://drive.google.com/file/d/PdfPdfPdf12345/view"))
                .andExpect(jsonPath("$.driveEmbedUrl").doesNotExist());
        call(get("/api/v1/course/parts/" + both)).andExpect(jsonPath("$.pdfEmbedUrl").exists()).andExpect(jsonPath("$.driveEmbedUrl").exists());
        detail(course).andExpect(jsonPath("$.lessons[0].parts[0].hasPdf").value(true))
                .andExpect(jsonPath("$.lessons[0].parts[0].hasVideo").value(false))
                .andExpect(jsonPath("$.lessons[0].parts[1].hasVideo").value(true));

        call(put("/api/v1/course/parts/" + only), Map.of("title", "Tài liệu", "pdfUrl", "")).andExpect(status().isOk());
        call(get("/api/v1/course/parts/" + only)).andExpect(jsonPath("$.pdfEmbedUrl").doesNotExist());
        call(put("/api/v1/course/parts/" + only), Map.of("title", "Tài liệu", "pdfUrl", "https://example.com/a.pdf"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("pdfUrl"));
    }

    /** The subject the migration made for the courses that were there before. */
    private String subject() throws Exception {
        return com.jayway.jsonpath.JsonPath.read(call(get("/api/v1/course/subjects")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$[0].id");
    }

    @Test
    void groupsParentCoursesBySubjectAndKeepsASubjectThatHasCourses() throws Exception {
        call(get("/api/v1/course/subjects")).andExpect(jsonPath("$[0].name").value("Tiếng Anh TOEIC"));
        String math = id(call(post("/api/v1/course/subjects"), Map.of("name", "  Toán   cao cấp "))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Toán cao cấp")));
        call(post("/api/v1/course/subjects"), Map.of("name", "toán CAO cấp")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.field").value("name"));
        call(post("/api/v1/course/subjects"), Map.of("name", " ")).andExpect(status().isBadRequest());

        // a parent must name an existing subject; a child takes its parent's
        call(post("/api/v1/course/courses"), Map.of("title", "Giải tích")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("subjectId"));
        call(post("/api/v1/course/courses"), Map.of("title", "Giải tích", "subjectId", java.util.UUID.randomUUID().toString()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("subjectId"));
        String calculus = id(call(post("/api/v1/course/courses"), Map.of("title", "Giải tích", "subjectId", math))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.subjectId").value(math)));
        String child = addChild(calculus, "Đạo hàm");
        call(get("/api/v1/course/courses/" + child)).andExpect(jsonPath("$.course.subjectId").doesNotExist());
        call(get("/api/v1/course/subjects")).andExpect(jsonPath("$[1].courseCount").value(1));

        // renaming, then moving the course to the first subject
        call(put("/api/v1/course/subjects/" + math), Map.of("name", "Toán")).andExpect(jsonPath("$.name").value("Toán"));
        call(delete("/api/v1/course/subjects/" + math)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.field").value("subject"));
        call(put("/api/v1/course/courses/" + calculus), Map.of("title", "Giải tích", "subjectId", subject()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.subjectId").value(subject()));
        call(put("/api/v1/course/courses/" + calculus), Map.of("title", "Giải tích")).andExpect(status().isBadRequest());
        call(delete("/api/v1/course/subjects/" + math)).andExpect(status().isNoContent());
        call(delete("/api/v1/course/subjects/" + math)).andExpect(status().isNotFound());
    }

    /** A parent course holding one child; the child's id comes back, the parent's is {@link #parent}. */
    private String addCourse(String title, String level) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("title", title);
        body.put("level", level);
        body.put("subjectId", subject());
        parent = id(call(post("/api/v1/course/courses"), body).andExpect(status().isCreated()));
        return addChild(parent, title);
    }

    private String addChild(String parentId, String title) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("title", title);
        body.put("parentId", parentId);
        return id(call(post("/api/v1/course/courses"), body).andExpect(status().isCreated()));
    }

    private String addLesson(String course, String title) throws Exception {
        return id(call(post("/api/v1/course/courses/" + course + "/lessons"), Map.of("title", title))
                .andExpect(status().isCreated()));
    }

    private String addPartTo(String lesson, String title, String exercise) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("title", title);
        body.put("exerciseText", exercise);
        return id(call(post("/api/v1/course/lessons/" + lesson + "/parts"), body).andExpect(status().isCreated()));
    }

    /** A lesson of its own with one part, in the course; the part's id comes back. */
    private String addPart(String course, String title, String exercise) throws Exception {
        return addPartTo(addLesson(course, title), title, exercise);
    }

    private static String id(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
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
