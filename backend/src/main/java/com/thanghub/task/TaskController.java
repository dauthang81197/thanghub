package com.thanghub.task;

import com.fasterxml.jackson.databind.JsonNode;
import com.thanghub.core.web.ApiProblem;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/task")
class TaskController {
    private static final String FOREIGN_KEY_VIOLATION = "23503";

    record TaskView(UUID id, String title, String description, UUID status, UUID priority, UUID effort, UUID type,
            List<UUID> tags, TaskService.When start, TaskService.When due, Map<UUID, Object> values, UUID project, UUID goal, UUID account, UUID fbPage, Instant createdAt) {}

    record OptionView(UUID id, String property, String name, String color, int position, boolean done) {}

    record OptionBody(String property, String name) {}

    record Usage(long tasks) {}

    record ColumnsView(List<TaskColumnService.Column> columns, List<String> hidden) {}

    record ColumnBody(String name, String kind) {}

    record HiddenBody(Boolean hidden) {}

    record DefaultTagsBody(List<UUID> tags) {}

    private final TaskService tasks;
    private final TaskOptionService options;
    private final TaskColumnService columns;

    TaskController(TaskService tasks, TaskOptionService options, TaskColumnService columns) {
        this.columns = columns;
        this.tasks = tasks;
        this.options = options;
    }

    @GetMapping("/tasks")
    List<TaskView> list() {
        return tasks.list().stream().map(TaskController::view).toList();
    }

    @PostMapping("/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    TaskView create(@RequestBody(required = false) JsonNode body) {
        return view(tasks.create(body));
    }

    @PatchMapping("/tasks/{id}")
    TaskView update(@PathVariable UUID id, @RequestBody JsonNode patch) {
        return view(tasks.update(id, patch));
    }

    @DeleteMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        tasks.delete(id);
    }

    @GetMapping("/options")
    List<OptionView> listOptions() {
        return options.list().stream().map(TaskController::view).toList();
    }

    @PostMapping("/options")
    ResponseEntity<OptionView> addOption(@RequestBody OptionBody body) {
        var added = options.add(body.property(), body.name());
        return ResponseEntity.status(added.created() ? HttpStatus.CREATED : HttpStatus.OK).body(view(added.option()));
    }

    @PatchMapping("/options/{id}")
    OptionView updateOption(@PathVariable UUID id, @RequestBody JsonNode patch) {
        return view(options.update(id, patch));
    }

    @GetMapping("/options/{id}/usage")
    Usage usage(@PathVariable UUID id) {
        return new Usage(options.usage(id));
    }

    @DeleteMapping("/options/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteOption(@PathVariable UUID id, @RequestParam(required = false) String replacement) {
        options.delete(id, replacement);
    }

    @GetMapping("/columns")
    ColumnsView listColumns() {
        return new ColumnsView(columns.list(), columns.hidden());
    }

    @PostMapping("/columns")
    @ResponseStatus(HttpStatus.CREATED)
    TaskColumnService.Column addColumn(@RequestBody ColumnBody body) {
        return columns.add(body.name(), body.kind());
    }

    @PatchMapping("/columns/{id}")
    TaskColumnService.Column renameColumn(@PathVariable UUID id, @RequestBody ColumnBody body) {
        return columns.rename(id, body.name());
    }

    @GetMapping("/columns/{id}/usage")
    Usage columnUsage(@PathVariable UUID id) {
        return new Usage(columns.usage(id));
    }

    @DeleteMapping("/columns/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteColumn(@PathVariable UUID id) {
        columns.delete(id);
    }

    @PutMapping("/hidden/{key}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setHidden(@PathVariable String key, @RequestBody HiddenBody body) {
        if (body.hidden() == null) {
            throw ApiProblem.badRequest("hidden", "Hãy chọn ẩn hoặc hiện");
        }
        columns.setHidden(key, body.hidden());
    }

    @GetMapping("/default-tags")
    List<UUID> defaultTags() {
        return columns.defaultTags();
    }

    @PutMapping("/default-tags")
    List<UUID> setDefaultTags(@RequestBody DefaultTagsBody body) {
        return columns.setDefaultTags(body.tags());
    }

    /** A task was being given a value at the moment that value was deleted. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail valueVanished(DataIntegrityViolationException e) {
        if (!(e.getMostSpecificCause() instanceof SQLException cause && FOREIGN_KEY_VIOLATION.equals(cause.getSQLState()))) {
            throw e;
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Giá trị vừa bị xóa, hãy tải lại trang");
        problem.setProperty("field", "value");
        return problem;
    }

    /** Two changes waited on each other and the database gave one up. */
    @ExceptionHandler(ConcurrencyFailureException.class)
    ProblemDetail busy() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Dữ liệu đang được đổi ở nơi khác, hãy thử lại");
    }

    private static TaskView view(TaskItem t) {
        // A new task's tag set is a plain empty set; a loaded one was initialised inside the transaction.
        return new TaskView(t.getId(), t.title, t.description, t.statusId, t.priorityId, t.effortId, t.typeId,
                t.tags.stream().sorted().toList(), TaskService.when(t.startAt, t.startHasTime),
                TaskService.when(t.dueAt, t.dueHasTime), t.values, t.projectId, t.goalId, t.accountId, t.fbPageId, t.getCreatedAt());
    }

    private static OptionView view(TaskOption o) {
        return new OptionView(o.getId(), o.getProperty(), o.getName(), o.getColor(), o.getPosition(), o.isDone());
    }
}
