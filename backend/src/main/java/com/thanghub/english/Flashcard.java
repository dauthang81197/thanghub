package com.thanghub.english;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/** One word with its Vietnamese meaning and an example sentence. There is no picture yet. */
@Entity
@Table(name = "eng_card")
class Flashcard {
    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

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

    private int streak;

    @Column(name = "right_count", nullable = false)
    private int rightCount;

    @Column(name = "wrong_count", nullable = false)
    private int wrongCount;

    @Column(name = "answered_at")
    private Instant answeredAt;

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

    /**
     * A wrong answer ends the run. A right one lengthens it only on a new day (or to start it again): typing a
     * word right three times in one sitting is not remembering it.
     */
    void answered(boolean right, Instant now) {
        if (!right) {
            wrongCount++;
            streak = 0;
        } else {
            rightCount++;
            if (streak == 0 || !day(answeredAt).equals(day(now))) {
                streak++;
            }
        }
        answeredAt = now;
    }

    private static LocalDate day(Instant at) {
        return at.atZone(VIETNAM).toLocalDate();
    }

    void change(String word, String ipa, String meaning, String example) {
        if (!word.equalsIgnoreCase(this.word)) {
            // another word has not been practised yet
            streak = 0;
            rightCount = 0;
            wrongCount = 0;
            answeredAt = null;
        }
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

    int getStreak() { return streak; }

    int getRightCount() { return rightCount; }

    int getWrongCount() { return wrongCount; }

    Instant getAnsweredAt() { return answeredAt; }
}
