package com.thanghub.course;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A document attached to a lesson: a title and the id of a Google Drive file, opened on Drive. */
@Entity
@Table(name = "crs_lesson_file")
class CourseLessonFile {
    @Id
    private UUID id;

    @Column(name = "lesson_id", nullable = false)
    private UUID lessonId;

    /** Order in the lesson, from 1. */
    @Column(nullable = false)
    private int position;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "drive_id", nullable = false, length = 100)
    private String driveId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CourseLessonFile() {}

    CourseLessonFile(UUID id, UUID lessonId, int position, String title, String driveId, Instant createdAt) {
        this.id = id;
        this.lessonId = lessonId;
        this.position = position;
        this.title = title;
        this.driveId = driveId;
        this.createdAt = createdAt;
    }

    void update(String title, String driveId) {
        this.title = title;
        this.driveId = driveId;
    }

    UUID getId() { return id; }
    UUID getLessonId() { return lessonId; }
    int getPosition() { return position; }
    String getTitle() { return title; }
    String getDriveId() { return driveId; }
    Instant getCreatedAt() { return createdAt; }
}
