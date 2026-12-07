package com.thanghub.english;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One mistake and what the model wrote to practise it; {@code pending} until the content is saved. */
@Entity
@Table(name = "eng_lesson")
class EnglishLesson {
    static final String PENDING = "pending";
    static final String READY = "ready";

    @Id
    private UUID id;

    @Column(name = "note_id", nullable = false)
    private UUID noteId;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false, length = 300)
    private String topic;

    @Column(nullable = false, length = 10)
    private String status;

    @Column(columnDefinition = "text")
    private String explanation;

    @Column(columnDefinition = "text")
    private String formula;

    @Column(columnDefinition = "text")
    private String tips;

    /** A JSON array of {@code {wrong, right}}. */
    @Column(columnDefinition = "text")
    private String examples;

    @Column(name = "session_id")
    private UUID sessionId;

    @Column(name = "task_id")
    private UUID taskId;

    @Column(name = "passed_at")
    private Instant passedAt;

    @Column(nullable = false)
    private boolean regenerating;

    /** Goes up each time the content is written, so a reader can tell that a rewrite really happened. */
    @Column(nullable = false)
    private int version;

    @Column(name = "task_done_at")
    private Instant taskDoneAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected EnglishLesson() {}

    EnglishLesson(UUID id, UUID noteId, int position, String topic, Instant createdAt) {
        this.id = id;
        this.noteId = noteId;
        this.position = position;
        this.topic = topic;
        this.status = PENDING;
        this.createdAt = createdAt;
    }

    void fill(String topic, String explanation, String formula, String tips, String examples) {
        this.topic = topic;
        this.explanation = explanation;
        this.formula = formula;
        this.tips = tips;
        this.examples = examples;
        this.status = READY;
        this.version++;
    }

    UUID getId() { return id; }

    UUID getNoteId() { return noteId; }

    int getPosition() { return position; }

    String getTopic() { return topic; }

    String getStatus() { return status; }

    String getExplanation() { return explanation; }

    String getFormula() { return formula; }

    String getTips() { return tips; }

    String getExamples() { return examples; }

    Instant getPassedAt() { return passedAt; }

    boolean isRegenerating() { return regenerating; }

    int getVersion() { return version; }

    Instant getTaskDoneAt() { return taskDoneAt; }

    UUID getSessionId() { return sessionId; }

    UUID getTaskId() { return taskId; }

    Instant getCreatedAt() { return createdAt; }
}
