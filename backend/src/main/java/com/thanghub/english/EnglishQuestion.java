package com.thanghub.english;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** One multiple-choice question of a lesson: four options, one of them right. */
@Entity
@Table(name = "eng_question")
class EnglishQuestion {
    @Id
    private UUID id;

    @Column(name = "lesson_id", nullable = false)
    private UUID lessonId;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false, columnDefinition = "text")
    private String prompt;

    /** A JSON array of four texts. */
    @Column(nullable = false, columnDefinition = "text")
    private String options;

    @Column(name = "correct_index", nullable = false)
    private int correctIndex;

    @Column(nullable = false, columnDefinition = "text")
    private String explanation;

    protected EnglishQuestion() {}

    EnglishQuestion(UUID id, UUID lessonId, int position, String prompt, String options, int correctIndex,
            String explanation) {
        this.id = id;
        this.lessonId = lessonId;
        this.position = position;
        this.prompt = prompt;
        this.options = options;
        this.correctIndex = correctIndex;
        this.explanation = explanation;
    }

    UUID getId() { return id; }

    UUID getLessonId() { return lessonId; }

    int getPosition() { return position; }

    String getPrompt() { return prompt; }

    String getOptions() { return options; }

    int getCorrectIndex() { return correctIndex; }

    String getExplanation() { return explanation; }
}
