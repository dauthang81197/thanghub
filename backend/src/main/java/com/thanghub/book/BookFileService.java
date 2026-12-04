package com.thanghub.book;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.io.IOException;
import java.io.InputStream;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/**
 * The PDF of a book. A new file always gets a new key and is stored before the row points at it,
 * and the old one is removed last, so a failure half way never loses the file in use.
 */
@Service
class BookFileService {
    static final long MAX_BYTES = 50L * 1024 * 1024;
    static final String TOO_LARGE = "File tối đa 50 MB";
    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};
    private static final int MAX_FILE_NAME = 255;
    private static final Logger LOG = LoggerFactory.getLogger(BookFileService.class);

    record Download(InputStream content, long size) {}

    private final BookRepository books;
    private final BookService service;
    private final BookFileStore store;

    BookFileService(BookRepository books, BookService service, BookFileStore store) {
        this.books = books;
        this.service = service;
        this.store = store;
    }

    /** A new "want to read" book named after the file. */
    Book importBook(MultipartFile file) {
        check(file);
        String name = fileName(file);
        String title = sentName(file).replaceFirst("(?i)\\.pdf$", "").strip();
        title = title.isEmpty() ? "Sách PDF" : cut(title, 300);
        UUID id = UuidV7.next();
        String key = upload(id, file);
        try {
            return service.createWithFile(id, title, key, name, file.getSize());
        } catch (RuntimeException e) {
            discard(key);
            throw e;
        }
    }

    Book attach(UUID id, MultipartFile file) {
        service.require(id);
        check(file);
        String key = upload(id, file);
        BookService.Replaced replaced;
        try {
            replaced = service.replaceFile(id, key, fileName(file), file.getSize());
        } catch (RuntimeException e) {
            discard(key);
            throw e;
        }
        discard(replaced.oldKey());
        return replaced.book();
    }

    Download download(UUID id) {
        Book book = requireWithFile(id);
        requireStore();
        return new Download(reach(() -> store.open(book.getFileKey())), book.getFileSize());
    }

    void savePage(UUID id, Integer page) {
        if (page == null || page < 1) {
            throw ApiProblem.badRequest("page", "Trang phải là số từ 1 trở lên");
        }
        books.savePage(id, requireWithFile(id).getFileKey(), page);
    }

    /**
     * The book goes first; a file that cannot be removed is only left behind, and logged. Inside a larger
     * transaction the file waits for the commit, so a deletion that is rolled back never loses it.
     */
    void deleteBook(UUID id) {
        String key = service.delete(id);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            discard(key);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                discard(key);
            }
        });
    }

    private Book requireWithFile(UUID id) {
        Book book = service.require(id);
        if (book.getFileKey() == null) {
            throw ApiProblem.notFound("Sách này chưa có file PDF");
        }
        return book;
    }

    private String upload(UUID bookId, MultipartFile file) {
        requireStore();
        String key = "books/" + bookId + "/" + UuidV7.next() + ".pdf";
        reach(() -> {
            store.put(key, file::getInputStream, file.getSize());
            return null;
        });
        return key;
    }

    private void discard(String key) {
        if (key == null) {
            return;
        }
        try {
            if (!store.configured()) {
                LOG.warn("Orphan book file, storage is not configured: {}", key);
                return;
            }
            store.delete(key);
        } catch (RuntimeException e) {
            LOG.warn("Orphan book file, could not delete: {}", key, e);
        }
    }

    private void requireStore() {
        if (!store.configured()) {
            throw ApiProblem.of(HttpStatus.SERVICE_UNAVAILABLE, "Chưa cấu hình nơi lưu file sách (Cloudflare R2)");
        }
    }

    private static <T> T reach(Supplier<T> call) {
        try {
            return call.get();
        } catch (RuntimeException e) {
            LOG.warn("Book file storage failed", e);
            throw ApiProblem.of(HttpStatus.SERVICE_UNAVAILABLE, "Không kết nối được nơi lưu file sách, hãy thử lại sau");
        }
    }

    private static void check(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiProblem.badRequest("file", "Chưa chọn file PDF hoặc file rỗng");
        }
        if (file.getSize() > MAX_BYTES) {
            throw ApiProblem.tooLarge("file", TOO_LARGE);
        }
        try (InputStream in = file.getInputStream()) {
            if (!Arrays.equals(in.readNBytes(PDF_MAGIC.length), PDF_MAGIC)) {
                throw ApiProblem.badRequest("file", "File không phải PDF");
            }
        } catch (IOException e) {
            throw ApiProblem.badRequest("file", "Không đọc được file");
        }
    }

    private static String fileName(MultipartFile file) {
        String name = sentName(file);
        return name.isEmpty() ? "sach.pdf" : cut(name, MAX_FILE_NAME);
    }

    /** The last part of the name the browser sent, in composed Unicode (macOS sends Vietnamese decomposed). */
    private static String sentName(MultipartFile file) {
        String sent = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String last = sent.substring(Math.max(sent.lastIndexOf('/'), sent.lastIndexOf('\\')) + 1);
        return Normalizer.normalize(last, Normalizer.Form.NFC).replaceAll("\\p{Cntrl}", "").strip();
    }

    private static String cut(String s, int max) {
        if (s.length() <= max) {
            return s;
        }
        // Never split a character that takes two chars.
        return s.substring(0, Character.isHighSurrogate(s.charAt(max - 1)) ? max - 1 : max);
    }
}
