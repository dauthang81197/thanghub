package com.thanghub.book;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class BookService {
    static final Set<String> STATUSES = Set.of("want", "reading", "done");
    private static final int MAX_TITLE = 300;
    private static final int MAX_AUTHOR = 200;
    private static final int MAX_NOTE = 5000;

    /** Every field is text so a wrong one is reported by name. */
    record Draft(String title, String author, String status, String note) {}

    private record Parsed(String title, String author, String status, String note) {}

    private final BookRepository books;
    private final Clock clock;

    BookService(BookRepository books, Clock clock) {
        this.books = books;
        this.clock = clock;
    }

    Book create(Draft draft) {
        Parsed p = parse(draft);
        return books.save(new Book(UuidV7.next(), p.title(), p.author(), p.status(), p.note(), Instant.now(clock)));
    }

    @Transactional
    Book update(UUID id, Draft draft) {
        Book book = require(id);
        Parsed p = parse(draft);
        book.update(p.title(), p.author(), p.status(), p.note());
        return books.save(book);
    }

    @Transactional
    void delete(UUID id) {
        books.delete(require(id));
    }

    /** Newest first; {@code status} and {@code q} (part of the title, any case) narrow the list. */
    List<Book> list(String status, String q) {
        String wanted = status == null || status.isBlank() ? null : status.trim();
        if (wanted != null && !STATUSES.contains(wanted)) {
            throw ApiProblem.badRequest("status", "Trạng thái phải là want, reading hoặc done");
        }
        List<Book> found = wanted == null ? books.findAllByOrderByCreatedAtDesc()
                : books.findByStatusOrderByCreatedAtDesc(wanted);
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) {
            return found;
        }
        return found.stream().filter(b -> b.getTitle().toLowerCase(Locale.ROOT).contains(needle)).toList();
    }

    private Book require(UUID id) {
        return books.findById(id).orElseThrow(() -> ApiProblem.notFound("Sách không còn tồn tại"));
    }

    private static Parsed parse(Draft draft) {
        String title = draft.title() == null ? "" : draft.title().trim();
        if (title.isEmpty()) {
            throw ApiProblem.badRequest("title", "Tên sách không được để trống");
        }
        if (title.length() > MAX_TITLE) {
            throw ApiProblem.badRequest("title", "Tên sách tối đa " + MAX_TITLE + " ký tự");
        }
        String author = blankToNull(draft.author());
        if (author != null && author.length() > MAX_AUTHOR) {
            throw ApiProblem.badRequest("author", "Tên tác giả tối đa " + MAX_AUTHOR + " ký tự");
        }
        String status = draft.status() == null || draft.status().isBlank() ? "want" : draft.status().trim();
        if (!STATUSES.contains(status)) {
            throw ApiProblem.badRequest("status", "Trạng thái phải là want, reading hoặc done");
        }
        String note = blankToNull(draft.note());
        if (note != null && note.length() > MAX_NOTE) {
            throw ApiProblem.badRequest("note", "Ghi chú tối đa " + MAX_NOTE + " ký tự");
        }
        return new Parsed(title, author, status, note);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
