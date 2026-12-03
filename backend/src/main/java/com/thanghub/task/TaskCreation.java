package com.thanghub.task;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** That a task was created, kept after the task is deleted (days with new records, OKR-1). */
@Entity
@Table(name = "task_creation")
public class TaskCreation {
    @Id
    @Column(name = "task_id")
    private UUID taskId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TaskCreation() {}

    TaskCreation(UUID taskId, Instant createdAt) {
        this.taskId = taskId;
        this.createdAt = createdAt;
    }
}
