package com.thanghub.english;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Free text about words learnt; the cards come out of it. */
@Entity
@Table(name = "eng_vocab_note")
class VocabNote {
    static final String PROCESSING = "processing";
    static final String DONE = "done";
    static final String FAILED = "failed";
    static final String EMPTY = "empty";

    @Id
    private UUID id;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    @Column(nullable = false, length = 12)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected VocabNote() {}

    VocabNote(UUID id, String body, Instant createdAt) {
        this.id = id;
        this.body = body;
        this.status = PROCESSING;
        this.createdAt = createdAt;
    }

    UUID getId() { return id; }

    String getBody() { return body; }

    String getStatus() { return status; }

    void setStatus(String status) { this.status = status; }

    Instant getCreatedAt() { return createdAt; }
}
