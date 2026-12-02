package com.thanghub.expense;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** An amount the owner set aside for a goal. */
@Entity
@Table(name = "expense_goal_deposit")
class GoalDeposit {
    @Id
    private UUID id;

    @Column(name = "goal_id", nullable = false)
    private UUID goalId;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected GoalDeposit() {}

    GoalDeposit(UUID id, UUID goalId, BigDecimal amount, Instant createdAt) {
        this.id = id;
        this.goalId = goalId;
        this.amount = amount;
        this.createdAt = createdAt;
    }

    void setAmount(BigDecimal amount) { this.amount = amount; }

    UUID getId() { return id; }
    UUID getGoalId() { return goalId; }
    BigDecimal getAmount() { return amount; }
    Instant getCreatedAt() { return createdAt; }
}
