package com.thanghub.expense;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

/** The backup of one day; a later one the same day replaces it. */
@Entity
@Table(name = "expense_backup")
class Backup {
    @Id
    private LocalDate day;

    @Column(name = "object_key", nullable = false)
    private String objectKey;

    @Column(nullable = false)
    private String fingerprint;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(nullable = false)
    private int entries;

    protected Backup() {}

    Backup(LocalDate day, String objectKey, String fingerprint, Instant createdAt, long sizeBytes, int entries) {
        this.day = day;
        this.objectKey = objectKey;
        this.fingerprint = fingerprint;
        this.createdAt = createdAt;
        this.sizeBytes = sizeBytes;
        this.entries = entries;
    }

    LocalDate getDay() { return day; }
    String getObjectKey() { return objectKey; }
    String getFingerprint() { return fingerprint; }
    Instant getCreatedAt() { return createdAt; }
    long getSizeBytes() { return sizeBytes; }
    int getEntries() { return entries; }
}
