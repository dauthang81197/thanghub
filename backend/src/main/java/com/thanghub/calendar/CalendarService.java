package com.thanghub.calendar;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.reminder.ReminderService;
import com.thanghub.core.web.ApiProblem;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CalendarService {
    static final ZoneId LOCAL_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    static final String REMINDER_SOURCE = "calendar.event";
    static final Duration UPCOMING = Duration.ofDays(30);
    private static final Set<String> LEADS = Set.of("0", "10", "30", "60", "1440");
    private static final int MAX_TITLE = 300;
    private static final int MAX_NOTE = 5000;

    /** Every field is text so a wrong one is reported by name. Date and time are Vietnam local. */
    record Draft(String title, String date, String time, String note, String lead) {}

    private final CalendarEventRepository events;
    private final ReminderService reminders;
    private final Clock clock;

    CalendarService(CalendarEventRepository events, ReminderService reminders, Clock clock) {
        this.events = events;
        this.reminders = reminders;
        this.clock = clock;
    }

    @Transactional
    CalendarEvent create(Draft draft) {
        String title = draft.title() == null ? "" : draft.title().trim();
        if (title.isEmpty()) {
            throw ApiProblem.badRequest("title", "Tên sự kiện không được để trống");
        }
        if (title.length() > MAX_TITLE) {
            throw ApiProblem.badRequest("title", "Tên sự kiện tối đa " + MAX_TITLE + " ký tự");
        }
        Instant startsAt = LocalDateTime.of(date(draft.date()), time(draft.time())).atZone(LOCAL_ZONE).toInstant();
        String note = draft.note() == null || draft.note().isBlank() ? null : draft.note().trim();
        if (note != null && note.length() > MAX_NOTE) {
            throw ApiProblem.badRequest("note", "Ghi chú tối đa " + MAX_NOTE + " ký tự");
        }
        String lead = draft.lead() == null || draft.lead().isBlank() ? "0" : draft.lead().trim();
        if (!LEADS.contains(lead)) {
            throw ApiProblem.badRequest("lead", "Mức nhắc phải là 0, 10, 30, 60 hoặc 1440 phút");
        }
        int minutes = Integer.parseInt(lead);
        CalendarEvent event = events.save(
                new CalendarEvent(UuidV7.next(), title, startsAt, note, minutes, Instant.now(clock)));
        reminders.schedule(REMINDER_SOURCE, event.getId(), title, startsAt, startsAt.minus(Duration.ofMinutes(minutes)));
        return event;
    }

    /** Events from now to 30 days ahead, soonest first. */
    List<CalendarEvent> upcoming() {
        Instant now = Instant.now(clock);
        return events.findByStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAscTitleAsc(now, now.plus(UPCOMING));
    }

    private static LocalDate date(String raw) {
        try {
            LocalDate d = LocalDate.parse(raw == null ? "" : raw.trim());
            if (d.getYear() < 2000 || d.getYear() > 2200) {
                throw ApiProblem.badRequest("date", "Ngày nằm ngoài khoảng 2000-2200");
            }
            return d;
        } catch (DateTimeParseException e) {
            throw ApiProblem.badRequest("date", "Ngày phải có dạng YYYY-MM-DD");
        }
    }

    private static LocalTime time(String raw) {
        String t = raw == null ? "" : raw.trim();
        if (!t.matches("\\d{2}:\\d{2}")) {
            throw ApiProblem.badRequest("time", "Giờ phải có dạng HH:mm");
        }
        try {
            return LocalTime.parse(t);
        } catch (DateTimeParseException e) {
            throw ApiProblem.badRequest("time", "Giờ phải có dạng HH:mm");
        }
    }
}
