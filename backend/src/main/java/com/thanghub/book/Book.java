package com.thanghub.book;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One book to read. {@code createdAt} is when it was added. */
@Entity
@Table(name = "book_book")
public class Book {
    @Id
    private UUID id;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(length = 200)
    private String author;

    @Column(nullable = false, length = 10)
    private String status;

    @Column(columnDefinition = "text")
    private String note;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Book() {}

    Book(UUID id, String title, String author, String status, String note, Instant createdAt) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.status = status;
        this.note = note;
        this.createdAt = createdAt;
    }

    void update(String title, String author, String status, String note) {
        this.title = title;
        this.author = author;
        this.status = status;
        this.note = note;
    }

    UUID getId() { return id; }
    String getTitle() { return title; }
    String getAuthor() { return author; }
    String getStatus() { return status; }
    String getNote() { return note; }
    Instant getCreatedAt() { return createdAt; }
}
