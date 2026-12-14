package com.thanghub.course;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * A course the owner made. A parent course (no {@code parentId}) holds child courses and is grouped on the page by
 * its free-text level; a child course holds lessons.
 */
@Entity
@Table(name = "crs_course")
class Course {
    @Id
    private UUID id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 60)
    private String level;

    @Column(columnDefinition = "text")
    private String description;

    /** Where the cover image is in the file store; null when the course has none. */
    @Column(name = "cover_key", length = 200)
    private String coverKey;

    /** The subject of a parent course; null for a child, which belongs to its parent's. */
    @Column(name = "subject_id")
    private UUID subjectId;

    /** The parent course; null for a parent itself. Only two levels exist. */
    @Column(name = "parent_id")
    private UUID parentId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Course() {}

    Course(UUID id, UUID parentId, UUID subjectId, String title, String level, String description, Instant createdAt) {
        this.id = id;
        this.subjectId = subjectId;
        this.parentId = parentId;
        this.title = title;
        this.level = level;
        this.description = description;
        this.createdAt = createdAt;
    }

    void update(UUID subjectId, String title, String level, String description) {
        this.subjectId = subjectId;
        this.title = title;
        this.level = level;
        this.description = description;
    }

    void cover(String key) {
        this.coverKey = key;
    }

    UUID getId() { return id; }
    UUID getParentId() { return parentId; }
    UUID getSubjectId() { return subjectId; }
    String getTitle() { return title; }
    String getLevel() { return level; }
    String getDescription() { return description; }
    String getCoverKey() { return coverKey; }
    Instant getCreatedAt() { return createdAt; }
}
