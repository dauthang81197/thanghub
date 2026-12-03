package com.thanghub.calendar;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One event at one moment. */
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

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CalendarEvent() {}

    CalendarEvent(UUID id, String title, Instant startsAt, String note, int leadMinutes, Instant createdAt) {
        this.id = id;
        this.title = title;
        this.startsAt = startsAt;
        this.note = note;
        this.leadMinutes = leadMinutes;
        this.createdAt = createdAt;
    }

    UUID getId() { return id; }
    String getTitle() { return title; }
    Instant getStartsAt() { return startsAt; }
    String getNote() { return note; }
    int getLeadMinutes() { return leadMinutes; }
}
