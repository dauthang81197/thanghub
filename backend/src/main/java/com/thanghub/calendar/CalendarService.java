package com.thanghub.calendar;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.reminder.ReminderFirstDelivered;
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
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.event.EventListener;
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
    /** A month grid shows six weeks; two months leave room. */
    private static final int MAX_RANGE_DAYS = 62;

    /** Every field is text so a wrong one is reported by name. Date and time are Vietnam local. */
    record Draft(String title, String date, String time, String note, String lead, String repeat) {}

    /** One time an event happens; {@code at} differs from the event's start within a series. */
    record Occurrence(CalendarEvent event, Instant at) {}

    private record Values(String title, Instant startsAt, String note, int lead, String repeat) {}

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
        Values v = check(draft);
        CalendarEvent event = events.save(new CalendarEvent(
                UuidV7.next(), v.title(), v.startsAt(), v.note(), v.lead(), v.repeat(), Instant.now(clock)));
        plan(event, null);
        return event;
    }

    /** Changes the event, for a series every time of it. Reminders already showing stay. */
    @Transactional
    CalendarEvent update(UUID id, Draft draft) {
        Values v = check(draft);
        CalendarEvent event = locked(id);
        boolean timeChanged = !event.getStartsAt().equals(v.startsAt())
                || event.getLeadMinutes() != v.lead()
                || !event.getRepeat().equals(v.repeat());
        boolean stillPlanned = false;
        if (timeChanged) {
            reminders.cancel(REMINDER_SOURCE, id);
        } else {
            // only words changed: a snoozed or waiting reminder keeps its time
            stillPlanned = reminders.retitle(REMINDER_SOURCE, id, v.title());
        }
        event.change(v.title(), v.startsAt(), v.note(), v.lead(), v.repeat());
        if (!stillPlanned) {
            plan(event, null);
        }
        return event;
    }

    @Transactional
    void delete(UUID id) {
        CalendarEvent event = locked(id);
        reminders.cancel(REMINDER_SOURCE, id);
        events.delete(event);
    }

    /** One event or series, held until the transaction ends so what is previewed is what gets changed. */
    @Transactional
    CalendarEvent get(UUID id) {
        return locked(id);
    }

    /** Every event and series, by first date. */
    List<CalendarEvent> all() {
        return events.findAll().stream()
                .sorted(Comparator.comparing(CalendarEvent::getStartsAt).thenComparing(CalendarEvent::getTitle))
                .toList();
    }

    /** What happens from now to 30 days ahead, soonest first. */
    List<Occurrence> upcoming() {
        Instant now = Instant.now(clock);
        return occurrences(now, now.plus(UPCOMING));
    }

    /** What happens on the Vietnam days {@code from} to {@code to}, both included, soonest first. */
    List<Occurrence> between(String from, String to) {
        LocalDate first = date(from, "from");
        LocalDate last = date(to, "to");
        if (last.isBefore(first) || ChronoUnit.DAYS.between(first, last) >= MAX_RANGE_DAYS) {
            throw ApiProblem.badRequest("to", "Khoảng ngày phải từ 1 đến " + MAX_RANGE_DAYS + " ngày");
        }
        return occurrences(first.atStartOfDay(LOCAL_ZONE).toInstant(), last.plusDays(1).atStartOfDay(LOCAL_ZONE).toInstant());
    }

    private List<Occurrence> occurrences(Instant from, Instant to) {
        return events.happeningBetween(from, to).stream()
                .flatMap(e -> Recurrence.between(e.getStartsAt(), e.getRepeat(), from, to).stream()
                        .map(at -> new Occurrence(e, at)))
                .sorted(Comparator.comparing(Occurrence::at).thenComparing(o -> o.event().getTitle()))
                .toList();
    }

    /** A series reminder has shown: plan the one for the next time that can still be reminded of. */
    @EventListener
    void planNext(ReminderFirstDelivered shown) {
        if (!REMINDER_SOURCE.equals(shown.sourceType())) {
            return;
        }
        events.findUnlocked(shown.sourceId())
                .filter(e -> !Recurrence.NONE.equals(e.getRepeat()))
                .ifPresent(e -> plan(e, shown.eventAt()));
    }

    /**
     * Plans the one waiting reminder: for the first time whose reminder moment has not passed,
     * and later than {@code after} when given. Times missed while the app was down are skipped.
     */
    private void plan(CalendarEvent event, Instant after) {
        Duration lead = Duration.ofMinutes(event.getLeadMinutes());
        Instant from = Instant.now(clock).plus(lead);
        if (after != null && !after.isBefore(from)) {
            from = after.plusSeconds(1);
        }
        Recurrence.firstFrom(event.getStartsAt(), event.getRepeat(), from).ifPresent(at ->
                reminders.schedule(REMINDER_SOURCE, event.getId(), event.getTitle(), at, at.minus(lead)));
    }

    /** The scan is held off first, or it would skip a row held here and a rolled-back hold would end the series. */
    private CalendarEvent locked(UUID id) {
        reminders.holdDelivery();
        return events.findForUpdate(id).orElseThrow(() -> ApiProblem.notFound("Sự kiện này không còn nữa"));
    }

    private static Values check(Draft draft) {
        String title = draft.title() == null ? "" : draft.title().trim();
        if (title.isEmpty()) {
            throw ApiProblem.badRequest("title", "Tên sự kiện không được để trống");
        }
        if (title.length() > MAX_TITLE) {
            throw ApiProblem.badRequest("title", "Tên sự kiện tối đa " + MAX_TITLE + " ký tự");
        }
        Instant startsAt = LocalDateTime.of(date(draft.date(), "date"), time(draft.time())).atZone(LOCAL_ZONE).toInstant();
        String note = draft.note() == null || draft.note().isBlank() ? null : draft.note().trim();
        if (note != null && note.length() > MAX_NOTE) {
            throw ApiProblem.badRequest("note", "Ghi chú tối đa " + MAX_NOTE + " ký tự");
        }
        String lead = draft.lead() == null || draft.lead().isBlank() ? "0" : draft.lead().trim();
        if (!LEADS.contains(lead)) {
            throw ApiProblem.badRequest("lead", "Mức nhắc phải là 0, 10, 30, 60 hoặc 1440 phút");
        }
        String repeat = draft.repeat() == null || draft.repeat().isBlank() ? Recurrence.NONE : draft.repeat().trim();
        if (!Recurrence.KINDS.contains(repeat)) {
            throw ApiProblem.badRequest("repeat", "Kiểu lặp phải là không lặp, hằng ngày, hằng tuần hoặc hằng tháng");
        }
        return new Values(title, startsAt, note, Integer.parseInt(lead), repeat);
    }

    private static LocalDate date(String raw, String field) {
        try {
            LocalDate d = LocalDate.parse(raw == null ? "" : raw.trim());
            if (d.getYear() < 2000 || d.getYear() > 2200) {
                throw ApiProblem.badRequest(field, "Ngày nằm ngoài khoảng 2000-2200");
            }
            return d;
        } catch (DateTimeParseException e) {
            throw ApiProblem.badRequest(field, "Ngày phải có dạng YYYY-MM-DD");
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
