package com.thanghub.expense;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Wanted income "from this month on"; a null amount cancels it. */
@Entity
@Table(name = "expense_income_target")
class IncomeTarget {
    @Id
    private UUID id;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IncomeTarget() {}

    IncomeTarget(UUID id, LocalDate effectiveFrom, BigDecimal amount, Instant createdAt) {
        this.id = id;
        this.effectiveFrom = effectiveFrom;
        this.amount = amount;
        this.createdAt = createdAt;
    }

    void setAmount(BigDecimal amount) { this.amount = amount; }

    LocalDate getEffectiveFrom() { return effectiveFrom; }
    BigDecimal getAmount() { return amount; }
}
