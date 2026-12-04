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

    /** Free text the owner types; the list of categories is whatever the books carry. */
    @Column(length = 50)
    private String category;

    /** Where the PDF is in the file store; null (with name and size) when the book has none. */
    @Column(name = "file_key", length = 200)
    private String fileKey;

    @Column(name = "file_name", length = 255)
    private String fileName;

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "last_page")
    private Integer lastPage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Book() {}

    Book(UUID id, String title, String author, String status, String note, String category, Instant createdAt) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.status = status;
        this.note = note;
        this.category = category;
        this.createdAt = createdAt;
    }

    void update(String title, String author, String status, String note, String category) {
        this.title = title;
        this.author = author;
        this.status = status;
        this.note = note;
        this.category = category;
    }

    /** A new file starts again from the first page. */
    void attach(String key, String name, long size) {
        this.fileKey = key;
        this.fileName = name;
        this.fileSize = size;
        this.lastPage = null;
    }

    String getFileKey() { return fileKey; }
    String getFileName() { return fileName; }
    Long getFileSize() { return fileSize; }
    Integer getLastPage() { return lastPage; }
    UUID getId() { return id; }
    String getTitle() { return title; }
    String getAuthor() { return author; }
    String getStatus() { return status; }
    String getNote() { return note; }
    String getCategory() { return category; }
    Instant getCreatedAt() { return createdAt; }
}
