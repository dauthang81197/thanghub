package com.thanghub.english;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.thanghub.core.common.UuidV7;
import com.thanghub.core.study.StudyTasks;
import com.thanghub.core.web.ApiProblem;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Marks a handed-in quiz with the answers stored for the lesson, and finishes the review task on the first pass. */
@Service
class QuizService {
    private static final Logger LOG = LoggerFactory.getLogger(QuizService.class);
    /** Percent of the questions that must be right. */
    static final int PASS_PERCENT = 80;

    record Result(UUID questionId, int chosen, int correctIndex, String explanation) {}

    record Marked(int score, int total, boolean passed, boolean taskDone, List<Result> results) {}

    private final EnglishLessonRepository lessons;
    private final EnglishQuestionRepository questions;
    private final EnglishAttemptRepository attempts;
    private final StudyTasks tasks;
    private final TransactionTemplate tx;
    private final ObjectMapper json;
    private final Clock clock;

    QuizService(EnglishLessonRepository lessons, EnglishQuestionRepository questions,
            EnglishAttemptRepository attempts, StudyTasks tasks, TransactionTemplate tx, ObjectMapper json,
            Clock clock) {
        this.lessons = lessons;
        this.questions = questions;
        this.attempts = attempts;
        this.tasks = tasks;
        this.tx = tx;
        this.json = json;
        this.clock = clock;
    }

    static boolean passes(int score, int total) {
        return total > 0 && score * 100 >= total * PASS_PERCENT;
    }

    Marked submit(UUID lessonId, List<Integer> answers, Integer version) {
        EnglishLesson lesson = lessons.findById(lessonId)
                .filter(l -> EnglishLesson.READY.equals(l.getStatus()))
                .orElseThrow(() -> ApiProblem.notFound("Không có bài ôn này"));
        if (lesson.isRegenerating()) {
            throw ApiProblem.conflict("answers", "Bài đang được sinh lại, hãy đợi một lát rồi làm bài");
        }
        if (version != null && version != lesson.getVersion()) {
            throw ApiProblem.conflict("answers", "Bài đã được viết lại, hãy mở lại bài rồi làm");
        }
        List<EnglishQuestion> qs = questions.findByLessonIdOrderByPosition(lessonId);
        if (answers == null || answers.size() != qs.size()) {
            throw ApiProblem.badRequest("answers", "Hãy trả lời đủ " + qs.size() + " câu");
        }
        int score = 0;
        List<Result> results = new ArrayList<>();
        for (int i = 0; i < qs.size(); i++) {
            Integer chosen = answers.get(i);
            if (chosen == null || chosen < 0 || chosen >= LessonGenerator.OPTIONS) {
                throw ApiProblem.badRequest("answers", "Câu " + (i + 1) + " cần một lựa chọn từ A đến D");
            }
            EnglishQuestion q = qs.get(i);
            if (chosen == q.getCorrectIndex()) {
                score++;
            }
            results.add(new Result(q.getId(), chosen, q.getCorrectIndex(), q.getExplanation()));
        }
        boolean passed = passes(score, qs.size());
        int finalScore = score;
        Boolean first = tx.execute(s -> {
            attempts.save(new EnglishAttempt(UuidV7.next(), lessonId, finalScore, qs.size(), passed, write(answers),
                    Instant.now(clock)));
            if (!passed) {
                return false;
            }
            int marked = lessons.markPassed(lessonId, Instant.now(clock), lesson.getVersion());
            if (marked == 0 && lessons.findById(lessonId).map(EnglishLesson::getPassedAt).isEmpty()) {
                throw ApiProblem.conflict("answers", "Bài vừa được viết lại, hãy mở lại bài rồi làm");
            }
            return marked == 1;
        });
        boolean taskDone = false;
        if (Boolean.TRUE.equals(first)) {
            // read again: the task may have been made after this lesson was first read
            UUID task = lessons.findById(lessonId).map(EnglishLesson::getTaskId).orElse(null);
            if (task != null) {
                try {
                    taskDone = tasks.complete(task);
                    if (taskDone) {
                        lessons.markTaskDone(lessonId, Instant.now(clock));
                    }
                } catch (RuntimeException e) {
                    // the scheduler finishes it on a later run
                    LOG.warn("Review task not finished after a passed quiz: {}", e.getClass().getSimpleName());
                }
            }
        }
        if (!taskDone && passed) {
            taskDone = lessons.findById(lessonId).map(l -> l.getTaskDoneAt() != null).orElse(false);
        }
        return new Marked(score, qs.size(), passed, taskDone, results);
    }

    private String write(List<Integer> answers) {
        try {
            return json.writeValueAsString(answers);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
