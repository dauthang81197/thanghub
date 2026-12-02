package com.thanghub.expense;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** A budget "from this month on"; a null amount cancels it from that month. */
@Entity
@Table(name = "expense_budget")
class Budget {
    @Id
    private UUID id;

    /** Null is the budget for the whole month. */
    @Column(name = "category_id")
    private UUID categoryId;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Budget() {}

    Budget(UUID id, UUID categoryId, LocalDate effectiveFrom, BigDecimal amount, Instant createdAt) {
        this.id = id;
        this.categoryId = categoryId;
        this.effectiveFrom = effectiveFrom;
        this.amount = amount;
        this.createdAt = createdAt;
    }

    void setAmount(BigDecimal amount) { this.amount = amount; }

    UUID getCategoryId() { return categoryId; }
    LocalDate getEffectiveFrom() { return effectiveFrom; }
    BigDecimal getAmount() { return amount; }
}
