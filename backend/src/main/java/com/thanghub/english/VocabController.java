package com.thanghub.english;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/english/vocab")
class VocabController {
    record NoteBody(String text) {}

    record CardBody(String word, String ipa, String meaning, String example) {}

    record NoteView(UUID id, String text, String status, Instant createdAt) {}

    record CardView(UUID id, String word, String ipa, String meaning, String example, Instant createdAt, int streak, int rightCount,
            int wrongCount, Instant answeredAt) {}

    record AnswerBody(String answer) {}

    record AnswerView(boolean correct, CardView card) {}

    private final VocabService service;

    VocabController(VocabService service) {
        this.service = service;
    }

    @GetMapping("/notes")
    List<NoteView> notes() {
        return service.notes().stream().map(VocabController::view).toList();
    }

    @PostMapping("/notes")
    @ResponseStatus(HttpStatus.CREATED)
    NoteView submit(@RequestBody NoteBody body) {
        return view(service.submit(body.text()));
    }

    @PostMapping("/notes/{id}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    NoteView retry(@PathVariable UUID id) {
        return view(service.retry(id));
    }

    @GetMapping("/cards")
    List<CardView> cards(@RequestParam(required = false) String q) {
        return service.cards(q).stream().map(VocabController::view).toList();
    }

    @PatchMapping("/cards/{id}")
    CardView update(@PathVariable UUID id, @RequestBody CardBody body) {
        return view(service.update(id, body.word(), body.ipa(), body.meaning(), body.example()));
    }

    @PostMapping("/cards/{id}/answer")
    AnswerView answer(@PathVariable UUID id, @RequestBody AnswerBody body) {
        VocabService.Answer a = service.answer(id, body.answer());
        return new AnswerView(a.correct(), view(a.card()));
    }

    @DeleteMapping("/cards/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        service.delete(id);
    }

    private static NoteView view(VocabNote n) {
        return new NoteView(n.getId(), n.getBody(), n.getStatus(), n.getCreatedAt());
    }

    private static CardView view(Flashcard c) {
        return new CardView(c.getId(), c.getWord(), c.getIpa(), c.getMeaning(), c.getExample(), c.getCreatedAt(), c.getStreak(),
                c.getRightCount(), c.getWrongCount(), c.getAnsweredAt());
    }
}
