package com.thanghub.core.reminder;

import static com.thanghub.core.assistant.AssistantTool.param;

import com.thanghub.core.assistant.AssistantModule;
import com.thanghub.core.assistant.AssistantTool;
import com.thanghub.core.assistant.Preview;
import com.thanghub.core.assistant.ToolInput;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

/** What the bell offers, offered to the chat: the reminders showing now, to dismiss or snooze. */
@Component
class ReminderAssistant implements AssistantModule {
    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy").withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private final ReminderService reminders;

    ReminderAssistant(ReminderService reminders) {
        this.reminders = reminders;
    }

    @Override
    public String context() {
        return "Nhắc việc: list_reminders cho các nhắc đang hiện trên chuông; chỉ chúng mới đánh dấu đã xem hay hoãn "
                + SNOOZE_MINUTES + " phút được. Muốn được nhắc điều mới thì thêm sự kiện lịch.";
    }

    @Override
    public String queryViews() {
        return "ai.reminders(id, source_type, title, event_at_vietnam, due_at_vietnam, delivered_at_vietnam, "
                + "seen_at_vietnam)";
    }

    @Override
    public List<AssistantTool> tools() {
        return List.of(
                new AssistantTool.Read("list_reminders", "Các nhắc đang hiện trên chuông, chưa xem.", List.of(),
                        in -> reminders.showing().stream().map(r -> {
                            Map<String, Object> row = new LinkedHashMap<>();
                            row.put("reminder_id", r.getId());
                            row.put("title", r.getTitle());
                            row.put("event_at", WHEN.format(r.getEventAt()));
                            return row;
                        }).toList()),
                write("reminder_seen", "Đánh dấu đã xem", in -> reminders.markSeen(in.id("reminder_id"))),
                write("snooze_reminder", "Hoãn nhắc " + SNOOZE_MINUTES + " phút",
                        in -> reminders.snooze(in.id("reminder_id"))));
    }

    private AssistantTool write(String name, String title, Consumer<ToolInput> execute) {
        return new AssistantTool.Write(name, "Đề xuất: " + title + ".",
                List.of(param("reminder_id*", "Mã từ list_reminders")),
                in -> {
                    Reminder r = reminders.showingOne(in.id("reminder_id"));
                    Instant at = r.getEventAt();
                    return new Preview(title, List.of(new Preview.Line("Nhắc", null, r.getTitle()),
                            new Preview.Line("Giờ", null, WHEN.format(at))), r.getTitle() + "|" + at);
                },
                execute);
    }

    private static final long SNOOZE_MINUTES = ReminderService.SNOOZE.toMinutes();
}
