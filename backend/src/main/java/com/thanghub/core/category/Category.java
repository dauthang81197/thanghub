package com.thanghub.core.category;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A label shared by every module (expenses now, tasks later). */
@Entity
@Table(name = "core_category")
public class Category {
    @Id
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private boolean archived;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Category() {}

    Category(UUID id, String name, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public boolean isArchived() { return archived; }

    void rename(String name) { this.name = name; }
    void setArchived(boolean archived) { this.archived = archived; }
}
