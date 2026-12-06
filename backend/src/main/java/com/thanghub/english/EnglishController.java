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

    record LessonRef(UUID id, String topic, String status, Instant sessionAt, boolean scheduled) {}

    record NoteView(UUID id, String text, String status, Instant createdAt, List<LessonRef> lessons) {}

    record QuestionView(UUID id, String prompt, List<String> options, int correctIndex, String explanation) {}

    record LessonView(UUID id, UUID noteId, String topic, String status, String explanation, String formula,
            String tips, List<LessonGenerator.Example> examples, List<QuestionView> questions, Instant createdAt) {}

    private final EnglishService service;
    private final ObjectMapper json;

    EnglishController(EnglishService service, ObjectMapper json) {
        this.service = service;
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
        return service.list().stream().map(n -> view(n.note(), n.lessons(), n.sessions())).toList();
    }

    @PostMapping("/notes")
    @ResponseStatus(HttpStatus.CREATED)
    NoteView submit(@RequestBody NoteBody body) {
        return view(service.submit(body.text()), List.of(), Map.of());
    }

    @PostMapping("/notes/{id}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    NoteView retry(@PathVariable UUID id) {
        return view(service.retry(id), List.of(), Map.of());
    }

    @GetMapping("/lessons/{id}")
    LessonView lesson(@PathVariable UUID id) {
        EnglishService.LessonWithQuestions found = service.lesson(id);
        EnglishLesson l = found.lesson();
        return new LessonView(l.getId(), l.getNoteId(), l.getTopic(), l.getStatus(), l.getExplanation(),
                l.getFormula(), l.getTips(), read(l.getExamples(), new TypeReference<>() {}),
                found.questions().stream().map(q -> new QuestionView(q.getId(), q.getPrompt(),
                        read(q.getOptions(), new TypeReference<List<String>>() {}), q.getCorrectIndex(),
                        q.getExplanation())).toList(),
                l.getCreatedAt());
    }

    private static NoteView view(EnglishNote n, List<EnglishLesson> lessons, Map<UUID, EnglishSession> sessions) {
        return new NoteView(n.getId(), n.getBody(), n.getStatus(), n.getCreatedAt(),
                lessons.stream().map(l -> {
                    EnglishSession session = l.getSessionId() == null ? null : sessions.get(l.getSessionId());
                    return new LessonRef(l.getId(), l.getTopic(), l.getStatus(),
                            session == null ? null : session.getStartsAt(),
                            session != null && session.getEventId() != null && l.getTaskId() != null);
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
