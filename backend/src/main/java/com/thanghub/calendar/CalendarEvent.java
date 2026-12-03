package com.thanghub.calendar;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One event, or a series of them starting at {@code startsAt}. Occurrences are worked out, not stored. */
@Entity
@Table(name = "cal_event")
public class CalendarEvent {
    @Id
    private UUID id;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(columnDefinition = "text")
    private String note;

    @Column(name = "lead_minutes", nullable = false)
    private int leadMinutes;

    @Column(name = "repeat_kind", nullable = false, length = 10)
    private String repeat;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CalendarEvent() {}

    CalendarEvent(UUID id, String title, Instant startsAt, String note, int leadMinutes, String repeat, Instant createdAt) {
        this.id = id;
        this.createdAt = createdAt;
        change(title, startsAt, note, leadMinutes, repeat);
    }

    void change(String title, Instant startsAt, String note, int leadMinutes, String repeat) {
        this.title = title;
        this.startsAt = startsAt;
        this.note = note;
        this.leadMinutes = leadMinutes;
        this.repeat = repeat;
    }

    UUID getId() { return id; }
    String getTitle() { return title; }
    Instant getStartsAt() { return startsAt; }
    String getNote() { return note; }
    int getLeadMinutes() { return leadMinutes; }
    String getRepeat() { return repeat; }
}
