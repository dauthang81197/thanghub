package com.thanghub.task;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One task. A start or due moment is stored in UTC; without a time of day it is midnight in Vietnam and the
 * matching {@code hasTime} flag is false.
 */
@Entity
@Table(name = "task_item")
public class TaskItem {
    @Id
    private UUID id;

    @Column(nullable = false, length = 300)
    String title = "";

    @Column(length = 5000)
    String description;

    @Column(name = "status_id", nullable = false)
    UUID statusId;

    @Column(name = "priority_id")
    UUID priorityId;

    @Column(name = "effort_id")
    UUID effortId;

    @Column(name = "type_id")
    UUID typeId;

    @Column(name = "start_at")
    Instant startAt;

    @Column(name = "start_has_time", nullable = false)
    boolean startHasTime;

    @Column(name = "due_at")
    Instant dueAt;

    @Column(name = "due_has_time", nullable = false)
    boolean dueHasTime;

    @Column(name = "project_id")
    UUID projectId;

    /** A goal and an account of that same project. */
    @Column(name = "goal_id")
    UUID goalId;

    @Column(name = "account_id")
    UUID accountId;

    @Column(name = "fb_page_id")
    UUID fbPageId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @ElementCollection
    @CollectionTable(name = "task_item_tag", joinColumns = @JoinColumn(name = "task_id"))
    @Column(name = "option_id", nullable = false)
    Set<UUID> tags = new HashSet<>();

    /** What the task holds in added columns; filled by the service, stored apart. */
    @Transient
    Map<UUID, Object> values = Map.of();

    protected TaskItem() {}

    TaskItem(UUID id, UUID statusId, Instant createdAt) {
        this.id = id;
        this.statusId = statusId;
        this.createdAt = createdAt;
    }

    UUID getId() { return id; }
    Instant getCreatedAt() { return createdAt; }
}
