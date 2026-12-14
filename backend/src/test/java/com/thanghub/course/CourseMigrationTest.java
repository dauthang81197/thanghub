package com.thanghub.course;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Courses made before the tree of parent course, child course, lesson and part survive the move, hand-ins included. */
@Testcontainers
class CourseMigrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    private static final String K1 = "00000000-0000-0000-0000-0000000000a1";
    private static final String K2 = "00000000-0000-0000-0000-0000000000a2";
    private static final String L1 = "00000000-0000-0000-0000-0000000000b1";
    private static final String L2 = "00000000-0000-0000-0000-0000000000b2";
    private static final String L3 = "00000000-0000-0000-0000-0000000000b3";

    @Test
    void oldCoursesBecomeParentsWithOneChildAndOldLessonsBecomeLessonsWithOnePart() {
        var source = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        Flyway.configure().dataSource(source).target("35").load().migrate();
        var jdbc = new JdbcTemplate(source);
        jdbc.execute("insert into crs_course (id, title, level, description, cover_key, created_at) values "
                + "('" + K1 + "', 'Nghe chép', 'IELTS', 'Mô tả', 'courses/covers/a.png', now()), "
                + "('" + K2 + "', 'Đọc', null, null, null, now())");
        jdbc.execute("insert into crs_lesson (id, course_id, position, title, video_key, video_name, video_size, "
                + "exercise_title, exercise_text, created_at) values "
                + "('" + L1 + "', '" + K1 + "', 1, 'Bài 1', 'courses/videos/a.mp4', 'a.mp4', 10, 'Fill', 'I [[am]]', now()), "
                + "('" + L2 + "', '" + K1 + "', 2, 'Bài 2', null, null, null, null, null, now()), "
                + "('" + L3 + "', '" + K2 + "', 1, 'Bài 3', null, null, null, null, 'x [[y]]', now())");
        jdbc.execute("insert into crs_attempt (id, lesson_id, score, total, answers, created_at) values "
                + "(gen_random_uuid(), '" + L1 + "', 1, 1, '[\"am\"]', now())");

        Flyway.configure().dataSource(source).load().migrate();

        // Each old course stays as a parent with its own id and cover, and gets one child of the same name.
        assertThat(jdbc.queryForList("select id::text from crs_course where parent_id is null order by title"))
                .extracting(m -> m.get("id")).containsExactlyInAnyOrder(K1, K2);
        Map<String, Object> parent = jdbc.queryForMap("select title, level, description, cover_key from crs_course where id = '" + K1 + "'");
        assertThat(parent).containsEntry("title", "Nghe chép").containsEntry("level", "IELTS")
                .containsEntry("cover_key", "courses/covers/a.png");
        assertThat(jdbc.queryForObject("select count(*) from crs_course where parent_id = '" + K1 + "' and title = 'Nghe chép'", Integer.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from crs_course where parent_id = '" + K2 + "' and title = 'Đọc'", Integer.class))
                .isEqualTo(1);

        // Every old parent course goes into the one subject "Tiếng Anh TOEIC"; a child has none of its own.
        assertThat(jdbc.queryForObject("select count(*) from crs_subject", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from crs_course c join crs_subject s on s.id = c.subject_id "
                + "where c.parent_id is null and s.name = 'Tiếng Anh TOEIC'", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from crs_course where parent_id is not null and subject_id is not null",
                Integer.class)).isZero();

        // Each old lesson is a lesson of the child, in the same order, holding one part with the old id.
        List<String> lessons = jdbc.queryForList("select l.title from crs_lesson l join crs_course c on c.id = l.course_id "
                + "where c.parent_id = '" + K1 + "' order by l.position", String.class);
        assertThat(lessons).containsExactly("Bài 1", "Bài 2");
        Map<String, Object> part = jdbc.queryForMap("select title, position, video_key, video_name, exercise_text, lesson_id::text as lesson "
                + "from crs_part where id = '" + L1 + "'");
        assertThat(part).containsEntry("title", "Bài 1").containsEntry("position", 1)
                .containsEntry("video_key", "courses/videos/a.mp4").containsEntry("exercise_text", "I [[am]]");
        assertThat(jdbc.queryForObject("select title from crs_lesson where id = '" + part.get("lesson") + "'", String.class))
                .isEqualTo("Bài 1");
        assertThat(jdbc.queryForObject("select count(*) from crs_part", Integer.class)).isEqualTo(3);

        // Hand-ins still point at the part, and go with it.
        assertThat(jdbc.queryForObject("select count(*) from crs_attempt where part_id = '" + L1 + "'", Integer.class)).isEqualTo(1);
        jdbc.update("delete from crs_course where id = '" + K1 + "'");
        assertThat(jdbc.queryForObject("select count(*) from crs_attempt", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from crs_part", Integer.class)).isEqualTo(1);
    }
}
