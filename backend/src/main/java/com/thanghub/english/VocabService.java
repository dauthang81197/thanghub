package com.thanghub.english;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Notes about words learnt and the cards made from them. Logs carry no note text. */
@Service
class VocabService {
    private static final Logger LOG = LoggerFactory.getLogger(VocabService.class);
    static final int MAX_WORD = 200;
    static final int MAX_MEANING = 500;
    static final int MAX_EXAMPLE = 1000;
    static final int MAX_IPA = 200;

    private final VocabNoteRepository notes;
    private final FlashcardRepository cards;
    private final VocabGenerator generator;
    private final EnglishRunner runner;
    private final TransactionTemplate tx;
    private final Clock clock;

    VocabService(VocabNoteRepository notes, FlashcardRepository cards, VocabGenerator generator, EnglishRunner runner,
            TransactionTemplate tx, Clock clock) {
        this.notes = notes;
        this.cards = cards;
        this.generator = generator;
        this.runner = runner;
        this.tx = tx;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    void failUnfinished() {
        int n = notes.failProcessing();
        if (n > 0) {
            LOG.info("{} vocabulary notes were left unfinished by a restart", n);
        }
    }

    VocabNote submit(String body) {
        String text = body == null ? "" : body.trim();
        if (text.isEmpty()) {
            throw ApiProblem.badRequest("text", "Hãy nhập các từ đã học");
        }
        if (text.length() > EnglishService.MAX_NOTE) {
            throw ApiProblem.badRequest("text", "Ghi chú tối đa " + EnglishService.MAX_NOTE + " ký tự");
        }
        VocabNote note = notes.save(new VocabNote(UuidV7.next(), text, Instant.now(clock)));
        UUID id = note.getId();
        runner.run(() -> process(id));
        return note;
    }

    VocabNote retry(UUID id) {
        VocabNote note = notes.findById(id).orElseThrow(() -> ApiProblem.notFound("Không có ghi chú này"));
        if (!VocabNote.FAILED.equals(note.getStatus())) {
            throw ApiProblem.conflict("id", "Chỉ ghi chú bị lỗi mới thử lại được");
        }
        note.setStatus(VocabNote.PROCESSING);
        notes.save(note);
        runner.run(() -> process(id));
        return note;
    }

    List<VocabNote> notes() {
        return notes.findAllByOrderByCreatedAtDesc();
    }

    List<Flashcard> cards(String q) {
        String term = q == null ? "" : q.trim();
        return term.isEmpty() ? cards.findAllByOrderByCreatedAtDescWordAsc() : cards.search(escape(term));
    }

    /** A null `ipa` leaves the reading as it is; an empty one clears it. */
    Flashcard update(UUID id, String word, String ipa, String meaning, String example) {
        Flashcard card = cards.findById(id).orElseThrow(() -> ApiProblem.notFound("Không có thẻ này"));
        card.change(required(word, "word", "Từ", MAX_WORD), ipa == null ? card.getIpa() : cut(ipa.trim(), MAX_IPA),
                required(meaning, "meaning", "Nghĩa", MAX_MEANING),
                required(example, "example", "Ví dụ", MAX_EXAMPLE));
        return cards.save(card);
    }

    record Answer(boolean correct, Flashcard card) {}

    /** What was typed for a card; an empty answer means the word did not come to mind. */
    Answer answer(UUID id, String typed) {
        return tx.execute(s -> {
            Flashcard card = cards.findById(id).orElseThrow(() -> ApiProblem.notFound("Không có thẻ này"));
            boolean correct = Recall.matches(card.getWord(), typed == null ? "" : typed);
            card.answered(correct, Instant.now(clock));
            return new Answer(correct, cards.save(card));
        });
    }

    void delete(UUID id) {
        if (!cards.existsById(id)) {
            throw ApiProblem.notFound("Không có thẻ này");
        }
        cards.deleteById(id);
    }

    void process(UUID noteId) {
        VocabNote note = notes.findById(noteId).orElse(null);
        if (note == null) {
            return;
        }
        String status = VocabNote.FAILED;
        try {
            List<VocabGenerator.Card> made = generator.cards(note.getBody());
            if (made.isEmpty()) {
                status = VocabNote.EMPTY;
            } else {
                tx.executeWithoutResult(s -> {
                    Set<String> have = cards.findByNoteId(noteId).stream()
                            .map(c -> c.getWord().toLowerCase(Locale.ROOT)).collect(Collectors.toCollection(HashSet::new));
                    for (VocabGenerator.Card c : made) {
                        String word = cut(c.word(), MAX_WORD);
                        if (have.add(word.toLowerCase(Locale.ROOT))) {
                            cards.save(new Flashcard(UuidV7.next(), noteId, word, cut(c.ipa(), MAX_IPA), cut(c.meaning(), MAX_MEANING),
                                    cut(c.example(), MAX_EXAMPLE), Instant.now(clock)));
                        }
                    }
                });
                status = VocabNote.DONE;
            }
        } catch (RuntimeException e) {
            LOG.warn("Vocabulary note failed: {}", e.getClass().getSimpleName());
        }
        note.setStatus(status);
        notes.save(note);
    }

    private static String cut(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static String required(String value, String field, String label, int max) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty()) {
            throw ApiProblem.badRequest(field, label + " không được để trống");
        }
        if (v.length() > max) {
            throw ApiProblem.badRequest(field, label + " tối đa " + max + " ký tự");
        }
        return v;
    }

    /** Characters that mean something to LIKE are searched for as themselves. */
    private static String escape(String term) {
        return term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
