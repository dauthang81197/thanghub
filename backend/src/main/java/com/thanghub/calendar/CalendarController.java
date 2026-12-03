package com.thanghub.calendar;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/calendar/events")
class CalendarController {
    record EventBody(String title, String date, String time, String note, String lead) {}

    /** {@code date} and {@code time} are already in Vietnam time, so the browser's zone does not matter. */
    record EventView(UUID id, String title, LocalDate date, String time, Instant startsAt, String note, int lead) {}

    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");

    private final CalendarService service;

    CalendarController(CalendarService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    EventView create(@RequestBody EventBody b) {
        return view(service.create(new CalendarService.Draft(b.title(), b.date(), b.time(), b.note(), b.lead())));
    }

    @GetMapping
    List<EventView> upcoming() {
        return service.upcoming().stream().map(CalendarController::view).toList();
    }

    private static EventView view(CalendarEvent e) {
        ZonedDateTime local = e.getStartsAt().atZone(CalendarService.LOCAL_ZONE);
        return new EventView(e.getId(), e.getTitle(), local.toLocalDate(), HOUR.format(local), e.getStartsAt(),
                e.getNote(), e.getLeadMinutes());
    }
}
