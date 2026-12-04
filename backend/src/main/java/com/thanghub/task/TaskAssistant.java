package com.thanghub.task;

import static com.thanghub.core.assistant.AssistantTool.param;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.thanghub.core.assistant.AssistantModule;
import com.thanghub.core.assistant.AssistantTool;
import com.thanghub.core.assistant.Preview;
import com.thanghub.core.assistant.ToolInput;
import com.thanghub.core.web.ApiProblem;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * The tasks' tools. The model speaks of values and added columns by name; this turns the names into ids and leaves
 * every rule to the task services.
 */
@Component
class TaskAssistant implements AssistantModule {
    private static final int FOUND = 50;
    private static final int SHOWN = 200;
    private static final String NONE = "none";
    private static final DateTimeFormatter DAY =
            DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", Locale.forLanguageTag("vi-VN"));
    /** The choice columns a task holds one value of, with the label a card gives each. */
    private static final Map<String, String> SINGLE = new LinkedHashMap<>();

    static {
        SINGLE.put("status", "Trạng thái");
        SINGLE.put("priority", "Ưu tiên");
        SINGLE.put("effort", "Effort");
        SINGLE.put("type", "Loại");
    }

    /** A task in names, as a card shows it and as its snapshot records it. Absent cells are null. */
    private record Shown(String title, String description, String status, String priority, String effort, String type,
            String tags, String start, String due, Map<String, String> values) {
        static final List<String> NAMES =
                List.of("Tên", "Mô tả", "Trạng thái", "Ưu tiên", "Effort", "Loại", "Tags", "Bắt đầu", "Hạn");

        Map<String, String> cells() {
            Map<String, String> cells = new LinkedHashMap<>();
            cells.put("Tên", title);
            cells.put("Mô tả", description);
            cells.put("Trạng thái", status);
            cells.put("Ưu tiên", priority);
            cells.put("Effort", effort);
            cells.put("Loại", type);
            cells.put("Tags", tags);
            cells.put("Bắt đầu", start);
            cells.put("Hạn", due);
            return cells;
        }
    }

    /** An added column may be called what a card calls a built-in one; it is then told apart. */
    private static String label(TaskColumnService.Column column) {
        boolean taken = Shown.NAMES.stream().anyMatch(column.name()::equalsIgnoreCase);
        return taken ? column.name() + " (cột riêng)" : column.name();
    }

    /** What the model asked for, as the body the service takes; values still to be created are named apart. */
    private static final class Change {
        final ObjectNode patch;
        /** New values by label, so a card can mark them and its snapshot can tell whether they exist. */
        final Map<String, Set<String>> fresh = new TreeMap<>();
        final Map<String, String> asked = new LinkedHashMap<>();

        Change(ObjectNode patch) {
            this.patch = patch;
        }
    }

    private final TaskService tasks;
    private final TaskOptionService options;
    private final TaskColumnService columns;
    private final ObjectMapper json;
    private final Clock clock;

    TaskAssistant(TaskService tasks, TaskOptionService options, TaskColumnService columns, ObjectMapper json,
            Clock clock) {
        this.tasks = tasks;
        this.options = options;
        this.columns = columns;
        this.json = json;
        this.clock = clock;
    }

    @Override
    public String context() {
        List<TaskOption> all = options.list();
        String added = columns.list().stream()
                .map(c -> c.name() + " (" + c.kind()
                        + (c.choice() ? ": " + names(all, c.id().toString()) : "") + ")")
                .collect(Collectors.joining("; "));
        return """
                Task (mọi ngày giờ là giờ Việt Nam):
                - Việc phải làm không xin nhắc ("mai nộp báo cáo") là task, hạn là ngày được nói. Task không làm chuông
                  reo: xin nhắc kèm giờ thì tạo sự kiện lịch, không tạo task.
                - "Xong" là đổi sang trạng thái được đánh dấu (xong). Có nhiều trạng thái như vậy mà không rõ thì hỏi.
                - Hạn có thể chỉ có ngày; đừng tự thêm giờ. Không nói hạn thì để trống.
                - Tag và loại chưa có thì cứ gửi tên mới, thẻ sẽ ghi (mới). Trạng thái, ưu tiên, effort và giá trị của
                  cột tự thêm chỉ dùng cái đang có; người dùng nói cái khác thì cho biết các giá trị đang có.
                - Không thêm, đổi tên, xóa hay ẩn cột và giá trị qua chat.
                - Sửa nhiều task: gọi công cụ ghi một lần cho mỗi task. Một tin tối đa 30 thay đổi; nhiều hơn thì làm
                  30 cái đầu và nói còn bao nhiêu.
                - App không lưu ngày hoàn thành. Hỏi đã xong gì trong một khoảng thì đếm task đã xong có hạn trong
                  khoảng đó và nói rõ cách đếm.
                """ + "- Trạng thái: " + all.stream().filter(o -> o.getProperty().equals("status"))
                        .map(o -> o.getName() + (o.isDone() ? " (xong)" : "")).collect(Collectors.joining(", "))
                + "\n- Ưu tiên: " + names(all, "priority") + "\n- Effort: " + names(all, "effort")
                + "\n- Loại: " + names(all, "type") + "\n- Tags: " + names(all, "tags")
                + "\n- Cột tự thêm: " + (added.isEmpty() ? "(chưa có)" : added);
    }

    private static String names(List<TaskOption> all, String property) {
        String names = all.stream().filter(o -> o.getProperty().equals(property)).map(TaskOption::getName)
                .collect(Collectors.joining(", "));
        return names.isEmpty() ? "(chưa có)" : names;
    }

    @Override
    public String queryViews() {
        return """
                ai.tasks(id, title, description, status, done, priority, effort, type, tags 'a, b', start_date_vietnam, start_time_vietnam, due_date_vietnam, due_time_vietnam, created_at_vietnam) -- quá hạn = not done và due_date_vietnam trước hôm nay
                ai.task_values(task_id, column_name, kind, value, number_value) -- ô của cột tự thêm; chọn nhiều là mỗi giá trị một dòng
                ai.task_creations(task_id, created_at_vietnam) -- cả task đã xóa""";
    }

    @Override
    public List<AssistantTool> tools() {
        String columnValues = "JSON {\"Tên cột\": giá trị} cho cột tự thêm. Số và chữ là chuỗi, checkbox true/false, "
                + "ngày \"YYYY-MM-DD\" hoặc \"YYYY-MM-DD HH:mm\", chọn một là tên, chọn nhiều là mảng tên, null để bỏ";
        List<AssistantTool.Param> fields = List.of(param("description", "Mô tả, none để bỏ"),
                param("status", "Tên trạng thái"), param("priority", "Tên ưu tiên, none để bỏ"),
                param("effort", "Tên effort, none để bỏ"), param("type", "Tên loại, none để bỏ"),
                param("start_date", "Ngày bắt đầu YYYY-MM-DD, none để bỏ"),
                param("start_time", "HH:mm, none để bỏ giờ"), param("due_date", "Hạn YYYY-MM-DD, none để bỏ"),
                param("due_time", "HH:mm, none để bỏ giờ"), param("values", columnValues));
        List<AssistantTool.Param> add = new ArrayList<>(List.of(param("title*", "Tên task")));
        add.addAll(fields);
        add.add(param("tags", "Tên các tag, cách nhau bằng dấu phẩy"));
        List<AssistantTool.Param> update = new ArrayList<>(
                List.of(param("task_id*", "Mã từ find_tasks"), param("title", "Tên mới")));
        update.addAll(fields);
        update.add(param("tags", "Toàn bộ tag mới, cách nhau bằng dấu phẩy, none để bỏ hết"));
        update.add(param("add_tags", "Tag thêm vào"));
        update.add(param("remove_tags", "Tag bỏ ra"));
        return List.of(
                new AssistantTool.Read("find_tasks",
                        "Tìm task, trả về mã và các ô. Chưa xong xếp trước theo hạn gần nhất, rồi tới đã xong theo hạn "
                                + "mới nhất; tối đa " + FOUND + ", count là tổng số khớp.",
                        List.of(param("text", "Chữ trong tên hoặc mô tả"), param("state", "open (chưa xong), overdue (quá hạn) hoặc done (đã xong)"),
                                param("status", "Tên trạng thái"), param("priority", "Tên ưu tiên"), param("type", "Tên loại"),
                                param("tag", "Tên tag"), param("due_from", "Hạn từ ngày YYYY-MM-DD"),
                                param("due_to", "Hạn đến ngày YYYY-MM-DD")),
                        this::find),
                new AssistantTool.Write("add_task", "Đề xuất thêm một task.", add, this::previewAdd, this::add),
                new AssistantTool.Write("update_task", "Đề xuất sửa một task; chỉ gửi trường cần đổi.", update,
                        this::previewUpdate, this::update),
                new AssistantTool.Write("delete_task", "Đề xuất xóa một task.", List.of(param("task_id*", "Mã từ find_tasks")),
                        this::previewDelete, in -> tasks.delete(in.id("task_id"))));
    }

    private Object find(ToolInput in) {
        List<TaskOption> all = options.list();
        Set<UUID> done = all.stream().filter(TaskOption::isDone).map(TaskOption::getId).collect(Collectors.toSet());
        String state = in.text("state");
        if (state != null && !List.of("open", "overdue", "done").contains(state)) {
            throw ApiProblem.badRequest("state", "state phải là open, overdue hoặc done");
        }
        String text = in.text("text") == null ? null : in.text("text").toLowerCase(Locale.ROOT);
        UUID status = filter(all, "status", in.text("status"));
        UUID priority = filter(all, "priority", in.text("priority"));
        UUID type = filter(all, "type", in.text("type"));
        UUID tag = filter(all, "tags", in.text("tag"));
        LocalDate from = date(in.text("due_from"), "due_from");
        LocalDate to = date(in.text("due_to"), "due_to");
        LocalDate today = today();
        List<TaskItem> found = tasks.list().stream()
                .filter(t -> text == null || (t.title + "\n" + Objects.toString(t.description, ""))
                        .toLowerCase(Locale.ROOT).contains(text))
                .filter(t -> state == null || switch (state) {
                    case "open" -> !done.contains(t.statusId);
                    case "done" -> done.contains(t.statusId);
                    default -> !done.contains(t.statusId) && t.dueAt != null && dueDay(t).isBefore(today);
                })
                .filter(t -> status == null || status.equals(t.statusId))
                .filter(t -> priority == null || priority.equals(t.priorityId))
                .filter(t -> type == null || type.equals(t.typeId))
                .filter(t -> tag == null || t.tags.contains(tag))
                .filter(t -> from == null || (t.dueAt != null && !dueDay(t).isBefore(from)))
                .filter(t -> to == null || (t.dueAt != null && !dueDay(t).isAfter(to)))
                // What is cut off is the least wanted: unfinished first, soonest due; then finished, latest due.
                .sorted(Comparator.comparing((TaskItem t) -> done.contains(t.statusId))
                        .thenComparing(t -> t.dueAt == null ? Long.MAX_VALUE
                                : done.contains(t.statusId) ? -t.dueAt.getEpochSecond() : t.dueAt.getEpochSecond()))
                .toList();
        List<TaskColumnService.Column> added = columns.list();
        return Map.of("count", found.size(), "truncated", found.size() > FOUND, "tasks",
                found.stream().limit(FOUND).map(t -> {
                    Shown s = shown(t, all, added);
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("task_id", t.getId());
                    row.put("title", s.title());
                    row.put("description", brief(s.description()));
                    row.put("status", s.status());
                    row.put("done", done.contains(t.statusId));
                    row.put("priority", s.priority());
                    row.put("effort", s.effort());
                    row.put("type", s.type());
                    row.put("tags", s.tags());
                    // As the tools take them, not as a card spells them.
                    row.put("start", iso(TaskService.when(t.startAt, t.startHasTime)));
                    row.put("due", iso(TaskService.when(t.dueAt, t.dueHasTime)));
                    row.put("values", taken(t, all, added));
                    return row;
                }).toList());
    }

    private Preview previewAdd(ToolInput in) {
        in.require("title");
        // Pinned, so confirming gives the status the card showed even if the order of statuses changed.
        options.list().stream().filter(o -> o.getProperty().equals("status")).findFirst()
                .ifPresent(first -> in.defaultTo("status", first.getName()));
        Change change = change(in, null);
        List<Preview.Line> lines = new ArrayList<>();
        change.asked.forEach((label, after) -> {
            if (after != null) {
                lines.add(new Preview.Line(label, null, brief(after)));
            }
        });
        return new Preview("Thêm task", marked(lines, change), "new" + freshness(change));
    }

    private void add(ToolInput in) {
        Change change = change(in, null);
        ObjectNode patch = create(change);
        TaskItem made = tasks.create(json.createObjectNode().put("title", in.require("title")));
        tasks.update(made.getId(), patch);
    }

    private Preview previewUpdate(ToolInput in) {
        TaskItem task = tasks.get(in.id("task_id"));
        Shown before = shown(task, options.list(), columns.list());
        Change change = change(in, task);
        Map<String, String> was = new LinkedHashMap<>(before.cells());
        was.putAll(before.values());
        List<Preview.Line> lines = new ArrayList<>();
        // The first line says which task this is, changed or not.
        lines.add(new Preview.Line("Tên", before.title(),
                change.asked.getOrDefault("Tên", before.title())));
        change.asked.forEach((label, after) -> {
            String old = was.get(label);
            if (!label.equals("Tên") && !Objects.equals(old, after)) {
                lines.add(new Preview.Line(label, brief(old), after == null ? "(bỏ)" : brief(after)));
            }
        });
        if (lines.size() == 1 && lines.getFirst().before().equals(lines.getFirst().after())) {
            throw ApiProblem.badRequest("task_id", "Không có gì thay đổi so với task hiện tại");
        }
        return new Preview("Sửa task", marked(lines, change), snapshot(before) + freshness(change));
    }

    private void update(ToolInput in) {
        UUID id = in.id("task_id");
        Change change = change(in, tasks.get(id));
        tasks.update(id, create(change));
    }

    private Preview previewDelete(ToolInput in) {
        Shown task = shown(tasks.get(in.id("task_id")), options.list(), columns.list());
        List<Preview.Line> lines = new ArrayList<>();
        Map<String, String> cells = new LinkedHashMap<>(task.cells());
        cells.putAll(task.values());
        cells.forEach((label, value) -> {
            if (value != null || label.equals("Tên")) {
                lines.add(new Preview.Line(label, brief(Objects.toString(value, "")), null));
            }
        });
        return new Preview("Xóa task", lines, snapshot(task));
    }

    /**
     * Reads the arguments against {@code task}, or against nothing for a new one. Values that do not exist yet stay
     * as {@code {"new": property, "name": ...}} in the patch until {@link #create} makes them.
     */
    private Change change(ToolInput in, TaskItem task) {
        List<TaskOption> all = options.list();
        Change change = new Change(json.createObjectNode());
        if (in.text("title") != null) {
            change.patch.put("title", in.text("title"));
            change.asked.put("Tên", in.text("title"));
        }
        String description = in.text("description");
        if (description != null) {
            put(change, "description", "Mô tả", NONE.equals(description) ? null : description);
        }
        SINGLE.forEach((property, label) -> {
            String name = clean(in.text(property));
            if (name == null) {
                return;
            }
            if (NONE.equals(name)) {
                if (property.equals("status")) {
                    throw ApiProblem.badRequest(property, "Task luôn phải có trạng thái");
                }
                change.patch.putNull(property);
                change.asked.put(label, null);
                return;
            }
            TaskOption known = known(all, property, name);
            if (known != null) {
                change.patch.put(property, known.getId().toString());
                change.asked.put(label, known.getName());
            } else if (property.equals("type")) {
                change.patch.set(property, wanted(change, property, label, name));
                change.asked.put(label, name);
            } else {
                throw unknown(all, property, label, name);
            }
        });
        tags(in, task, all, change);
        moment(in, change, "start", "Bắt đầu", task == null ? null : TaskService.when(task.startAt, task.startHasTime));
        moment(in, change, "due", "Hạn", task == null ? null : TaskService.when(task.dueAt, task.dueHasTime));
        if (in.has("values")) {
            values(in, all, change);
        }
        return change;
    }

    private static void put(Change change, String member, String label, String value) {
        change.patch.put(member, value);
        change.asked.put(label, value);
    }

    private ObjectNode wanted(Change change, String property, String label, String name) {
        change.fresh.computeIfAbsent(label, k -> new LinkedHashSet<>()).add(name);
        return json.createObjectNode().put("new", property).put("name", name);
    }

    private void tags(ToolInput in, TaskItem task, List<TaskOption> all, Change change) {
        List<String> whole = list(in.text("tags"));
        List<String> add = list(in.text("add_tags"));
        List<String> remove = list(in.text("remove_tags"));
        if (in.text("tags") == null && add.isEmpty() && remove.isEmpty()) {
            return;
        }
        // Keyed without case, so one tag asked for twice is one tag.
        Map<String, String> result = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        if (in.text("tags") == null && task != null) {
            all.stream().filter(o -> task.tags.contains(o.getId())).forEach(o -> result.put(o.getName(), o.getName()));
        } else if (in.text("tags") != null && !NONE.equals(in.text("tags"))) {
            whole.forEach(n -> result.put(n, n));
        }
        add.forEach(n -> result.put(n, n));
        for (String name : remove) {
            if (known(all, "tags", name) == null) {
                throw unknown(all, "tags", "Tags", name);
            }
            result.remove(name);
        }
        ArrayNode ids = change.patch.putArray("tags");
        List<String> names = new ArrayList<>();
        for (String name : result.values()) {
            TaskOption known = known(all, "tags", name);
            if (known != null) {
                ids.add(known.getId().toString());
                names.add(known.getName());
            } else {
                ids.add(wanted(change, "tags", "Tags", name));
                names.add(name);
            }
        }
        change.asked.put("Tags", joined(names));
    }

    /** A date and its time of day change apart: what is not named stays as the task has it. */
    private void moment(ToolInput in, Change change, String member, String label, TaskService.When now) {
        String date = in.text(member + "_date");
        String time = in.text(member + "_time");
        if (date == null && time == null) {
            return;
        }
        if (NONE.equals(date)) {
            change.patch.putNull(member);
            change.asked.put(label, null);
            return;
        }
        if (date == null) {
            if (now == null) {
                throw ApiProblem.badRequest(member + "_date", label + ": hãy nói ngày");
            }
            date = now.date();
        }
        if (time == null) {
            time = now == null ? null : now.time();
        } else if (NONE.equals(time)) {
            time = null;
        }
        change.patch.putObject(member).put("date", date).put("time", time);
        change.asked.put(label, when(new TaskService.When(date, time)));
    }

    private void values(ToolInput in, List<TaskOption> all, Change change) {
        JsonNode given = in.json().get("values");
        if (given.isTextual()) {
            try {
                given = json.readTree(given.asText());
            } catch (JsonProcessingException e) {
                throw badValues();
            }
        }
        if (!given.isObject()) {
            throw badValues();
        }
        List<TaskColumnService.Column> added = columns.list();
        ObjectNode patch = change.patch.putObject("values");
        given.properties().forEach(cell -> {
            TaskColumnService.Column column = added.stream()
                    .filter(c -> c.name().equalsIgnoreCase(cell.getKey().strip()))
                    .findFirst()
                    .orElseThrow(() -> ApiProblem.badRequest("values", "Không có cột \"" + cell.getKey()
                            + "\". Cột tự thêm: " + added.stream().map(TaskColumnService.Column::name)
                                    .collect(Collectors.joining(", "))));
            value(column, cell.getValue(), all, patch, change);
        });
    }

    private void value(TaskColumnService.Column column, JsonNode value, List<TaskOption> all, ObjectNode patch,
            Change change) {
        String key = column.id().toString();
        String property = key;
        if (value.isNull() || (value.isTextual() && value.asText().isBlank())
                || (value.isArray() && value.isEmpty())) {
            patch.putNull(key);
            change.asked.put(label(column), null);
            return;
        }
        switch (column.kind()) {
            case "checkbox" -> {
                if (!value.asText().equals("true") && !value.asText().equals("false")) {
                    throw ApiProblem.badRequest("values", column.name() + " chỉ nhận true hoặc false");
                }
                boolean on = value.asText().equals("true");
                patch.put(key, on);
                change.asked.put(label(column), on ? "Có" : null);
            }
            case "date" -> {
                String date = value.path("date").asText("");
                String time = value.path("time").asText("");
                if (value.isTextual()) {
                    String[] parts = value.asText().strip().split("[ T]", 2);
                    date = parts[0];
                    time = parts.length > 1 ? parts[1] : "";
                }
                patch.putObject(key).put("date", date).put("time", time.isEmpty() ? null : time);
                change.asked.put(label(column), when(new TaskService.When(date, time.isEmpty() ? null : time)));
            }
            case "select", "multi" -> {
                boolean multiple = column.kind().equals("multi");
                List<String> names = new ArrayList<>();
                if (value.isArray()) {
                    value.forEach(v -> names.add(v.asText()));
                } else {
                    names.addAll(multiple ? list(value.asText()) : List.of(value.asText()));
                }
                if (!multiple && names.size() != 1) {
                    throw ApiProblem.badRequest("values", column.name() + " chỉ nhận một giá trị");
                }
                List<TaskOption> chosen = names.stream().map(n -> {
                    TaskOption known = known(all, property, n.strip());
                    if (known == null) {
                        throw unknown(all, property, column.name(), n);
                    }
                    return known;
                }).distinct().sorted(Comparator.comparingInt(TaskOption::getPosition)).toList();
                if (multiple) {
                    ArrayNode ids = patch.putArray(key);
                    chosen.forEach(o -> ids.add(o.getId().toString()));
                } else {
                    patch.put(key, chosen.getFirst().getId().toString());
                }
                change.asked.put(label(column), joined(chosen.stream().map(TaskOption::getName).toList()));
            }
            default -> {
                if (value.isContainerNode()) {
                    throw ApiProblem.badRequest("values", column.name() + " phải là một giá trị đơn");
                }
                String text = value.asText().strip();
                // A number is shown back the way the table will hold it.
                if (column.kind().equals("number") && text.matches("-?\\d{1,15}([.,]\\d{1,6})?")) {
                    text = new java.math.BigDecimal(text.replace(',', '.')).stripTrailingZeros().toPlainString();
                }
                patch.put(key, text);
                change.asked.put(label(column), text);
            }
        }
    }

    /** Makes the values the card marked as new, and puts their ids where the patch waited for them. */
    private ObjectNode create(Change change) {
        ObjectNode patch = change.patch;
        if (patch.path("type").isObject()) {
            patch.put("type", made(patch.get("type")));
        }
        if (patch.path("tags").isArray()) {
            ArrayNode ids = json.createArrayNode();
            patch.get("tags").forEach(t -> ids.add(t.isObject() ? made(t) : t.asText()));
            patch.set("tags", ids);
        }
        return patch;
    }

    private String made(JsonNode wanted) {
        return options.add(wanted.get("new").asText(), wanted.get("name").asText()).option().getId().toString();
    }

    private static List<Preview.Line> marked(List<Preview.Line> lines, Change change) {
        return lines.stream().map(l -> {
            Set<String> fresh = change.fresh.get(l.label());
            if (fresh == null || l.after() == null) {
                return l;
            }
            String after = Arrays.stream(l.label().equals("Tags") ? l.after().split(", ") : new String[] {l.after()})
                    .map(n -> fresh.stream().anyMatch(n::equalsIgnoreCase) ? n + " (mới)" : n)
                    .collect(Collectors.joining(", "));
            return new Preview.Line(l.label(), l.before(), after);
        }).toList();
    }

    /** Part of the snapshot, by name: a card made when a value existed goes stale once it is gone, and back. */
    private static String freshness(Change change) {
        return change.fresh.isEmpty() ? "" : "|new:" + change.fresh.toString().toLowerCase(Locale.ROOT);
    }

    /** By names, not ids: a value created while the card is tried out gets another id when it is confirmed. */
    private String snapshot(Shown task) {
        try {
            return json.writeValueAsString(task);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The cells of added columns, spelled the way the tools take them back. */
    private static Map<String, Object> taken(TaskItem task, List<TaskOption> all, List<TaskColumnService.Column> added) {
        Map<String, String> spelled = shown(task, all, added).values();
        Map<String, Object> values = new LinkedHashMap<>();
        for (TaskColumnService.Column column : added) {
            Object held = task.values.get(column.id());
            if (held == null) {
                continue;
            }
            values.put(column.name(), switch (column.kind()) {
                case "checkbox" -> true;
                case "date" -> iso((TaskService.When) held);
                default -> spelled.get(label(column));
            });
        }
        return values;
    }

    private static Shown shown(TaskItem task, List<TaskOption> all, List<TaskColumnService.Column> added) {
        Map<UUID, String> names = all.stream().collect(Collectors.toMap(TaskOption::getId, TaskOption::getName));
        Map<String, String> values = new LinkedHashMap<>();
        for (TaskColumnService.Column column : added) {
            Object held = task.values.get(column.id());
            if (held == null) {
                continue;
            }
            values.put(label(column), switch (column.kind()) {
                case "checkbox" -> "Có";
                case "date" -> when((TaskService.When) held);
                case "select" -> names.get(UUID.fromString((String) held));
                case "multi" -> joined(((List<?>) held).stream().map(id -> names.get(UUID.fromString((String) id))).toList());
                default -> (String) held;
            });
        }
        String tags = joined(all.stream().filter(o -> task.tags.contains(o.getId())).map(TaskOption::getName)
                .sorted(String.CASE_INSENSITIVE_ORDER).toList());
        return new Shown(task.title, task.description, names.get(task.statusId), names.get(task.priorityId),
                names.get(task.effortId), names.get(task.typeId), tags,
                when(TaskService.when(task.startAt, task.startHasTime)),
                when(TaskService.when(task.dueAt, task.dueHasTime)), values);
    }

    private static String iso(TaskService.When when) {
        if (when == null) {
            return null;
        }
        return when.time() == null ? when.date() : when.date() + " " + when.time();
    }

    private static String when(TaskService.When when) {
        if (when == null) {
            return null;
        }
        String day;
        try {
            day = DAY.format(LocalDate.parse(when.date()));
        } catch (DateTimeParseException e) {
            day = when.date(); // the service refuses it by name right after
        }
        return when.time() == null ? day : day + " " + when.time();
    }

    private static TaskOption known(List<TaskOption> all, String property, String name) {
        return all.stream().filter(o -> o.getProperty().equals(property) && o.getName().equalsIgnoreCase(name.strip()))
                .findFirst().orElse(null);
    }

    private static UUID filter(List<TaskOption> all, String property, String name) {
        if (name == null) {
            return null;
        }
        TaskOption known = known(all, property, name);
        if (known == null) {
            throw unknown(all, property, property, name);
        }
        return known.getId();
    }

    private static RuntimeException unknown(List<TaskOption> all, String property, String label, String name) {
        return ApiProblem.badRequest(property, label + " không có \"" + name + "\". Đang có: " + names(all, property));
    }

    private static RuntimeException badValues() {
        return ApiProblem.badRequest("values", "values phải là JSON dạng {\"Tên cột\": giá trị}");
    }

    private static List<String> list(String raw) {
        if (raw == null) {
            return List.of();
        }
        return Arrays.stream(raw.split(",")).map(TaskAssistant::clean).filter(s -> !s.isEmpty()).toList();
    }

    /** A name the way the option service stores it. */
    private static String clean(String name) {
        return name == null ? null : name.replaceAll("(?U)\\s+", " ").strip();
    }

    private static String joined(List<String> names) {
        return names.isEmpty() ? null : String.join(", ", names);
    }

    private static String brief(String text) {
        return text == null || text.length() <= SHOWN ? text : text.substring(0, SHOWN) + "…";
    }

    private static LocalDate date(String raw, String field) {
        if (raw == null) {
            return null;
        }
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw ApiProblem.badRequest(field, "Ngày phải viết YYYY-MM-DD");
        }
    }

    private static LocalDate dueDay(TaskItem task) {
        return task.dueAt.atZone(TaskService.ZONE).toLocalDate();
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(TaskService.ZONE));
    }
}
