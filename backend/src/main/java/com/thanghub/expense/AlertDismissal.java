package com.thanghub.expense;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** An alert the owner hid, for one month, scope and level. */
@Entity
@Table(name = "expense_alert_dismissal")
class AlertDismissal {
    @Id
    private UUID id;

    @Column(nullable = false, length = 7)
    private String month;

    @Column(nullable = false, length = 40)
    private String scope;

    @Column(nullable = false, length = 10)
    private String level;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AlertDismissal() {}

    AlertDismissal(UUID id, String month, String scope, String level, Instant createdAt) {
        this.id = id;
        this.month = month;
        this.scope = scope;
        this.level = level;
        this.createdAt = createdAt;
    }
}
