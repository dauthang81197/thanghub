package com.thanghub.core.reminder;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reminders")
class ReminderController {
    record ReminderView(UUID id, String title, Instant eventAt, Instant dueAt) {}

    private final ReminderService service;

    ReminderController(ReminderService service) {
        this.service = service;
    }

    @GetMapping
    List<ReminderView> showing() {
        return service.showing().stream()
                .map(r -> new ReminderView(r.getId(), r.getTitle(), r.getEventAt(), r.getDueAt()))
                .toList();
    }

    @PostMapping("/{id}/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void seen(@PathVariable UUID id) {
        service.markSeen(id);
    }

    @PostMapping("/{id}/snooze")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void snooze(@PathVariable UUID id) {
        service.snooze(id);
    }
}
