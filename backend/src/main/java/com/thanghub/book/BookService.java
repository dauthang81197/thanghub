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
import org.springframework.web.ErrorResponseException;

@Service
class BookService {
    static final Set<String> STATUSES = Set.of("want", "reading", "done");
    private static final int MAX_TITLE = 300;
    private static final int MAX_AUTHOR = 200;
    private static final int MAX_NOTE = 5000;
    private static final int MAX_CATEGORY = 50;

    /** Every field is text so a wrong one is reported by name. */
    record Draft(String title, String author, String status, String note, String category) {}

    private record Parsed(String title, String author, String status, String note, String category) {}

    private final BookRepository books;
    private final Clock clock;

    BookService(BookRepository books, Clock clock) {
        this.books = books;
        this.clock = clock;
    }

    Book create(Draft draft) {
        Parsed p = parse(draft);
        UUID id = UuidV7.next();
        return books.save(new Book(
                id, p.title(), p.author(), p.status(), p.note(), spelledAsElsewhere(p.category(), id), Instant.now(clock)));
    }

    /** The row of an imported PDF, whose file is already stored. */
    Book createWithFile(UUID id, String title, String fileKey, String fileName, long fileSize) {
        Book book = new Book(id, title, null, "want", null, null, Instant.now(clock));
        book.attach(fileKey, fileName, fileSize);
        return books.save(book);
    }

    record Replaced(Book book, String oldKey) {}

    /** Points the book at a file already stored. */
    @Transactional
    Replaced replaceFile(UUID id, String fileKey, String fileName, long fileSize) {
        Book book = lock(id);
        String old = book.getFileKey();
        book.attach(fileKey, fileName, fileSize);
        return new Replaced(book, old);
    }

    @Transactional
    Book update(UUID id, Draft draft) {
        Book book = lock(id);
        Parsed p = parse(draft);
        book.update(p.title(), p.author(), p.status(), p.note(), spelledAsElsewhere(p.category(), id));
        return books.save(book);
    }

    /** Returns the key of the file the book had, or null. */
    @Transactional
    String delete(UUID id) {
        Book book = lock(id);
        books.delete(book);
        return book.getFileKey();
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

    /** The book, kept from other writes until the running transaction ends. */
    @Transactional
    Book get(UUID id) {
        return lock(id);
    }

    Book require(UUID id) {
        return books.findById(id).orElseThrow(BookService::gone);
    }

    private Book lock(UUID id) {
        return books.findForUpdate(id).orElseThrow(BookService::gone);
    }

    private static ErrorResponseException gone() {
        return ApiProblem.notFound("Sách không còn tồn tại");
    }

    /** Another book's spelling wins, so "piano" and "Piano" never become two categories. */
    private String spelledAsElsewhere(String category, UUID self) {
        if (category == null) {
            return null;
        }
        return books.findFirstByCategoryIgnoreCaseAndIdNotOrderByCreatedAtAsc(category, self)
                .map(Book::getCategory)
                .orElse(category);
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
        String category = blankToNull(draft.category() == null ? null : draft.category().replaceAll("(?U)\\s+", " "));
        if (category != null && category.length() > MAX_CATEGORY) {
            throw ApiProblem.badRequest("category", "Loại sách tối đa " + MAX_CATEGORY + " ký tự");
        }
        return new Parsed(title, author, status, note, category);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
