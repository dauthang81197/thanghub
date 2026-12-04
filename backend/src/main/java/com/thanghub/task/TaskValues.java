package com.thanghub.task;

import com.fasterxml.jackson.databind.JsonNode;
import com.thanghub.core.web.ApiProblem;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Component;

/**
 * What tasks hold in the columns the owner added. A value reads as: text, link and number as a string, a
 * checked box as true, a date as {@link TaskService.When}, a single choice as its id, several as a list.
 * An empty cell is absent. Every method runs inside the caller's transaction.
 */
@Component
class TaskValues {
    private static final int MAX_TEXT = 5000;
    private static final int MAX_LINK = 2000;
    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,15}([.,]\\d{1,6})?");
    private static final Pattern LINK = Pattern.compile("(?i)https?://([^\\s/?#@]*@)?[^\\s/?#@:]+(:\\d*)?([/?#]\\S*)?");

    private final JdbcTemplate jdbc;
    private final TaskColumnService columns;

    TaskValues(JdbcTemplate jdbc, TaskColumnService columns) {
        this.jdbc = jdbc;
        this.columns = columns;
    }

    /** The filled cells of one task, or of every task when {@code taskId} is null. */
    Map<UUID, Map<UUID, Object>> read(UUID taskId) {
        Map<UUID, Map<UUID, Object>> all = new HashMap<>();
        String only = taskId == null ? "" : " where v.task_id = ?";
        Object[] args = taskId == null ? new Object[0] : new Object[] {taskId};
        jdbc.query("select v.*, c.kind from task_value v join task_column c on c.id = v.column_id" + only,
                (RowCallbackHandler) row -> cells(all, row).put(row.getObject("column_id", UUID.class), value(row)), args);
        jdbc.query("select v.*, c.kind from task_value_choice v join task_column c on c.id = v.column_id"
                + " join task_option o on o.id = v.option_id" + only + " order by o.position, o.id",
                (RowCallbackHandler) row -> choice(cells(all, row), row), args);
        return all;
    }

    private static Map<UUID, Object> cells(Map<UUID, Map<UUID, Object>> all, ResultSet row) throws SQLException {
        return all.computeIfAbsent(row.getObject("task_id", UUID.class), k -> new TreeMap<>());
    }

    private static Object value(ResultSet row) throws SQLException {
        return switch (row.getString("kind")) {
            case "number" -> row.getBigDecimal("number_value").stripTrailingZeros().toPlainString();
            case "checkbox" -> true;
            case "date" -> TaskService.when(row.getTimestamp("at_value").toInstant(), row.getBoolean("has_time"));
            default -> row.getString("text_value");
        };
    }

    @SuppressWarnings("unchecked")
    private static void choice(Map<UUID, Object> cells, ResultSet row) throws SQLException {
        UUID column = row.getObject("column_id", UUID.class);
        String option = row.getObject("option_id", UUID.class).toString();
        if (row.getString("kind").equals("select")) {
            cells.put(column, option);
        } else {
            ((List<String>) cells.computeIfAbsent(column, k -> new ArrayList<String>())).add(option);
        }
    }

    /** Writes only the cells named in {@code patch}, by column id; null or blank empties a cell. */
    void write(UUID taskId, JsonNode patch) {
        if (!patch.isObject()) {
            throw ApiProblem.badRequest("values", "Dữ liệu gửi lên không đúng dạng");
        }
        patch.properties().forEach(cell -> {
            TaskColumnService.Column column = columns.hold(TaskColumnService.parse(cell.getKey()));
            write(taskId, column, cell.getValue(), "values." + column.id());
        });
    }

    private void write(UUID taskId, TaskColumnService.Column column, JsonNode value, String field) {
        UUID id = column.id();
        switch (column.kind()) {
            case "text" -> put(taskId, id, TaskService.text(value, field, column.name(), MAX_TEXT, null), null, null, false);
            case "link" -> {
                String link = TaskService.text(value, field, column.name(), MAX_LINK, null);
                if (link != null && !LINK.matcher(link).matches()) {
                    throw ApiProblem.badRequest(field, "Link phải bắt đầu bằng http:// hoặc https://");
                }
                put(taskId, id, link, null, null, false);
            }
            case "number" -> put(taskId, id, null, number(value, field), null, false);
            case "checkbox" -> {
                if (!value.isNull() && !value.isBoolean()) {
                    throw ApiProblem.badRequest(field, "Ô đánh dấu chỉ nhận bật hoặc tắt");
                }
                clear(taskId, id);
                if (value.asBoolean(false)) {
                    jdbc.update("insert into task_value (task_id, column_id) values (?, ?)", taskId, id);
                }
            }
            case "date" -> {
                TaskService.Moment m = TaskService.moment(value, field);
                put(taskId, id, null, null, m.at() == null ? null : Timestamp.from(m.at()), m.hasTime());
            }
            default -> choose(taskId, column, value, field);
        }
    }

    private static BigDecimal number(JsonNode value, String field) {
        if (value.isNull() || (value.isTextual() && value.asText().isBlank())) {
            return null;
        }
        String typed = value.isNumber() ? value.decimalValue().toPlainString() : value.asText().strip();
        if (!(value.isTextual() || value.isNumber()) || !NUMBER.matcher(typed).matches()) {
            throw ApiProblem.badRequest(field, "Hãy nhập một số, tối đa 15 chữ số và 6 số lẻ");
        }
        return new BigDecimal(typed.replace(',', '.'));
    }

    /** Replaces the cell; all of the new content null leaves it empty. */
    private void put(UUID taskId, UUID columnId, String text, BigDecimal number, Timestamp at, boolean hasTime) {
        clear(taskId, columnId);
        if (text != null || number != null || at != null) {
            jdbc.update("insert into task_value (task_id, column_id, text_value, number_value, at_value, has_time)"
                    + " values (?, ?, ?, ?, ?, ?)", taskId, columnId, text, number, at, hasTime);
        }
    }

    private void clear(UUID taskId, UUID columnId) {
        jdbc.update("delete from task_value where task_id = ? and column_id = ?", taskId, columnId);
    }

    private void choose(UUID taskId, TaskColumnService.Column column, JsonNode value, String field) {
        boolean multiple = column.kind().equals("multi");
        if (multiple && !value.isNull() && !value.isArray()) {
            throw ApiProblem.badRequest(field, column.name() + " phải là một danh sách");
        }
        Set<UUID> chosen = new LinkedHashSet<>();
        for (JsonNode item : value.isArray() && multiple ? value : List.of(value)) {
            if (item.isNull() || (item.isTextual() && item.asText().isBlank())) {
                continue;
            }
            UUID option;
            try {
                option = UUID.fromString(item.asText());
            } catch (IllegalArgumentException e) {
                throw ApiProblem.badRequest(field, "Giá trị không hợp lệ");
            }
            if (jdbc.queryForList("select id from task_option where id = ? and column_id = ?", option, column.id()).isEmpty()) {
                throw ApiProblem.badRequest(field, "Giá trị không thuộc cột này");
            }
            chosen.add(option);
        }
        jdbc.update("delete from task_value_choice where task_id = ? and column_id = ?", taskId, column.id());
        chosen.forEach(option -> jdbc.update(
                "insert into task_value_choice (task_id, column_id, option_id) values (?, ?, ?)", taskId, column.id(), option));
    }
}
