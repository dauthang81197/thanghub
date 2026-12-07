package com.thanghub.english;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Notes about mistakes and the lessons written for them. Logs carry no note text. */
@Service
class EnglishService {
    private static final Logger LOG = LoggerFactory.getLogger(EnglishService.class);
    static final int MAX_NOTE = 3000;

    record NoteWithLessons(EnglishNote note, List<EnglishLesson> lessons, Map<UUID, EnglishSession> sessions,
            Map<UUID, Integer> best) {}

    record LessonWithQuestions(EnglishLesson lesson, List<EnglishQuestion> questions, int attempts, Integer best) {}

    private final EnglishNoteRepository notes;
    private final EnglishLessonRepository lessons;
    private final EnglishQuestionRepository questions;
    private final EnglishSessionRepository sessions;
    private final EnglishScheduler scheduler;
    private final EnglishAttemptRepository attempts;
    private final LessonGenerator generator;
    private final EnglishRunner runner;
    private final TransactionTemplate tx;
    private final ObjectMapper json;
    private final Clock clock;

    EnglishService(EnglishNoteRepository notes, EnglishLessonRepository lessons, EnglishQuestionRepository questions,
            EnglishSessionRepository sessions, EnglishScheduler scheduler, EnglishAttemptRepository attempts, LessonGenerator generator, EnglishRunner runner, TransactionTemplate tx, ObjectMapper json, Clock clock) {
        this.notes = notes;
        this.lessons = lessons;
        this.questions = questions;
        this.sessions = sessions;
        this.scheduler = scheduler;
        this.attempts = attempts;
        this.generator = generator;
        this.runner = runner;
        this.tx = tx;
        this.json = json;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    void failUnfinished() {
        lessons.clearRegenerating();
        int n = notes.failProcessing();
        if (n > 0) {
            LOG.info("{} English notes were left unfinished by a restart", n);
        }
    }

    /** Saves the note first, so a model that fails loses nothing; the lessons follow in the background. */
    EnglishNote submit(String body) {
        String text = body == null ? "" : body.trim();
        if (text.isEmpty()) {
            throw ApiProblem.badRequest("text", "Hãy nhập các lỗi cần ôn");
        }
        if (text.length() > MAX_NOTE) {
            throw ApiProblem.badRequest("text", "Ghi chú tối đa " + MAX_NOTE + " ký tự");
        }
        EnglishNote note = notes.save(new EnglishNote(UuidV7.next(), text, Instant.now(clock)));
        UUID id = note.getId();
        runner.run(() -> process(id));
        return note;
    }

    /** Tries again what a failed note still lacks. */
    EnglishNote retry(UUID id) {
        EnglishNote note = notes.findById(id).orElseThrow(() -> ApiProblem.notFound("Không có ghi chú này"));
        if (!EnglishNote.FAILED.equals(note.getStatus())) {
            throw ApiProblem.conflict("id", "Chỉ ghi chú bị lỗi mới thử lại được");
        }
        note.setStatus(EnglishNote.PROCESSING);
        notes.save(note);
        runner.run(() -> process(id));
        return note;
    }

    List<NoteWithLessons> list() {
        List<EnglishNote> all = notes.findAllByOrderByCreatedAtDesc();
        Map<UUID, List<EnglishLesson>> byNote = lessons
                .findByNoteIdInOrderByPosition(all.stream().map(EnglishNote::getId).toList()).stream()
                .collect(Collectors.groupingBy(EnglishLesson::getNoteId));
        Map<UUID, EnglishSession> bySession = sessions.findAll().stream()
                .collect(Collectors.toMap(EnglishSession::getId, x -> x));
        Map<UUID, Integer> best = attempts.findByLessonIdIn(
                byNote.values().stream().flatMap(List::stream).map(EnglishLesson::getId).toList()).stream()
                .collect(Collectors.toMap(EnglishAttempt::getLessonId, EnglishAttempt::getScore, Math::max));
        return all.stream()
                .map(n -> new NoteWithLessons(n, byNote.getOrDefault(n.getId(), List.of()), bySession, best))
                .toList();
    }

    /** Lets the owner finish what an earlier run could not (the task or calendar was unavailable). */
    void reschedule() {
        scheduler.schedule();
    }

    LessonWithQuestions lesson(UUID id) {
        EnglishLesson lesson = lessons.findById(id).orElseThrow(() -> ApiProblem.notFound("Không có bài ôn này"));
        List<EnglishAttempt> tries = attempts.findByLessonIdIn(List.of(id));
        Integer best = tries.stream().map(EnglishAttempt::getScore).max(Integer::compare).orElse(null);
        return new LessonWithQuestions(lesson, questions.findByLessonIdOrderByPosition(id), tries.size(), best);
    }

    /**
     * Writes a ready lesson again, for one whose questions or answers are wrong. The old content stays until the
     * new one is whole, so a model that fails changes nothing. A passed lesson needs no rewrite.
     */
    EnglishLesson regenerate(UUID id) {
        EnglishLesson lesson = lessons.findById(id).orElseThrow(() -> ApiProblem.notFound("Không có bài ôn này"));
        if (!EnglishLesson.READY.equals(lesson.getStatus())) {
            throw ApiProblem.conflict("id", "Bài chưa có nội dung, hãy thử lại ghi chú");
        }
        if (lesson.getPassedAt() != null) {
            throw ApiProblem.conflict("id", "Bài đã đạt, không cần sinh lại");
        }
        EnglishNote note = notes.findById(lesson.getNoteId())
                .orElseThrow(() -> ApiProblem.conflict("id", "Ghi chú gốc của bài đã bị xóa, không sinh lại được"));
        if (EnglishNote.PROCESSING.equals(note.getStatus())) {
            throw ApiProblem.conflict("id", "Ghi chú đang được xử lý, hãy đợi xong rồi sinh lại");
        }
        if (lessons.startRegenerating(id) == 0) {
            throw ApiProblem.conflict("id", "Bài đang được sinh lại hoặc vừa được đạt");
        }
        try {
            runner.run(() -> {
                try {
                    write(lesson, note.getBody(), true);
                } finally {
                    lessons.stopRegenerating(id);
                }
            });
        } catch (RuntimeException e) {
            lessons.stopRegenerating(id);
            throw e;
        }
        return lessons.findById(id).orElse(lesson);
    }

    /** The work behind a note; whatever goes wrong leaves the note failed and the lessons already written kept. */
    void process(UUID noteId) {
        EnglishNote note = notes.findById(noteId).orElse(null);
        if (note == null) {
            return;
        }
        String status = EnglishNote.FAILED;
        try {
            List<EnglishLesson> existing = lessons.findByNoteIdOrderByPosition(noteId);
            if (existing.isEmpty()) {
                List<String> topics = generator.split(note.getBody());
                if (topics.isEmpty()) {
                    finish(note, EnglishNote.EMPTY);
                    return;
                }
                List<EnglishLesson> created = new java.util.ArrayList<>();
                for (int i = 0; i < topics.size(); i++) {
                    String topic = topics.get(i);
                    created.add(new EnglishLesson(UuidV7.next(), noteId, i,
                            topic.length() > 300 ? topic.substring(0, 300) : topic, Instant.now(clock)));
                }
                existing = lessons.saveAll(created);
            }
            boolean all = true;
            for (EnglishLesson lesson : existing) {
                if (EnglishLesson.READY.equals(lesson.getStatus())) {
                    continue;
                }
                all &= write(lesson, note.getBody(), false);
            }
            status = all ? EnglishNote.DONE : EnglishNote.FAILED;
        } catch (RuntimeException e) {
            LOG.warn("English note failed: {}", e.getClass().getSimpleName());
        }
        finish(note, status);
    }

    private boolean write(EnglishLesson lesson, String body, boolean keepTopic) {
        try {
            LessonGenerator.Content content = generator.lesson(lesson.getTopic(), body);
            String examples = toJson(content.examples());
            tx.executeWithoutResult(s -> {
                // column-only: the lesson may have been scheduled or passed while the model was writing
                String topic = keepTopic ? lesson.getTopic()
                        : content.topic().length() > 300 ? content.topic().substring(0, 300) : content.topic();
                if (lessons.writeContent(lesson.getId(), topic, content.explanation(), content.formula(),
                        content.tips(), examples) == 0) {
                    throw new IllegalStateException("lesson gone");
                }
                questions.deleteAll(questions.findByLessonIdOrderByPosition(lesson.getId()));
                int position = 0;
                for (LessonGenerator.Question q : content.questions()) {
                    questions.save(new EnglishQuestion(UuidV7.next(), lesson.getId(), position++, q.prompt(),
                            toJson(q.options()), q.correctIndex(), q.explanation()));
                }
            });
            return true;
        } catch (RuntimeException e) {
            LOG.warn("English lesson failed: {}", e.getClass().getSimpleName());
            return false;
        }
    }

    private String toJson(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private void finish(EnglishNote note, String status) {
        note.setStatus(status);
        notes.save(note);
        scheduler.schedule();
    }
}
