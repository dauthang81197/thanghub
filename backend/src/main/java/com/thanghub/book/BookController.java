package com.thanghub.book;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/book/books")
class BookController {
    record BookBody(String title, String author, String status, String note, String category) {}

    record BookView(
            UUID id, String title, String author, String status, String note, String category, Instant createdAt) {}

    private final BookService service;

    BookController(BookService service) {
        this.service = service;
    }

    @GetMapping
    List<BookView> list(@RequestParam(required = false) String status, @RequestParam(required = false) String q) {
        return service.list(status, q).stream().map(BookController::view).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    BookView create(@RequestBody BookBody body) {
        return view(service.create(draft(body)));
    }

    @PutMapping("/{id}")
    BookView update(@PathVariable UUID id, @RequestBody BookBody body) {
        return view(service.update(id, draft(body)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        service.delete(id);
    }

    private static BookService.Draft draft(BookBody b) {
        return new BookService.Draft(b.title(), b.author(), b.status(), b.note(), b.category());
    }

    private static BookView view(Book b) {
        return new BookView(b.getId(), b.getTitle(), b.getAuthor(), b.getStatus(), b.getNote(), b.getCategory(),
                b.getCreatedAt());
    }
}
