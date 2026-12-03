package com.thanghub.task;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/task")
class TaskController {
    /** A day in Vietnam and, when the owner gave one, the time of day. */
    record When(String date, String time) {}

    record TaskView(UUID id, String title, String description, UUID status, UUID priority, UUID effort, UUID type,
            List<UUID> tags, When start, When due, Instant createdAt) {}

    record OptionView(UUID id, String property, String name, String color, int position, boolean done) {}

    record OptionBody(String property, String name) {}

    private final TaskService tasks;
    private final TaskOptionService options;

    TaskController(TaskService tasks, TaskOptionService options) {
        this.tasks = tasks;
        this.options = options;
    }

    @GetMapping("/tasks")
    List<TaskView> list() {
        return tasks.list().stream().map(TaskController::view).toList();
    }

    @PostMapping("/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    TaskView create() {
        return view(tasks.create());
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

    private static TaskView view(TaskItem t) {
        // A new task's tag set is a plain empty set; a loaded one was initialised inside the transaction.
        return new TaskView(t.getId(), t.title, t.description, t.statusId, t.priorityId, t.effortId, t.typeId,
                t.tags.stream().sorted().toList(), when(t.startAt, t.startHasTime), when(t.dueAt, t.dueHasTime),
                t.getCreatedAt());
    }

    private static When when(Instant at, boolean hasTime) {
        if (at == null) {
            return null;
        }
        LocalDateTime local = LocalDateTime.ofInstant(at, TaskService.ZONE);
        return new When(local.toLocalDate().toString(), hasTime ? local.format(DateTimeFormatter.ofPattern("HH:mm")) : null);
    }

    private static OptionView view(TaskOption o) {
        return new OptionView(o.getId(), o.getProperty(), o.getName(), o.getColor(), o.getPosition(), o.isDone());
    }
}
