package com.thanghub.english;

import static org.assertj.core.api.Assertions.assertThat;

import com.thanghub.core.study.StudyEvents;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** A review session that was missed moves two days on, with its calendar event. */
@Testcontainers
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class EnglishRolloverIntegrationTest {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired EnglishScheduler scheduler;
    @Autowired StudyEvents events;
    @Autowired JdbcTemplate jdbc;

    private final LocalDate today = LocalDate.now(ZONE);
    private final LocalDate yesterday = today.minusDays(1);
    private final LocalDate target = today.plusDays(1);
    private UUID note;
    private int position;

    @BeforeEach
    void clean() {
        for (String table : new String[] {"eng_note", "eng_session", "cal_event", "core_reminder"}) {
            jdbc.update("delete from " + table);
        }
        note = UUID.randomUUID();
        jdbc.update("insert into eng_note (id, body, status) values (?, 'x', 'done')", note);
        position = 0;
    }

    private UUID session(LocalDate day, UUID event) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into eng_session (id, day, starts_at, event_id, created_at) values (?, ?, ?, ?, now())", id,
                Date.valueOf(day), Timestamp.from(day.atTime(22, 0).atZone(ZONE).toInstant()), event);
        return id;
    }

    private UUID lesson(UUID session, boolean passed) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into eng_lesson (id, note_id, position, topic, status, session_id, passed_at)"
                + " values (?, ?, ?, 'chủ đề', 'ready', ?, case when ? then now() end)", id, note, position++, session, passed);
        return id;
    }

    private LocalDate dayOf(UUID lesson) {
        return jdbc.queryForObject("select s.day from eng_lesson l join eng_session s on s.id = l.session_id where l.id = ?",
                Date.class, lesson).toLocalDate();
    }

    private LocalDate eventDay(UUID event) {
        return jdbc.queryForObject("select starts_at from cal_event where id = ?", Timestamp.class, event)
                .toInstant().atZone(ZONE).toLocalDate();
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    @Test
    void aSessionWithNothingPassedMovesWithItsEvent() {
        UUID event = events.create("Ôn tiếng Anh (1 bài)", yesterday, LocalTime.of(22, 0), "- chủ đề");
        UUID open = lesson(session(yesterday, event), false);

        scheduler.rollOver();
        scheduler.rollOver();

        assertThat(dayOf(open)).isEqualTo(target);
        assertThat(eventDay(event)).isEqualTo(target);
        assertThat(count("eng_session")).isEqualTo(1);
        assertThat(count("cal_event")).isEqualTo(1);
    }

    @Test
    void onlyTheLessonsNotPassedLeaveAndJoinTheSessionAlreadyThere() {
        UUID missed = session(yesterday, null);
        UUID passed = lesson(missed, true);
        UUID open = lesson(missed, false);
        UUID already = lesson(session(target, null), false);

        scheduler.rollOver();

        assertThat(dayOf(passed)).isEqualTo(yesterday);
        assertThat(dayOf(open)).isEqualTo(target);
        assertThat(dayOf(already)).isEqualTo(target);
        assertThat(jdbc.queryForObject("select title from cal_event", String.class)).isEqualTo("Ôn tiếng Anh (2 bài)");
    }

    @Test
    void aFinishedSessionAndAnEventTheOwnerDeletedAreLeftAlone() {
        UUID done = lesson(session(yesterday, null), true);
        UUID future = lesson(session(target.plusDays(3), UUID.randomUUID()), false);

        scheduler.rollOver();

        assertThat(dayOf(done)).isEqualTo(yesterday);
        assertThat(dayOf(future)).isEqualTo(target.plusDays(3));
        assertThat(count("cal_event")).isZero();
    }
}
