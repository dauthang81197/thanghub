package com.thanghub.course;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One part of a lesson, what is learnt: a video and a fill-in-the-blanks exercise, both optional. */
@Entity
@Table(name = "crs_part")
class CoursePart {
    @Id
    private UUID id;

    @Column(name = "lesson_id", nullable = false)
    private UUID lessonId;

    /** Order in the lesson, from 1. */
    @Column(nullable = false)
    private int position;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "video_key", length = 200)
    private String videoKey;

    @Column(name = "video_name", length = 255)
    private String videoName;

    @Column(name = "video_size")
    private Long videoSize;

    /** The instruction above the exercise, such as "Fill in the blanks with what you hear." */
    @Column(name = "exercise_title", length = 300)
    private String exerciseTitle;

    /** The text with its blanks written {@code [[answer]]}; see {@link GapFill}. */
    @Column(name = "exercise_text", columnDefinition = "text")
    private String exerciseText;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CoursePart() {}

    CoursePart(UUID id, UUID lessonId, int position, String title, String exerciseTitle, String exerciseText,
            Instant createdAt) {
        this.id = id;
        this.lessonId = lessonId;
        this.position = position;
        this.title = title;
        this.exerciseTitle = exerciseTitle;
        this.exerciseText = exerciseText;
        this.createdAt = createdAt;
    }

    void update(String title, String exerciseTitle, String exerciseText) {
        this.title = title;
        this.exerciseTitle = exerciseTitle;
        this.exerciseText = exerciseText;
    }

    void move(int position) {
        this.position = position;
    }

    void video(String key, String name, long size) {
        this.videoKey = key;
        this.videoName = name;
        this.videoSize = size;
    }

    UUID getId() { return id; }
    UUID getLessonId() { return lessonId; }
    int getPosition() { return position; }
    String getTitle() { return title; }
    String getVideoKey() { return videoKey; }
    String getVideoName() { return videoName; }
    Long getVideoSize() { return videoSize; }
    String getExerciseTitle() { return exerciseTitle; }
    String getExerciseText() { return exerciseText; }
    Instant getCreatedAt() { return createdAt; }
}
