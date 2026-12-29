package com.thanghub.task;

import com.fasterxml.jackson.databind.JsonNode;
import com.thanghub.core.common.UuidV7;
import com.thanghub.core.fbpage.FbPageLinks;
import com.thanghub.core.project.ProjectLinks;
import com.thanghub.core.web.ApiProblem;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import com.thanghub.core.study.StudyLocks;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class TaskService {
    static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);
    private static final int MAX_TITLE = 300;
    private static final int MAX_DESCRIPTION = 5000;

    /** A start, due or date cell as stored. */
    record Moment(Instant at, boolean hasTime) {}

    /** A day in Vietnam and, when the owner gave one, the time of day. */
    record When(String date, String time) {}

    static When when(Instant at, boolean hasTime) {
        if (at == null) {
            return null;
        }
        LocalDateTime local = LocalDateTime.ofInstant(at, ZONE);
        return new When(local.toLocalDate().toString(), hasTime ? local.format(HOUR_MINUTE) : null);
    }

    private final TaskItemRepository tasks;
    private final TaskOptionRepository options;
    private final TaskCreationRepository creations;
    private final Clock clock;
    private final TaskValues values;
    private final TaskColumnService columns;
    private final StudyLocks locks;
    private final ProjectLinks projects;
    private final FbPageLinks fbPages;

    TaskService(TaskItemRepository tasks, TaskOptionRepository options, TaskCreationRepository creations, Clock clock,
            TaskValues values, TaskColumnService columns, StudyLocks locks,
            ProjectLinks projects, FbPageLinks fbPages) {
        this.projects = projects;
        this.fbPages = fbPages;
        this.values = values;
        this.columns = columns;
        this.locks = locks;
        this.tasks = tasks;
        this.options = options;
        this.creations = creations;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    List<TaskItem> list() {
        var all = tasks.findAllWithTags();
        var cells = values.read(null);
        all.forEach(task -> task.values = cells.getOrDefault(task.getId(), Map.of()));
        return all;
    }

    /** One task with every cell, kept from other writes until the running transaction ends. */
    @Transactional
    TaskItem get(UUID id) {
        TaskItem task = require(id);
        task.tags.size(); // load while the row is held
        task.values = values.read(id).getOrDefault(id, Map.of());
        return task;
    }

    /** A task with the status that stands first; empty, or already carrying what {@code body} names of it. */
    @Transactional
    TaskItem create(JsonNode body) {
        if (body != null && !body.isNull() && !body.isObject()) {
            throw ApiProblem.badRequest("body", "Dữ liệu gửi lên không đúng dạng");
        }
        UUID status = options.findByPropertyOrderByPositionAscIdAsc("status").getFirst().getId();
        TaskItem task = new TaskItem(UuidV7.next(), status, Instant.now(clock));
        if (body != null) {
            apply(body, "title", v -> setTitle(task, v));
            apply(body, "due", v -> setDue(task, v));
            link(task, body);
        }
        tasks.save(task);
        creations.save(new TaskCreation(task.getId(), task.getCreatedAt()));
        return task;
    }

    /** Changes only the members present in {@code patch}; null clears a cell. */
    @Transactional
    TaskItem update(UUID id, JsonNode patch) {
        if (patch == null || !patch.isObject()) {
            throw ApiProblem.badRequest("body", "Dữ liệu gửi lên không đúng dạng");
        }
        holdValuesOf(patch);
        TaskItem task = require(id);
        task.tags.size(); // load before the response is built outside the transaction
        apply(patch, "title", v -> setTitle(task, v));
        apply(patch, "description", v -> task.description = text(v, "description", "Mô tả", MAX_DESCRIPTION, null));
        apply(patch, "status", v -> {
            UUID status = option(v, "status", "status");
            if (status == null) {
                throw ApiProblem.badRequest("status", "Task luôn phải có trạng thái");
            }
            if (!status.equals(task.statusId) && options.findById(status).map(TaskOption::isDone).orElse(false)
                    && locks.locksDone(id)) {
                throw ApiProblem.badRequest("status", "Task ôn tiếng Anh chỉ xong khi làm trắc nghiệm đạt 8/10");
            }
            task.statusId = status;
        });
        apply(patch, "priority", v -> task.priorityId = option(v, "priority", "priority"));
        apply(patch, "effort", v -> task.effortId = option(v, "effort", "effort"));
        apply(patch, "type", v -> task.typeId = option(v, "type", "type"));
        apply(patch, "tags", v -> {
            Set<UUID> chosen = tagIds(v);
            task.tags.retainAll(chosen);
            task.tags.addAll(chosen);
        });
        apply(patch, "start", v -> {
            Moment m = moment(v, "start");
            task.startAt = m.at();
            task.startHasTime = m.hasTime();
        });
        apply(patch, "due", v -> setDue(task, v));
        link(task, patch);
        apply(patch, "values", v -> values.write(id, v));
        task.values = values.read(id).getOrDefault(id, Map.of());
        return task;
    }

    /** The first finished status, set without the study lock; used when the quiz is passed. */
    @Transactional
    boolean complete(UUID id) {
        TaskItem task = tasks.findById(id).orElse(null);
        if (task == null) {
            return true; // nothing left to finish
        }
        List<TaskOption> statuses = options.findByPropertyOrderByPositionAscIdAsc("status");
        if (statuses.stream().anyMatch(o -> o.isDone() && o.getId().equals(task.statusId))) {
            return true; // already finished, a later manual choice stays
        }
        return statuses.stream().filter(TaskOption::isDone).findFirst().map(done -> {
            task.statusId = done.getId();
            return true;
        }).orElse(false);
    }

    /**
     * The project, goal, account and Facebook page of a task. Moving it to another project drops the goal and account of the old one;
     * a goal or account given to a task with no project brings its project along.
     */
    private void link(TaskItem task, JsonNode patch) {
        apply(patch, "project", v -> {
            UUID project = id(v, "project");
            if (project != null && !projects.projectExists(project)) {
                throw ApiProblem.badRequest("project", "Dự án không còn tồn tại");
            }
            if (!Objects.equals(project, task.projectId)) {
                task.goalId = null;
                task.accountId = null;
            }
            task.projectId = project;
        });
        apply(patch, "goal", v -> task.goalId = within(task, v, "goal", "Mục tiêu", projects::projectOfGoal));
        apply(patch, "account", v -> task.accountId = within(task, v, "account", "Tài khoản", projects::projectOfAccount));
        // A page stands on its own: it says nothing about the project.
        apply(patch, "fbPage", v -> {
            UUID fbPage = id(v, "fbPage");
            if (fbPage != null && !fbPages.fbPageExists(fbPage)) {
                throw ApiProblem.badRequest("fbPage", "Page không còn tồn tại");
            }
            task.fbPageId = fbPage;
        });
    }

    private static UUID within(TaskItem task, JsonNode value, String field, String label,
            Function<UUID, Optional<UUID>> projectOf) {
        UUID id = id(value, field);
        if (id == null) {
            return null;
        }
        UUID project = projectOf.apply(id)
                .orElseThrow(() -> ApiProblem.badRequest(field, label + " không còn tồn tại"));
        if (task.projectId != null && !task.projectId.equals(project)) {
            throw ApiProblem.badRequest(field, label + " thuộc dự án khác");
        }
        task.projectId = project;
        return id;
    }

    private static UUID id(JsonNode value, String field) {
        if (value.isNull() || (value.isTextual() && value.asText().isBlank())) {
            return null;
        }
        try {
            return UUID.fromString(value.asText());
        } catch (IllegalArgumentException e) {
            throw ApiProblem.badRequest(field, "Giá trị không hợp lệ");
        }
    }

    private static void setTitle(TaskItem task, JsonNode value) {
        task.title = text(value, "title", "Tên task", MAX_TITLE, "");
    }

    private static void setDue(TaskItem task, JsonNode value) {
        Moment m = moment(value, "due");
        task.dueAt = m.at();
        task.dueHasTime = m.hasTime();
    }

    @Transactional
    void delete(UUID id) {
        tasks.delete(require(id));
    }

    private TaskItem require(UUID id) {
        return tasks.findForUpdate(id).orElseThrow(() -> ApiProblem.notFound("Task không còn tồn tại"));
    }

    private void holdValuesOf(JsonNode patch) {
        Set<UUID> ids = new HashSet<>();
        List<JsonNode> choices = new ArrayList<>();
        for (String name : List.of("status", "priority", "effort", "type", "tags")) {
            choices.add(patch.path(name));
        }
        // Columns first, as deleting one does; ordered, so that two writes never wait on each other.
        JsonNode cells = patch.path("values");
        cells.properties().stream().map(Map.Entry::getKey).sorted().forEach(key -> columns.hold(TaskColumnService.parse(key)));
        cells.forEach(choices::add);
        for (JsonNode value : choices) {
            for (JsonNode item : value.isArray() ? value : List.of(value)) {
                try {
                    ids.add(UUID.fromString(item.asText()));
                } catch (IllegalArgumentException ignored) {
                    // Not a value id; it is judged with its cell.
                }
            }
        }
        if (!ids.isEmpty()) {
            options.hold(ids);
        }
    }

    private static void apply(JsonNode patch, String name, Consumer<JsonNode> change) {
        if (patch.has(name)) {
            change.accept(patch.get(name));
        }
    }

    static String text(JsonNode value, String field, String label, int max, String whenBlank) {
        if (value.isNull()) {
            return whenBlank;
        }
        if (!value.isTextual()) {
            throw ApiProblem.badRequest(field, label + " phải là chữ");
        }
        String text = value.asText().strip();
        if (text.length() > max) {
            throw ApiProblem.badRequest(field, label + " tối đa " + max + " ký tự");
        }
        return text.isEmpty() ? whenBlank : text;
    }

    private UUID option(JsonNode value, String property, String field) {
        if (value.isNull() || (value.isTextual() && value.asText().isBlank())) {
            return null;
        }
        UUID id;
        try {
            id = UUID.fromString(value.asText());
        } catch (IllegalArgumentException e) {
            throw ApiProblem.badRequest(field, "Giá trị không hợp lệ");
        }
        return options.findById(id)
                .filter(o -> o.getProperty().equals(property))
                .map(TaskOption::getId)
                .orElseThrow(() -> ApiProblem.badRequest(field, "Giá trị không thuộc cột này"));
    }

    private Set<UUID> tagIds(JsonNode value) {
        Set<UUID> ids = new HashSet<>();
        if (value.isNull()) {
            return ids;
        }
        if (!value.isArray()) {
            throw ApiProblem.badRequest("tags", "Tags phải là một danh sách");
        }
        for (JsonNode item : value) {
            UUID id = option(item, "tags", "tags");
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
    }

    static Moment moment(JsonNode value, String field) {
        if (value.isNull()) {
            return new Moment(null, false);
        }
        String date = value.path("date").asText("").strip();
        String time = value.path("time").isNull() ? "" : value.path("time").asText("").strip();
        if (date.isEmpty()) {
            throw ApiProblem.badRequest(field, "Hãy chọn ngày");
        }
        try {
            LocalDate day = LocalDate.parse(date);
            if (day.getYear() < 1900 || day.getYear() > 9999) {
                throw ApiProblem.badRequest(field, "Ngày không hợp lệ");
            }
            LocalTime at = time.isEmpty() ? LocalTime.MIDNIGHT : LocalTime.parse(time, HOUR_MINUTE);
            return new Moment(day.atTime(at).atZone(ZONE).toInstant(), !time.isEmpty());
        } catch (DateTimeParseException e) {
            throw ApiProblem.badRequest(field, "Ngày giờ không hợp lệ");
        }
    }
}
