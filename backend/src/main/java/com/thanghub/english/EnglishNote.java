package com.thanghub.english;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** What the owner wrote about the mistakes to practise. {@code createdAt} counts the day as one with a record. */
@Entity
@Table(name = "eng_note")
class EnglishNote {
    static final String PROCESSING = "processing";
    static final String DONE = "done";
    static final String FAILED = "failed";
    static final String EMPTY = "empty";

    @Id
    private UUID id;

    @Column(name = "body", nullable = false, columnDefinition = "text")
    private String body;

    @Column(nullable = false, length = 12)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected EnglishNote() {}

    EnglishNote(UUID id, String body, Instant createdAt) {
        this.id = id;
        this.body = body;
        this.status = PROCESSING;
        this.createdAt = createdAt;
    }

    UUID getId() { return id; }

    String getBody() { return body; }

    String getStatus() { return status; }

    Instant getCreatedAt() { return createdAt; }

    void setStatus(String status) { this.status = status; }
}
