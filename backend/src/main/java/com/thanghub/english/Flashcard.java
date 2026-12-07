package com.thanghub.english;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One word with its Vietnamese meaning and an example sentence. There is no picture yet. */
@Entity
@Table(name = "eng_card")
class Flashcard {
    @Id
    private UUID id;

    @Column(name = "note_id", nullable = false)
    private UUID noteId;

    @Column(nullable = false, length = 200)
    private String word;

    /** How the word is read, in IPA between slashes; empty when it is not known. */
    @Column(nullable = false, length = 200)
    private String ipa;

    @Column(nullable = false, length = 500)
    private String meaning;

    @Column(nullable = false, length = 1000)
    private String example;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Flashcard() {}

    Flashcard(UUID id, UUID noteId, String word, String ipa, String meaning, String example, Instant createdAt) {
        this.id = id;
        this.noteId = noteId;
        this.word = word;
        this.ipa = ipa;
        this.meaning = meaning;
        this.example = example;
        this.createdAt = createdAt;
    }

    void change(String word, String ipa, String meaning, String example) {
        this.word = word;
        this.ipa = ipa;
        this.meaning = meaning;
        this.example = example;
    }

    UUID getId() { return id; }

    UUID getNoteId() { return noteId; }

    String getWord() { return word; }

    String getIpa() { return ipa; }

    String getMeaning() { return meaning; }

    String getExample() { return example; }

    Instant getCreatedAt() { return createdAt; }
}
