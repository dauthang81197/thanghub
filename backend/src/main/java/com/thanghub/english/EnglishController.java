package com.thanghub.english;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/english")
class EnglishController {
    record NoteBody(String text) {}

    record LessonRef(UUID id, String topic, String status, Instant sessionAt, boolean scheduled, boolean passed,
            Integer bestScore) {}

    record NoteView(UUID id, String text, String status, Instant createdAt, List<LessonRef> lessons) {}

    record QuestionView(UUID id, String prompt, List<String> options) {}

    record AttemptBody(List<Integer> answers, Integer version) {}

    record ResultView(UUID questionId, int chosen, int correctIndex, String explanation) {}

    record AttemptView(int score, int total, boolean passed, boolean taskDone, List<ResultView> results) {}

    record LessonView(UUID id, UUID noteId, String topic, String status, String explanation, String formula,
            String tips, List<LessonGenerator.Example> examples, List<QuestionView> questions, boolean passed,
            Integer bestScore, int attempts, boolean regenerating, int version, Instant createdAt) {}

    private final EnglishService service;
    private final QuizService quiz;
    private final ObjectMapper json;

    EnglishController(EnglishService service, QuizService quiz, ObjectMapper json) {
        this.service = service;
        this.quiz = quiz;
        this.json = json;
    }

    @GetMapping("/notes")
    List<NoteView> notes() {
        return views();
    }

    @PostMapping("/schedule")
    List<NoteView> schedule() {
        service.reschedule();
        return views();
    }

    private List<NoteView> views() {
        return service.list().stream().map(n -> view(n.note(), n.lessons(), n.sessions(), n.best())).toList();
    }

    @PostMapping("/notes")
    @ResponseStatus(HttpStatus.CREATED)
    NoteView submit(@RequestBody NoteBody body) {
        return view(service.submit(body.text()), List.of(), Map.of(), Map.of());
    }

    @PostMapping("/notes/{id}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    NoteView retry(@PathVariable UUID id) {
        return view(service.retry(id), List.of(), Map.of(), Map.of());
    }

    @GetMapping("/lessons/{id}")
    LessonView lesson(@PathVariable UUID id) {
        return lessonView(service.lesson(id));
    }

    /** Asks for a ready lesson that is not passed to be written again; it runs in the background. */
    @PostMapping("/lessons/{id}/regenerate")
    @ResponseStatus(HttpStatus.ACCEPTED)
    LessonView regenerate(@PathVariable UUID id) {
        service.regenerate(id);
        return lessonView(service.lesson(id));
    }

    private LessonView lessonView(EnglishService.LessonWithQuestions found) {
        EnglishLesson l = found.lesson();
        return new LessonView(l.getId(), l.getNoteId(), l.getTopic(), l.getStatus(), l.getExplanation(),
                l.getFormula(), l.getTips(), read(l.getExamples(), new TypeReference<>() {}),
                found.questions().stream().map(q -> new QuestionView(q.getId(), q.getPrompt(),
                        read(q.getOptions(), new TypeReference<List<String>>() {}))).toList(),
                l.getPassedAt() != null, found.best(), found.attempts(), l.isRegenerating(), l.getVersion(),
                l.getCreatedAt());
    }

    /** Marks the answers; the right answers are only given back here, after they are handed in. */
    @PostMapping("/lessons/{id}/attempts")
    AttemptView attempt(@PathVariable UUID id, @RequestBody AttemptBody body) {
        QuizService.Marked m = quiz.submit(id, body.answers(), body.version());
        return new AttemptView(m.score(), m.total(), m.passed(), m.taskDone(), m.results().stream()
                .map(r -> new ResultView(r.questionId(), r.chosen(), r.correctIndex(), r.explanation())).toList());
    }

    private static NoteView view(EnglishNote n, List<EnglishLesson> lessons, Map<UUID, EnglishSession> sessions,
            Map<UUID, Integer> best) {
        return new NoteView(n.getId(), n.getBody(), n.getStatus(), n.getCreatedAt(),
                lessons.stream().map(l -> {
                    EnglishSession session = l.getSessionId() == null ? null : sessions.get(l.getSessionId());
                    return new LessonRef(l.getId(), l.getTopic(), l.getStatus(),
                            session == null ? null : session.getStartsAt(),
                            session != null && session.getEventId() != null && l.getTaskId() != null,
                            l.getPassedAt() != null, best.get(l.getId()));
                }).toList());
    }

    private <T> List<T> read(String text, TypeReference<List<T>> type) {
        if (text == null) {
            return List.of();
        }
        try {
            return json.readValue(text, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
