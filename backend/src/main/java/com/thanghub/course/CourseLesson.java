package com.thanghub.course;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A lesson of a child course: a title and its parts in order. What is learnt sits in the parts. */
@Entity
@Table(name = "crs_lesson")
class CourseLesson {
    @Id
    private UUID id;

    @Column(name = "course_id", nullable = false)
    private UUID courseId;

    /** Order in the course, from 1. */
    @Column(nullable = false)
    private int position;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CourseLesson() {}

    CourseLesson(UUID id, UUID courseId, int position, String title, Instant createdAt) {
        this.id = id;
        this.courseId = courseId;
        this.position = position;
        this.title = title;
        this.createdAt = createdAt;
    }

    void rename(String title) {
        this.title = title;
    }

    void move(int position) {
        this.position = position;
    }

    UUID getId() { return id; }
    UUID getCourseId() { return courseId; }
    int getPosition() { return position; }
    String getTitle() { return title; }
    Instant getCreatedAt() { return createdAt; }
}
