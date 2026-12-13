package com.thanghub.english;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One review evening: the lessons gathered for a day and the calendar event that reminds of it. */
@Entity
@Table(name = "eng_session")
class EnglishSession {
    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private LocalDate day;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "event_id")
    private UUID eventId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected EnglishSession() {}

    EnglishSession(UUID id, LocalDate day, Instant startsAt, Instant createdAt) {
        this.id = id;
        this.day = day;
        this.startsAt = startsAt;
        this.createdAt = createdAt;
    }

    UUID getId() { return id; }

    LocalDate getDay() { return day; }

    Instant getStartsAt() { return startsAt; }

    UUID getEventId() { return eventId; }

    void moveTo(LocalDate day, Instant startsAt) {
        this.day = day;
        this.startsAt = startsAt;
    }

    void setEventId(UUID eventId) { this.eventId = eventId; }
}
