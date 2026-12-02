package com.thanghub.expense;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One income or expense. {@code createdAt} is when it was recorded, not the date it is about. */
@Entity
@Table(name = "expense_entry")
public class ExpenseEntry {
    @Id
    private UUID id;

    @Column(nullable = false, length = 10)
    private String kind;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "occurred_on", nullable = false)
    private LocalDate occurredOn;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(length = 500)
    private String note;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ExpenseEntry() {}

    ExpenseEntry(UUID id, String kind, BigDecimal amount, LocalDate occurredOn, UUID categoryId, String note,
            Instant createdAt) {
        this.id = id;
        this.kind = kind;
        this.amount = amount;
        this.currency = "VND";
        this.occurredOn = occurredOn;
        this.categoryId = categoryId;
        this.note = note;
        this.createdAt = createdAt;
    }

    void update(String kind, BigDecimal amount, LocalDate occurredOn, UUID categoryId, String note) {
        this.kind = kind;
        this.amount = amount;
        this.occurredOn = occurredOn;
        this.categoryId = categoryId;
        this.note = note;
    }

    UUID getId() { return id; }
    String getKind() { return kind; }
    BigDecimal getAmount() { return amount; }
    String getCurrency() { return currency; }
    LocalDate getOccurredOn() { return occurredOn; }
    UUID getCategoryId() { return categoryId; }
    String getNote() { return note; }
    Instant getCreatedAt() { return createdAt; }
}
