package com.thanghub.expense;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A savings goal; what has been set aside lives in {@link GoalDeposit}. */
@Entity
@Table(name = "expense_goal")
class Goal {
    @Id
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal target;

    private LocalDate deadline;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Goal() {}

    Goal(UUID id, String name, BigDecimal target, LocalDate deadline, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.target = target;
        this.deadline = deadline;
        this.createdAt = createdAt;
    }

    void update(String name, BigDecimal target, LocalDate deadline) {
        this.name = name;
        this.target = target;
        this.deadline = deadline;
    }

    UUID getId() { return id; }
    String getName() { return name; }
    BigDecimal getTarget() { return target; }
    LocalDate getDeadline() { return deadline; }
    Instant getCreatedAt() { return createdAt; }
}
