package com.thanghub.core.reminder;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * One thing to remind the owner of, created by any module and identified by its source.
 * {@code firstDeliveredAt} is when the server made it show, not when a browser drew it; OKR-3 measures that.
 */
@Entity
@Table(name = "core_reminder")
public class Reminder {
    @Id
    private UUID id;

    @Column(name = "source_type", nullable = false, length = 40)
    private String sourceType;

    @Column(name = "source_id", nullable = false)
    private UUID sourceId;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(name = "event_at", nullable = false)
    private Instant eventAt;

    @Column(name = "due_at", nullable = false)
    private Instant dueAt;

    @Column(name = "next_at", nullable = false)
    private Instant nextAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "first_delivered_at")
    private Instant firstDeliveredAt;

    @Column(name = "seen_at")
    private Instant seenAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Reminder() {}

    Reminder(UUID id, String sourceType, UUID sourceId, String title, Instant eventAt, Instant dueAt, Instant createdAt) {
        this.id = id;
        this.sourceType = sourceType;
        this.sourceId = sourceId;
        this.title = title;
        this.eventAt = eventAt;
        this.dueAt = dueAt;
        this.nextAt = dueAt;
        this.createdAt = createdAt;
    }

    /** @return whether this is the first time it shows */
    boolean delivered(Instant now) {
        deliveredAt = now;
        if (firstDeliveredAt != null) {
            return false;
        }
        firstDeliveredAt = now;
        return true;
    }

    void snooze(Instant until) {
        nextAt = until;
        deliveredAt = null;
    }

    void seen(Instant now) {
        seenAt = now;
    }

    boolean isShowing() {
        return deliveredAt != null && seenAt == null;
    }

    public UUID getId() { return id; }
    public String getSourceType() { return sourceType; }
    public UUID getSourceId() { return sourceId; }
    public String getTitle() { return title; }
    public Instant getEventAt() { return eventAt; }
    public Instant getDueAt() { return dueAt; }
    public Instant getDeliveredAt() { return deliveredAt; }
}
