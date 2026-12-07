package com.thanghub.task;

import com.fasterxml.jackson.databind.JsonNode;
import com.thanghub.core.common.UuidV7;
import com.thanghub.core.study.StudyLocks;
import com.thanghub.core.web.ApiProblem;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class TaskOptionService {
    private static final int MAX_NAME = 50;
    private static final String STATUS = "status";
    private static final String TAGS = "tags";
    /** Asks for the cells that held a deleted value to be left empty. */
    private static final String NONE = "none";
    /** The choice columns, each with where a task keeps its value. Tags have a table of their own. */
    private static final Map<String, String> COLUMNS = Map.of(
            STATUS, "status_id", "priority", "priority_id", "effort", "effort_id", "type", "type_id", TAGS, "option_id");
    private static final List<String> COLORS = List.of("purple", "blue", "green", "amber", "pink", "gray");

    private static final String LOCKED_MOVE =
            "Có task ôn tiếng Anh chưa đạt trắc nghiệm 8/10 trong trạng thái này, nên chưa thể coi trạng thái này là xong";

    record Added(TaskOption option, boolean created) {}

    private final TaskOptionRepository options;
    private final JdbcTemplate jdbc;
    private final TaskColumnService columns;
    private final StudyLocks locks;

    TaskOptionService(TaskOptionRepository options, JdbcTemplate jdbc, TaskColumnService columns, StudyLocks locks) {
        this.columns = columns;
        this.locks = locks;
        this.options = options;
        this.jdbc = jdbc;
    }

    List<TaskOption> list() {
        return options.findAllByOrderByPropertyAscPositionAscIdAsc();
    }

    /**
     * The value of that name, created when the column has none. Not transactional on purpose: when two
     * requests add the same name, the loser's insert fails alone and it can read the winner's row.
     */
    Added add(String asked, String rawName) {
        String property = asked;
        if (property == null || (!COLUMNS.containsKey(property) && property.length() != 36)) {
            throw ApiProblem.badRequest("property", "Không có cột chọn này");
        }
        if (!COLUMNS.containsKey(property)) {
            property = TaskColumnService.parse(property).toString(); // as it is written everywhere else
            requireChoiceColumn(property);
        }
        String name = cleanName(rawName);
        var existing = options.findFirstByPropertyAndNameIgnoreCase(property, name);
        if (existing.isPresent()) {
            return new Added(existing.get(), false);
        }
        List<TaskOption> siblings = options.findByPropertyOrderByPositionAscIdAsc(property);
        int position = siblings.isEmpty() ? 1 : siblings.getLast().getPosition() + 1;
        try {
            return new Added(options.saveAndFlush(new TaskOption(
                    UuidV7.next(), property, name, COLORS.get(siblings.size() % COLORS.size()), position)), true);
        } catch (DataIntegrityViolationException e) {
            var winner = options.findFirstByPropertyAndNameIgnoreCase(property, name);
            if (winner.isEmpty() && !COLUMNS.containsKey(property)) {
                requireChoiceColumn(property); // it may have been deleted meanwhile
            }
            return new Added(winner.orElseThrow(() -> e), false);
        }
    }

    /** A property that is not built in is the id of an added column of a choice kind. */
    private void requireChoiceColumn(String property) {
        var column = columns.find(TaskColumnService.parse(property)).orElseThrow(TaskColumnService::gone);
        if (!column.choice()) {
            throw ApiProblem.badRequest("property", "Cột này không có danh sách giá trị");
        }
    }

    /** Changes only the members present: name, color, done (statuses), move ("up" or "down"). */
    @Transactional
    TaskOption update(UUID id, JsonNode patch) {
        List<TaskOption> column = lockColumnOf(id);
        TaskOption option = find(column, id);
        if (patch == null || !patch.isObject()) {
            throw ApiProblem.badRequest("body", "Dữ liệu gửi lên không đúng dạng");
        }
        if (patch.has("name")) {
            String name = cleanName(patch.get("name").isTextual() ? patch.get("name").asText() : null);
            if (column.stream().anyMatch(o -> !o.getId().equals(id) && o.getName().equalsIgnoreCase(name))) {
                throw nameTaken(name);
            }
            option.rename(name);
        }
        if (patch.has("color")) {
            String color = patch.get("color").asText("");
            if (!COLORS.contains(color)) {
                throw ApiProblem.badRequest("color", "Không có màu này");
            }
            option.recolor(color);
        }
        if (patch.has("done")) {
            if (!option.getProperty().equals(STATUS) || !patch.get("done").isBoolean()) {
                throw ApiProblem.badRequest("done", "Chỉ trạng thái mới đánh dấu xong được");
            }
            boolean done = patch.get("done").asBoolean();
            if (done && !option.isDone() && anyLocked(id)) {
                throw ApiProblem.conflict("done", LOCKED_MOVE);
            }
            option.markDone(done);
        }
        if (patch.has("move")) {
            move(column, option, patch.get("move").asText(""));
        }
        try {
            options.flush();
        } catch (DataIntegrityViolationException e) {
            // Someone added that name while this rename was on its way.
            throw nameTaken(option.getName());
        }
        return option;
    }

    @Transactional(readOnly = true)
    long usage(UUID id) {
        return count(propertyOf(id), id);
    }

    /**
     * Deletes a value. Tasks that use it get {@code replacement}: another value of the column, or "none" to
     * empty the cell. All of it happens or none of it.
     */
    @Transactional
    void delete(UUID id, String replacement) {
        List<TaskOption> column = lockColumnOf(id);
        TaskOption option = find(column, id);
        String property = option.getProperty();
        if (property.equals(STATUS) && column.size() == 1) {
            throw ApiProblem.conflict("id", "Phải còn ít nhất một trạng thái");
        }
        if (replacement == null || replacement.isBlank()) {
            long used = count(property, id);
            if (used > 0) {
                throw ApiProblem.conflict("replacement", "Có " + used + " task đang dùng giá trị này, hãy chọn giá trị thay thế");
            }
        } else if (replacement.equals(NONE)) {
            if (property.equals(STATUS)) {
                throw ApiProblem.badRequest("replacement", "Task luôn phải có trạng thái, hãy chọn trạng thái khác");
            }
            replace(property, id, null);
        } else {
            UUID other = column.stream().map(TaskOption::getId)
                    .filter(o -> !o.equals(id) && o.toString().equals(replacement))
                    .findFirst()
                    .orElseThrow(() -> ApiProblem.badRequest("replacement", "Giá trị thay thế không còn hoặc không thuộc cột này"));
            if (property.equals(STATUS) && find(column, other).isDone() && !find(column, id).isDone() && anyLocked(id)) {
                throw ApiProblem.conflict("replacement", LOCKED_MOVE);
            }
            replace(property, id, other);
        }
        options.delete(option);
    }

    /** A status change that is not a task edit must not finish a review task whose quiz is not passed. */
    private boolean anyLocked(UUID statusId) {
        return jdbc.queryForList("select id from task_item where status_id = ?", UUID.class, statusId).stream()
                .anyMatch(locks::locksDone);
    }

    private long count(String property, UUID id) {
        String table = !COLUMNS.containsKey(property) ? "task_value_choice" : property.equals(TAGS) ? "task_item_tag" : "task_item";
        String column = COLUMNS.getOrDefault(property, "option_id");
        return jdbc.queryForObject("select count(*) from " + table + " where " + column + " = ?", Long.class, id);
    }

    private void replace(String property, UUID from, UUID to) {
        if (!COLUMNS.containsKey(property)) {
            if (to != null) {
                jdbc.update("insert into task_value_choice (task_id, column_id, option_id) select task_id, column_id, ?::uuid"
                        + " from task_value_choice where option_id = ? on conflict do nothing", to, from);
            }
            jdbc.update("delete from task_value_choice where option_id = ?", from);
            return;
        }
        if (!property.equals(TAGS)) {
            String column = COLUMNS.get(property);
            jdbc.update("update task_item set " + column + " = ?::uuid where " + column + " = ?", to, from);
            return;
        }
        if (to != null) {
            // A task that already carries the new tag keeps one of it.
            jdbc.update("insert into task_item_tag (task_id, option_id) select task_id, ?::uuid from task_item_tag"
                    + " where option_id = ? on conflict do nothing", to, from);
        }
        jdbc.update("delete from task_item_tag where option_id = ?", from);
    }

    private String propertyOf(UUID id) {
        return jdbc.queryForList("select property from task_option where id = ?", String.class, id).stream()
                .findFirst()
                .orElseThrow(TaskOptionService::gone);
    }

    private List<TaskOption> lockColumnOf(UUID id) {
        String property = propertyOf(id);
        if (!COLUMNS.containsKey(property)) {
            // Before its values, in the order deleting the whole column takes them.
            columns.hold(TaskColumnService.parse(property));
        }
        return options.lockColumn(property);
    }

    private static TaskOption find(List<TaskOption> column, UUID id) {
        return column.stream().filter(o -> o.getId().equals(id)).findFirst().orElseThrow(TaskOptionService::gone);
    }

    /** One step up or down; at the end of the column nothing happens. Positions are renumbered 1..n. */
    private static void move(List<TaskOption> column, TaskOption option, String direction) {
        if (!direction.equals("up") && !direction.equals("down")) {
            throw ApiProblem.badRequest("move", "Chỉ chuyển lên hoặc xuống được");
        }
        List<TaskOption> ordered = new ArrayList<>(column);
        ordered.sort(Comparator.comparingInt(TaskOption::getPosition).thenComparing(o -> o.getId().toString()));
        int from = ordered.indexOf(option);
        int to = from + (direction.equals("up") ? -1 : 1);
        if (to >= 0 && to < ordered.size()) {
            Collections.swap(ordered, from, to);
        }
        for (int i = 0; i < ordered.size(); i++) {
            ordered.get(i).moveTo(i + 1);
        }
    }

    private static String cleanName(String raw) {
        String name = raw == null ? "" : raw.replaceAll("(?U)\\s+", " ").strip();
        if (name.isEmpty()) {
            throw ApiProblem.badRequest("name", "Tên không được để trống");
        }
        if (name.length() > MAX_NAME) {
            throw ApiProblem.badRequest("name", "Tên tối đa " + MAX_NAME + " ký tự");
        }
        return name;
    }

    private static RuntimeException nameTaken(String name) {
        return ApiProblem.badRequest("name", "\"" + name + "\" đã có trong cột này");
    }

    private static RuntimeException gone() {
        return ApiProblem.notFound("Giá trị này không còn nữa");
    }
}
