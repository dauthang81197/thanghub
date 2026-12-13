package com.thanghub.task;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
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

@Testcontainers
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173"
})
class OverdueTasksIntegrationTest {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String NOT_STARTED = "019b0000-0000-7000-8000-000000000001";
    private static final String DONE = "019b0000-0000-7000-8000-000000000003";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired OverdueTasks overdue;
    @Autowired JdbcTemplate jdbc;

    private final LocalDate today = LocalDate.now(ZONE);

    @BeforeEach
    void clean() {
        jdbc.update("delete from task_item");
    }

    private UUID task(String status, LocalDate day, LocalTime time) {
        UUID id = UUID.randomUUID();
        Timestamp due = day == null ? null : Timestamp.from(day.atTime(time).atZone(ZONE).toInstant());
        jdbc.update("insert into task_item (id, title, status_id, due_at, due_has_time, created_at) values (?, 't', ?::uuid, ?, ?, now())",
                id, status, due, !LocalTime.MIDNIGHT.equals(time));
        return id;
    }

    private Instant due(UUID id) {
        Timestamp at = jdbc.queryForObject("select due_at from task_item where id = ?", Timestamp.class, id);
        return at == null ? null : at.toInstant();
    }

    private static Instant at(LocalDate day, LocalTime time) {
        return day.atTime(time).atZone(ZONE).toInstant();
    }

    @Test
    void anUnfinishedTaskWhoseDayIsOverMovesTwoDaysOnAtTheSameTime() {
        LocalTime ten = LocalTime.of(22, 0);
        UUID yesterday = task(NOT_STARTED, today.minusDays(1), ten);
        UUID lastWeek = task(NOT_STARTED, today.minusDays(7), LocalTime.MIDNIGHT);

        overdue.roll();
        overdue.roll();

        assertThat(due(yesterday)).isEqualTo(at(today.plusDays(1), ten));
        assertThat(due(lastWeek)).isEqualTo(at(today.plusDays(1), LocalTime.MIDNIGHT));
    }

    @Test
    void aFinishedTaskATaskDueTodayAndOneWithNoDateStayAsTheyAre() {
        UUID done = task(DONE, today.minusDays(1), LocalTime.NOON);
        UUID now = task(NOT_STARTED, today, LocalTime.of(0, 1));
        UUID none = task(NOT_STARTED, null, LocalTime.MIDNIGHT);

        overdue.roll();

        assertThat(due(done)).isEqualTo(at(today.minusDays(1), LocalTime.NOON));
        assertThat(due(now)).isEqualTo(at(today, LocalTime.of(0, 1)));
        assertThat(due(none)).isNull();
    }
}
