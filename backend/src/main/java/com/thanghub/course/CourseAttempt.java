package com.thanghub.course;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One time the exercise of a lesson was handed in. */
@Entity
@Table(name = "crs_attempt")
class CourseAttempt {
    @Id
    private UUID id;

    @Column(name = "lesson_id", nullable = false)
    private UUID lessonId;

    @Column(nullable = false)
    private int score;

    @Column(nullable = false)
    private int total;

    /** A JSON array of what was typed in each blank. */
    @Column(nullable = false, columnDefinition = "text")
    private String answers;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CourseAttempt() {}

    CourseAttempt(UUID id, UUID lessonId, int score, int total, String answers, Instant createdAt) {
        this.id = id;
        this.lessonId = lessonId;
        this.score = score;
        this.total = total;
        this.answers = answers;
        this.createdAt = createdAt;
    }

    UUID getLessonId() { return lessonId; }
    int getScore() { return score; }
    int getTotal() { return total; }
}
