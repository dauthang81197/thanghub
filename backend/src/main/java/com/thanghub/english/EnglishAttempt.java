package com.thanghub.english;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One time the quiz of a lesson was handed in, with the score it earned. */
@Entity
@Table(name = "eng_attempt")
class EnglishAttempt {
    @Id
    private UUID id;

    @Column(name = "lesson_id", nullable = false)
    private UUID lessonId;

    @Column(nullable = false)
    private int score;

    @Column(nullable = false)
    private int total;

    @Column(nullable = false)
    private boolean passed;

    /** A JSON array of the chosen option numbers. */
    @Column(nullable = false, columnDefinition = "text")
    private String answers;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected EnglishAttempt() {}

    EnglishAttempt(UUID id, UUID lessonId, int score, int total, boolean passed, String answers, Instant createdAt) {
        this.id = id;
        this.lessonId = lessonId;
        this.score = score;
        this.total = total;
        this.passed = passed;
        this.answers = answers;
        this.createdAt = createdAt;
    }

    UUID getLessonId() { return lessonId; }

    int getScore() { return score; }

    int getTotal() { return total; }

    boolean isPassed() { return passed; }
}
