package com.thanghub.book;

import com.thanghub.core.web.ApiProblem;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/book/books")
class BookController {
    record BookBody(String title, String author, String status, String note, String category) {}

    record BookView(UUID id, String title, String author, String status, String note, String category,
            Instant createdAt, String fileName, Long fileSize, Integer lastPage) {}

    record PageBody(Integer page) {}

    private final BookService service;

    private final BookFileService files;

    BookController(BookService service, BookFileService files) {
        this.service = service;
        this.files = files;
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
        files.deleteBook(id);
    }

    @PostMapping(path = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    BookView importPdf(@RequestParam(required = false) MultipartFile file) {
        return view(files.importBook(file));
    }

    @PutMapping(path = "/{id}/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    BookView attach(@PathVariable UUID id, @RequestParam(required = false) MultipartFile file) {
        return view(files.attach(id, file));
    }

    @GetMapping("/{id}/file")
    ResponseEntity<InputStreamResource> file(@PathVariable UUID id) {
        BookFileService.Download download = files.download(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(download.size())
                .cacheControl(CacheControl.noStore())
                .body(new InputStreamResource(download.content()));
    }

    @PutMapping("/{id}/page")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void page(@PathVariable UUID id, @RequestBody PageBody body) {
        files.savePage(id, body.page());
    }

    /** The servlet container refuses the upload before any method runs; say so about the right field. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail tooLarge() {
        return ApiProblem.tooLarge("file", BookFileService.TOO_LARGE).getBody();
    }

    private static BookService.Draft draft(BookBody b) {
        return new BookService.Draft(b.title(), b.author(), b.status(), b.note(), b.category());
    }

    private static BookView view(Book b) {
        return new BookView(b.getId(), b.getTitle(), b.getAuthor(), b.getStatus(), b.getNote(), b.getCategory(),
                b.getCreatedAt(), b.getFileName(), b.getFileSize(), b.getLastPage());
    }
}
