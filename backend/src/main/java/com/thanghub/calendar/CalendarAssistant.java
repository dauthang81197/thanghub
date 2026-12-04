package com.thanghub.calendar;

import static com.thanghub.core.assistant.AssistantTool.param;

import com.thanghub.core.assistant.AssistantModule;
import com.thanghub.core.assistant.AssistantTool;
import com.thanghub.core.assistant.Preview;
import com.thanghub.core.assistant.ToolInput;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Component;

/** The calendar's tools. Every rule, reminders included, stays in {@link CalendarService}. */
@Component
class CalendarAssistant implements AssistantModule {
    private static final int FOUND = 50;
    /** Enough for several daily series across the longest range. */
    private static final int LISTED = 200;
    private static final int DEFAULT_DAYS = 30;
    private static final String NO_NOTE = "none";
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY =
            DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", Locale.forLanguageTag("vi-VN"));

    private final CalendarService calendar;
    private final Clock clock;

    CalendarAssistant(CalendarService calendar, Clock clock) {
        this.calendar = calendar;
        this.clock = clock;
    }

    @Override
    public String context() {
        return """
                Lịch (mọi ngày giờ là giờ Việt Nam):
                - Cuộc hẹn rõ ràng ("thứ 6 9h họp nhóm") và câu có chữ "nhắc" kèm giờ ("nhắc tôi 8h mai nộp báo cáo")
                  là sự kiện lịch có nhắc.
                - Câu chỉ là việc phải làm, không xin nhắc ("mai nộp báo cáo"): nói task chưa hỗ trợ và hỏi có muốn
                  đặt vào lịch không, chưa gọi công cụ ghi.
                - Thiếu giờ thì hỏi giờ.
                - Mức nhắc chỉ có 0 (đúng giờ), 10, 30, 60 phút và 1440 phút (1 ngày). Người dùng muốn mức khác thì nói
                  các mức đang có, đừng tự chọn.
                - Sự kiện lặp chỉ sửa hay xóa được cả chuỗi. Xin đổi riêng một buổi thì nói chưa hỗ trợ.""";
    }

    @Override
    public String queryViews() {
        return "ai.calendar_events(id, title, starts_at_vietnam, note, lead_minutes, repeat_kind "
                + "'none'|'daily'|'weekly'|'monthly', created_at_vietnam) -- chuỗi lặp chỉ có một dòng, tại buổi đầu";
    }

    @Override
    public List<AssistantTool> tools() {
        return List.of(
                new AssistantTool.Read("list_events",
                        "Những lần diễn ra trong một khoảng ngày, tối đa 62 ngày, kể cả từng buổi của chuỗi lặp. "
                                + "Bỏ trống cả hai là 30 ngày tới; chỉ có một đầu thì lấy 30 ngày từ hoặc đến ngày đó. "
                                + "Tối đa " + LISTED + " buổi, truncated = true là còn nữa.",
                        List.of(param("from", "Từ ngày YYYY-MM-DD"), param("to", "Đến ngày YYYY-MM-DD, tính cả ngày này")),
                        this::list),
                new AssistantTool.Read("find_events",
                        "Tìm sự kiện theo chữ trong tên hoặc ghi chú, ở mọi thời gian. Trả về mã, ngày đầu và lần tới; "
                                + "sự kiện còn sắp tới xếp trước, tối đa " + FOUND + ".",
                        List.of(param("text*", "Chữ cần tìm")), this::find),
                new AssistantTool.Write("add_event", "Đề xuất thêm sự kiện lịch, kèm nhắc.",
                        List.of(param("title*", "Tên sự kiện"), param("date*", "YYYY-MM-DD"), param("time*", "HH:mm"),
                                param("note", "Ghi chú"), param("lead", "Nhắc trước bao nhiêu phút: 0, 10, 30, 60, 1440"),
                                param("repeat", "none, daily, weekly hoặc monthly")),
                        this::previewAdd, in -> calendar.create(new CalendarService.Draft(in.require("title"),
                                in.require("date"), in.require("time"), note(in.text("note")), in.text("lead"),
                                in.text("repeat")))),
                new AssistantTool.Write("update_event", "Đề xuất sửa sự kiện (cả chuỗi nếu lặp); chỉ gửi trường cần đổi.",
                        List.of(param("event_id*", "Mã từ find_events hoặc list_events"), param("title", "Tên mới"),
                                param("date", "Ngày mới YYYY-MM-DD; với chuỗi lặp là ngày của buổi đầu"),
                                param("time", "Giờ mới HH:mm"), param("note", "Ghi chú mới, hoặc none để bỏ"),
                                param("lead", "0, 10, 30, 60, 1440"), param("repeat", "none, daily, weekly, monthly")),
                        this::previewUpdate, in -> calendar.update(in.id("event_id"), merged(in))),
                new AssistantTool.Write("delete_event", "Đề xuất xóa sự kiện (cả chuỗi nếu lặp) cùng lời nhắc của nó.",
                        List.of(param("event_id*", "Mã từ find_events hoặc list_events")), this::previewDelete,
                        in -> calendar.delete(in.id("event_id"))));
    }

    private Object list(ToolInput in) {
        List<CalendarService.Occurrence> found;
        if (in.text("from") == null && in.text("to") == null) {
            found = calendar.upcoming();
        } else {
            String from = in.text("from");
            String to = in.text("to");
            found = calendar.between(from == null ? shifted(to, -DEFAULT_DAYS) : from,
                    to == null ? shifted(from, DEFAULT_DAYS) : to);
        }
        return Map.of("count", found.size(), "truncated", found.size() > LISTED, "events",
                found.stream().limit(LISTED).map(o -> data(o.event(), o.at())).toList());
    }

    /** The other end of a range given by one end; a date that cannot be read is left for the service to refuse. */
    private static String shifted(String iso, int days) {
        try {
            return LocalDate.parse(iso).plusDays(days).toString();
        } catch (DateTimeParseException e) {
            return iso;
        }
    }

    private Object find(ToolInput in) {
        String text = in.require("text").toLowerCase(Locale.ROOT);
        Instant now = Instant.now(clock);
        record Hit(CalendarEvent event, Instant next) {}
        // What is still to come first, soonest first; then what is over, latest first.
        List<Hit> found = calendar.all().stream()
                .filter(e -> (e.getTitle() + "\n" + Objects.toString(e.getNote(), "")).toLowerCase(Locale.ROOT)
                        .contains(text))
                .map(e -> new Hit(e, Recurrence.firstFrom(e.getStartsAt(), e.getRepeat(), now).orElse(null)))
                .sorted(Comparator.comparing((Hit h) -> h.next() == null)
                        .thenComparing(h -> h.next() == null ? -h.event().getStartsAt().getEpochSecond()
                                : h.next().getEpochSecond()))
                .toList();
        return Map.of("count", found.size(), "events", found.stream().limit(FOUND).map(h -> {
            Map<String, Object> row = data(h.event(), h.event().getStartsAt());
            row.put("next", h.next() == null ? null
                    : local(h.next()).toLocalDate() + " " + HOUR.format(local(h.next())));
            return row;
        }).toList());
    }

    private static Map<String, Object> data(CalendarEvent e, Instant at) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("event_id", e.getId());
        row.put("title", e.getTitle());
        row.put("date", local(at).toLocalDate().toString());
        row.put("weekday", local(at).getDayOfWeek().toString());
        row.put("time", HOUR.format(local(at)));
        row.put("note", e.getNote());
        row.put("lead", e.getLeadMinutes());
        row.put("repeat", e.getRepeat());
        return row;
    }

    private Preview previewAdd(ToolInput in) {
        in.defaultTo("lead", "0");
        in.defaultTo("repeat", Recurrence.NONE);
        List<Preview.Line> lines = new ArrayList<>(List.of(
                line("Tên", null, in.require("title")),
                line("Ngày", null, day(in.require("date"))),
                line("Giờ", null, in.require("time")),
                line("Nhắc", null, lead(in.text("lead"))),
                line("Lặp", null, repeat(in.text("repeat"))),
                line("Ghi chú", null, note(in.text("note")))));
        // Part of the snapshot: a card that did not warn goes stale once its reminder moment passes.
        String target = warnIfSilent(lines, in.text("date"), in.text("time"), in.text("lead"), in.text("repeat"));
        return new Preview("Thêm sự kiện", lines, target);
    }

    private Preview previewUpdate(ToolInput in) {
        CalendarEvent e = calendar.get(in.id("event_id"));
        CalendarService.Draft before = draft(e);
        CalendarService.Draft after = merged(in);
        List<Preview.Line> lines = new ArrayList<>(List.of(
                line("Tên", before.title(), after.title()),
                line("Ngày", day(before.date()), day(after.date())),
                line("Giờ", before.time(), after.time()),
                line("Nhắc", lead(before.lead()), lead(after.lead())),
                line("Lặp", repeat(before.repeat()), repeat(after.repeat())),
                line("Ghi chú", before.note(), after.note() == null && before.note() != null ? "(bỏ)" : after.note())));
        boolean replanned = !before.date().equals(after.date()) || !before.time().equals(after.time())
                || !before.lead().equals(after.lead()) || !before.repeat().equals(after.repeat());
        String silent = replanned ? warnIfSilent(lines, after.date(), after.time(), after.lead(), after.repeat()) : "";
        boolean series = !Recurrence.NONE.equals(e.getRepeat());
        return new Preview(series ? "Sửa sự kiện lặp (cả chuỗi)" : "Sửa sự kiện", lines, snapshot(e) + silent);
    }

    private Preview previewDelete(ToolInput in) {
        CalendarEvent e = calendar.get(in.id("event_id"));
        CalendarService.Draft d = draft(e);
        boolean series = !Recurrence.NONE.equals(e.getRepeat());
        return new Preview(series ? "Xóa sự kiện lặp (cả chuỗi)" : "Xóa sự kiện", List.of(
                line("Tên", d.title(), null),
                line(series ? "Buổi đầu" : "Ngày", day(d.date()), null),
                line("Giờ", d.time(), null),
                line("Lặp", repeat(d.repeat()), null),
                line("Ghi chú", d.note(), null)), snapshot(e));
    }

    /** The event as it is, with what the model asked to change laid over it. */
    private CalendarService.Draft merged(ToolInput in) {
        CalendarService.Draft now = draft(calendar.get(in.id("event_id")));
        return new CalendarService.Draft(
                Objects.requireNonNullElse(in.text("title"), now.title()),
                Objects.requireNonNullElse(in.text("date"), now.date()),
                Objects.requireNonNullElse(in.text("time"), now.time()),
                in.text("note") == null ? now.note() : note(in.text("note")),
                Objects.requireNonNullElse(in.text("lead"), now.lead()),
                Objects.requireNonNullElse(in.text("repeat"), now.repeat()));
    }

    private static CalendarService.Draft draft(CalendarEvent e) {
        ZonedDateTime start = local(e.getStartsAt());
        return new CalendarService.Draft(e.getTitle(), start.toLocalDate().toString(), HOUR.format(start), e.getNote(),
                String.valueOf(e.getLeadMinutes()), e.getRepeat());
    }

    /**
     * A one-off whose reminder moment has passed is saved but never reminds; the card says so.
     *
     * @return what to add to the card's snapshot: non-empty when it carries that warning
     */
    private String warnIfSilent(List<Preview.Line> lines, String date, String time, String lead, String repeat) {
        if (!Recurrence.NONE.equals(repeat)) {
            return "";
        }
        try {
            Instant remindAt = LocalDate.parse(date).atTime(java.time.LocalTime.parse(time))
                    .atZone(CalendarService.LOCAL_ZONE).toInstant().minusSeconds(60L * Integer.parseInt(lead));
            if (remindAt.isBefore(Instant.now(clock))) {
                lines.add(line("Lưu ý", null, "Giờ nhắc đã qua, sẽ không nhắc"));
                return "|silent";
            }
        } catch (DateTimeParseException | NumberFormatException e) {
            // the service refuses these by name right after
        }
        return "";
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(CalendarService.LOCAL_ZONE));
    }

    private static ZonedDateTime local(Instant at) {
        return at.atZone(CalendarService.LOCAL_ZONE);
    }

    private static String snapshot(CalendarEvent e) {
        return String.join("|", e.getTitle(), e.getStartsAt().toString(), Objects.toString(e.getNote(), ""),
                String.valueOf(e.getLeadMinutes()), e.getRepeat());
    }

    private static String note(String raw) {
        return NO_NOTE.equals(raw) ? null : raw;
    }

    private static String day(String iso) {
        try {
            return DAY.format(LocalDate.parse(iso));
        } catch (DateTimeParseException e) {
            return iso;
        }
    }

    private static String lead(String minutes) {
        return switch (minutes) {
            case "0" -> "Đúng giờ";
            case "60" -> "Trước 1 giờ";
            case "1440" -> "Trước 1 ngày";
            default -> "Trước " + minutes + " phút";
        };
    }

    private static String repeat(String kind) {
        return switch (kind) {
            case "daily" -> "Hằng ngày";
            case "weekly" -> "Hằng tuần";
            case "monthly" -> "Hằng tháng";
            case "none" -> "Không lặp";
            default -> kind;
        };
    }

    private static Preview.Line line(String label, String before, String after) {
        return new Preview.Line(label, before, after);
    }
}
