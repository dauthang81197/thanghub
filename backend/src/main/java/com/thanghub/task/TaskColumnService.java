package com.thanghub.task;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The columns the owner adds to the task table, and which columns, built in or added, are hidden. */
@Service
class TaskColumnService {
    static final Set<String> KINDS = Set.of("text", "number", "select", "multi", "date", "checkbox", "link");
    /** Columns every task table has, by their key. The title is always shown, so it is not among them. */
    private static final Set<String> BUILT_IN = Set.of(
            "status", "tags", "start", "due", "priority", "type", "description", "effort", "project", "goal", "account", "fbPage");
    private static final List<String> BUILT_IN_NAMES = List.of(
            "Task name", "Status", "Tags", "Start date", "Due date", "Priority", "Task type", "Description", "Effort level", "Dự án", "Mục tiêu", "Tài khoản", "Page");
    private static final int MAX_NAME = 50;

    record Column(UUID id, String name, String kind, int position) {
        boolean choice() {
            return kind.equals("select") || kind.equals("multi");
        }
    }

    private static final RowMapper<Column> COLUMN = (row, i) ->
            new Column(row.getObject("id", UUID.class), row.getString("name"), row.getString("kind"), row.getInt("position"));

    private final JdbcTemplate jdbc;

    TaskColumnService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<Column> list() {
        return jdbc.query("select * from task_column order by position, id", COLUMN);
    }

    List<String> hidden() {
        return jdbc.queryForList("select column_key from task_hidden_column order by column_key", String.class);
    }

    List<UUID> defaultTags() {
        return jdbc.queryForList("select option_id from task_default_tag order by option_id", UUID.class);
    }

    /** Replaces the tags the page opens filtered by; only tags that still exist are accepted. */
    @Transactional
    List<UUID> setDefaultTags(List<UUID> ids) {
        if (ids == null) {
            throw ApiProblem.badRequest("tags", "Hãy chọn tag");
        }
        List<UUID> wanted = ids.stream().distinct().toList();
        for (UUID id : wanted) {
            // Held until the end, so a tag is not deleted between the check and the insert.
            if (jdbc.queryForList("select id from task_option where id = ? and property = 'tags' for key share", id).isEmpty()) {
                throw ApiProblem.badRequest("tags", "Tag này không còn nữa, hãy tải lại trang");
            }
        }
        jdbc.update("delete from task_default_tag");
        for (UUID id : wanted) {
            jdbc.update("insert into task_default_tag (option_id) values (?)", id);
        }
        return defaultTags();
    }

    Optional<Column> find(UUID id) {
        return jdbc.query("select * from task_column where id = ?", COLUMN, id).stream().findFirst();
    }

    /** The column, kept from being deleted until the running transaction ends. */
    Column hold(UUID id) {
        return jdbc.query("select * from task_column where id = ? for key share", COLUMN, id).stream()
                .findFirst()
                .orElseThrow(TaskColumnService::gone);
    }

    @Transactional
    Column add(String rawName, String kind) {
        String name = cleanName(rawName, null);
        if (kind == null || !KINDS.contains(kind)) {
            throw ApiProblem.badRequest("kind", "Không có kiểu cột này");
        }
        UUID id = UuidV7.next();
        try {
            jdbc.update("insert into task_column (id, name, kind, position)"
                    + " select ?, ?, ?, coalesce(max(position), 0) + 1 from task_column", id, name, kind);
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
        return find(id).orElseThrow();
    }

    @Transactional
    Column rename(UUID id, String rawName) {
        hold(id);
        String name = cleanName(rawName, id);
        try {
            if (jdbc.update("update task_column set name = ? where id = ?", name, id) == 0) {
                throw gone();
            }
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
        return find(id).orElseThrow(TaskColumnService::gone);
    }

    /** How many tasks hold something in the column. */
    @Transactional(readOnly = true)
    long usage(UUID id) {
        find(id).orElseThrow(TaskColumnService::gone);
        return jdbc.queryForObject("select count(*) from (select task_id from task_value where column_id = ?"
                + " union select task_id from task_value_choice where column_id = ?) used", Long.class, id, id);
    }

    /** The column with everything it holds, all of it or none of it. Tasks and other columns stay. */
    @Transactional
    void delete(UUID id) {
        if (jdbc.queryForList("select id from task_column where id = ? for update", id).isEmpty()) {
            throw gone();
        }
        // The choices go before the values they point at, which leave with the column.
        jdbc.update("delete from task_value_choice where column_id = ?", id);
        jdbc.update("delete from task_hidden_column where column_key = ?", id.toString());
        jdbc.update("delete from task_column where id = ?", id);
    }

    @Transactional
    void setHidden(String key, boolean hidden) {
        if (!BUILT_IN.contains(key)) {
            if (key.equals("title")) {
                throw ApiProblem.badRequest("column", "Cột Task name luôn hiện");
            }
            key = hold(parse(key)).id().toString(); // as it is written everywhere else
        }
        if (hidden) {
            jdbc.update("insert into task_hidden_column (column_key) values (?) on conflict do nothing", key);
        } else {
            jdbc.update("delete from task_hidden_column where column_key = ?", key);
        }
    }

    static UUID parse(String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw gone();
        }
    }

    private String cleanName(String raw, UUID self) {
        String name = raw == null ? "" : raw.replaceAll("(?U)\\s+", " ").strip();
        if (name.isEmpty()) {
            throw ApiProblem.badRequest("name", "Tên không được để trống");
        }
        if (name.length() > MAX_NAME) {
            throw ApiProblem.badRequest("name", "Tên tối đa " + MAX_NAME + " ký tự");
        }
        Stream<String> others = list().stream().filter(c -> !c.id().equals(self)).map(Column::name);
        if (Stream.concat(BUILT_IN_NAMES.stream(), others).anyMatch(name::equalsIgnoreCase)) {
            throw nameTaken(name);
        }
        return name;
    }

    private static RuntimeException nameTaken(String name) {
        return ApiProblem.badRequest("name", "Đã có cột tên \"" + name + "\"");
    }

    /** Named by its field so the page knows to read the columns again. */
    static RuntimeException gone() {
        return ApiProblem.conflict("column", "Cột này không còn nữa");
    }
}
