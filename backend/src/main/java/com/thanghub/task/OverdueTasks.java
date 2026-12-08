package com.thanghub.task;

import com.thanghub.core.common.Rollover;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Moves the due date of every unfinished task whose day is over (Vietnam time), keeping its time of day.
 * A task due earlier today is left alone: the owner has until midnight.
 */
@Component
class OverdueTasks {
    private static final Logger LOG = LoggerFactory.getLogger(OverdueTasks.class);
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private record Late(UUID id, Instant due) {}

    private final JdbcTemplate jdbc;
    private final Clock clock;

    OverdueTasks(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.rollover.scan-ms:300000}", initialDelayString = "${app.rollover.initial-ms:60000}")
    void roll() {
        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        Timestamp midnight = Timestamp.from(today.atStartOfDay(ZONE).toInstant());
        List<Late> late = jdbc.query(
                "select t.id, t.due_at from task_item t join task_option s on s.id = t.status_id"
                        + " where not s.done and t.due_at < ?",
                (rs, i) -> new Late(rs.getObject(1, UUID.class), rs.getTimestamp(2).toInstant()), midnight);
        int moved = 0;
        for (Late task : late) {
            LocalDate day = LocalDate.ofInstant(task.due(), ZONE);
            Instant next = task.due().plus(ChronoUnit.DAYS.between(day, Rollover.next(day, today)), ChronoUnit.DAYS);
            // only if the owner has not changed the date in the meantime
            moved += jdbc.update("update task_item set due_at = ? where id = ? and due_at = ?",
                    Timestamp.from(next), task.id(), Timestamp.from(task.due()));
        }
        if (moved > 0) {
            LOG.info("{} overdue tasks moved", moved);
        }
    }
}
