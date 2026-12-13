package com.thanghub.task;

import com.thanghub.core.agenda.DatedItems;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Every task that has a due date. */
@Component
class DatedTasks implements DatedItems {
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final JdbcTemplate jdbc;

    DatedTasks(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Item> dated() {
        return jdbc.query(
                "select t.id, t.title, t.description, t.due_at, t.due_has_time, s.done from task_item t"
                        + " join task_option s on s.id = t.status_id where t.due_at is not null",
                (rs, i) -> {
                    LocalDateTime due = LocalDateTime.ofInstant(rs.getTimestamp(4).toInstant(), ZONE);
                    return new Item(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), due.toLocalDate(),
                            rs.getBoolean(5) ? due.toLocalTime() : null, rs.getBoolean(6));
                });
    }
}
