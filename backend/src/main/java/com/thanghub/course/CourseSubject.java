package com.thanghub.course;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A subject (môn học): the top of the tree, holding parent courses. */
@Entity
@Table(name = "crs_subject")
class CourseSubject {
    @Id
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CourseSubject() {}

    CourseSubject(UUID id, String name, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.createdAt = createdAt;
    }

    void rename(String name) {
        this.name = name;
    }

    UUID getId() { return id; }
    String getName() { return name; }
    Instant getCreatedAt() { return createdAt; }
}
