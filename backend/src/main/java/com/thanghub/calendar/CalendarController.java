package com.thanghub.calendar;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/calendar/events")
class CalendarController {
    record EventBody(String title, String date, String time, String note, String lead, String repeat) {}

    /**
     * One time an event happens: {@code date}, {@code time} and {@code startsAt} are of that time,
     * {@code startDate} is the first date of its series. All local values are Vietnam time already.
     */
    record EventView(UUID id, String title, LocalDate date, String time, Instant startsAt, String note, int lead,
            String repeat, LocalDate startDate) {}

    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");

    private final CalendarService service;

    CalendarController(CalendarService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    EventView create(@RequestBody EventBody body) {
        return view(service.create(draft(body)));
    }

    @PutMapping("/{id}")
    EventView update(@PathVariable UUID id, @RequestBody EventBody body) {
        return view(service.update(id, draft(body)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        service.delete(id);
    }

    /** Without a range: the next 30 days. With one (both days included): every time in it, past ones too. */
    @GetMapping
    List<EventView> list(@RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        var found = from == null && to == null ? service.upcoming() : service.between(from, to);
        return found.stream().map(o -> view(o.event(), o.at())).toList();
    }

    private static CalendarService.Draft draft(EventBody b) {
        return new CalendarService.Draft(b.title(), b.date(), b.time(), b.note(), b.lead(), b.repeat());
    }

    private static EventView view(CalendarEvent e) {
        return view(e, e.getStartsAt());
    }

    private static EventView view(CalendarEvent e, Instant at) {
        ZonedDateTime local = at.atZone(CalendarService.LOCAL_ZONE);
        return new EventView(e.getId(), e.getTitle(), local.toLocalDate(), HOUR.format(local), at,
                e.getNote(), e.getLeadMinutes(), e.getRepeat(),
                e.getStartsAt().atZone(CalendarService.LOCAL_ZONE).toLocalDate());
    }
}
