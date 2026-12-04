package com.thanghub.book;

import static com.thanghub.core.assistant.AssistantTool.param;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.thanghub.core.assistant.AssistantModule;
import com.thanghub.core.assistant.AssistantTool;
import com.thanghub.core.assistant.Preview;
import com.thanghub.core.assistant.ToolInput;
import com.thanghub.core.web.ApiProblem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** The books' tools. Every rule stays in {@link BookService}; a PDF only ever leaves through deleting its book. */
@Component
class BookAssistant implements AssistantModule {
    private static final int FOUND = 50;
    /** Up to this many results carry whole notes; a longer list shortens them. */
    private static final int WHOLE = 5;
    private static final int SHOWN = 200;
    private static final String NONE = "none";
    private static final String STATUS_HINT = "want (muốn đọc), reading (đang đọc) hoặc done (đã đọc)";

    private final BookService books;
    private final BookFileService files;
    private final ObjectMapper json;

    BookAssistant(BookService books, BookFileService files, ObjectMapper json) {
        this.books = books;
        this.files = files;
        this.json = json;
    }

    @Override
    public String context() {
        TreeSet<String> categories = books.list(null, null).stream().map(Book::getCategory).filter(Objects::nonNull)
                .collect(Collectors.toCollection(() -> new TreeSet<>(String.CASE_INSENSITIVE_ORDER)));
        return """
                Sách:
                - Mua sách kèm số tiền là khoản chi; chỉ thêm vào danh sách sách khi người dùng bảo.
                - Chỉ ghi điều người dùng nói: đừng tự điền tác giả hay loại bạn biết.
                - "Ghi chú thêm" dùng add_note (nối dòng mới). Chỉ dùng note khi được bảo sửa, thay hay xóa ghi chú.
                  Sửa một phần ghi chú đang bị rút ngắn thì đọc đủ bằng find_books với book_id trước đã.
                - Không đọc được nội dung file PDF, không tải file lên, không đổi trang đang đọc.
                - App không lưu ngày đọc xong: hỏi đọc xong mấy cuốn trong một khoảng thời gian thì nói chưa đếm được.
                """ + "- Loại sách đang có: " + (categories.isEmpty() ? "(chưa có)" : String.join(", ", categories));
    }

    @Override
    public String queryViews() {
        return "ai.books(id, title, author, status 'want'|'reading'|'done', category, note, has_file, file_name, "
                + "last_page = trang PDF đọc tới, created_at_vietnam = lúc thêm vào danh sách)";
    }

    @Override
    public List<AssistantTool> tools() {
        return List.of(
                new AssistantTool.Read("find_books",
                        "Tìm sách, mới thêm xếp trước; trả về mã, tổng số khớp và số cuốn theo trạng thái. Tối đa "
                                + FOUND + " cuốn; khi quá " + WHOLE + " cuốn khớp, ghi chú dài bị rút ngắn "
                                + "(note_shortened = true). Gửi book_id để đọc đủ một cuốn.",
                        List.of(param("book_id", "Mã một cuốn"), param("text", "Chữ trong tên, tác giả hoặc ghi chú"),
                                param("status", STATUS_HINT),
                                param("category", "Loại sách")),
                        this::find),
                new AssistantTool.Write("add_book", "Đề xuất thêm một cuốn sách.",
                        List.of(param("title*", "Tên sách"), param("author", "Tác giả"),
                                param("status", STATUS_HINT + ", bỏ trống là muốn đọc"), param("category", "Loại sách"),
                                param("note", "Ghi chú")),
                        this::previewAdd, in -> books.create(added(in))),
                new AssistantTool.Write("update_book", "Đề xuất sửa một cuốn sách; chỉ gửi trường cần đổi.",
                        List.of(param("book_id*", "Mã từ find_books"), param("title", "Tên mới"),
                                param("author", "Tác giả mới, none để bỏ"), param("status", STATUS_HINT),
                                param("category", "Loại mới, none để bỏ"),
                                param("note", "Thay cả ghi chú, none để xóa"),
                                param("add_note", "Nối thêm một dòng vào ghi chú")),
                        this::previewUpdate, in -> books.update(in.id("book_id"), merged(in, books.get(in.id("book_id"))))),
                new AssistantTool.Write("delete_book", "Đề xuất xóa một cuốn sách, cùng file PDF nếu có.",
                        List.of(param("book_id*", "Mã từ find_books")), this::previewDelete,
                        in -> files.deleteBook(in.id("book_id"))));
    }

    private Object find(ToolInput in) {
        String text = in.text("text") == null ? null : in.text("text").toLowerCase(Locale.ROOT);
        String category = clean(in.text("category"));
        UUID one = in.text("book_id") == null ? null : in.id("book_id");
        List<Book> found = books.list(in.text("status"), null).stream()
                .filter(b -> one == null || one.equals(b.getId()))
                .filter(b -> text == null || String.join("\n", b.getTitle(), Objects.toString(b.getAuthor(), ""),
                        Objects.toString(b.getNote(), "")).toLowerCase(Locale.ROOT).contains(text))
                .filter(b -> category == null || category.equalsIgnoreCase(b.getCategory()))
                .toList();
        Map<String, Long> byStatus = found.stream()
                .collect(Collectors.groupingBy(Book::getStatus, LinkedHashMap::new, Collectors.counting()));
        return Map.of("count", found.size(), "truncated", found.size() > FOUND, "byStatus", byStatus, "books",
                found.stream().limit(FOUND).map(b -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("book_id", b.getId());
                    row.put("title", b.getTitle());
                    row.put("author", b.getAuthor());
                    row.put("status", b.getStatus());
                    row.put("category", b.getCategory());
                    String note = found.size() > WHOLE ? brief(b.getNote()) : b.getNote();
                    row.put("note", note);
                    row.put("note_shortened", !Objects.equals(note, b.getNote()));
                    row.put("pdf", b.getFileName());
                    row.put("last_page", b.getLastPage());
                    return row;
                }).toList());
    }

    private BookService.Draft added(ToolInput in) {
        return new BookService.Draft(in.require("title"), in.text("author"), in.text("status"), in.text("note"),
                in.text("category"));
    }

    private Preview previewAdd(ToolInput in) {
        in.defaultTo("status", "want");
        String title = in.require("title");
        List<Preview.Line> lines = new ArrayList<>();
        lines.add(line("Tên", null, title));
        lines.add(line("Tác giả", null, in.text("author")));
        lines.add(line("Trạng thái", null, status(in.text("status"))));
        String target = "new" + category(lines, null, clean(in.text("category")), null);
        lines.add(line("Ghi chú", null, in.text("note")));
        target += twin(lines, title, null);
        return new Preview("Thêm sách", lines, target);
    }

    private Preview previewUpdate(ToolInput in) {
        Book book = books.get(in.id("book_id"));
        if (in.text("note") != null && in.text("add_note") != null) {
            throw ApiProblem.badRequest("note", "Chỉ dùng một trong note và add_note");
        }
        BookService.Draft after = merged(in, book);
        List<Preview.Line> lines = new ArrayList<>();
        // The first line says which book this is, changed or not.
        lines.add(line("Tên", book.getTitle(), after.title()));
        changed(lines, "Tác giả", book.getAuthor(), after.author());
        if (!book.getStatus().equals(after.status())) {
            lines.add(line("Trạng thái", status(book.getStatus()), status(after.status())));
        }
        String fresh = "";
        if (!Objects.equals(book.getCategory(), after.category())) {
            if (after.category() == null) {
                lines.add(line("Loại", book.getCategory(), "(bỏ)"));
            } else {
                fresh = category(lines, book.getCategory(), after.category(), book.getId());
            }
        }
        // Both whole: what a replaced note loses, and where an added line lands, must be there to see.
        changed(lines, "Ghi chú", book.getNote(), after.note());
        if (lines.size() == 1 && book.getTitle().equals(after.title())) {
            throw ApiProblem.badRequest("book_id", "Không có gì thay đổi so với cuốn hiện tại");
        }
        String twin = book.getTitle().equalsIgnoreCase(after.title()) ? "" : twin(lines, after.title(), book.getId());
        return new Preview("Sửa sách", lines, snapshot(book) + fresh + twin);
    }

    private Preview previewDelete(ToolInput in) {
        Book book = books.get(in.id("book_id"));
        List<Preview.Line> lines = new ArrayList<>();
        lines.add(line("Tên", book.getTitle(), null));
        lines.add(line("Tác giả", book.getAuthor(), null));
        lines.add(line("Trạng thái", status(book.getStatus()), null));
        lines.add(line("Loại", book.getCategory(), null));
        lines.add(line("Ghi chú", brief(book.getNote()), null));
        if (book.getFileName() != null) {
            lines.add(line("File PDF", book.getFileName() + " (sẽ bị xóa vĩnh viễn)", null));
        }
        return new Preview(book.getFileName() == null ? "Xóa sách" : "Xóa sách và file PDF", lines, snapshot(book));
    }

    /** The book as it is, with what the model asked to change laid over it. */
    private static BookService.Draft merged(ToolInput in, Book book) {
        String note = book.getNote();
        if (in.text("add_note") != null) {
            note = note == null ? in.text("add_note") : note + "\n" + in.text("add_note");
        } else if (in.text("note") != null) {
            note = orNone(in.text("note"));
        }
        if (NONE.equals(in.text("title")) || NONE.equals(in.text("status"))) {
            throw ApiProblem.badRequest("title", "Sách luôn phải có tên và trạng thái");
        }
        return new BookService.Draft(
                Objects.requireNonNullElse(in.text("title"), book.getTitle()),
                in.text("author") == null ? book.getAuthor() : orNone(in.text("author")),
                Objects.requireNonNullElse(in.text("status"), book.getStatus()),
                note,
                in.text("category") == null ? book.getCategory() : orNone(clean(in.text("category"))));
    }

    /**
     * Adds the category line, spelled as the service will store it and marked when no other book has it.
     *
     * @return what to add to the card's snapshot, so that the mark cannot be out of date when confirmed
     */
    private String category(List<Preview.Line> lines, String before, String asked, UUID self) {
        if (asked == null) {
            return "";
        }
        // Changing only the case of this book's own category names nothing new.
        boolean own = asked.equalsIgnoreCase(before);
        // Oldest last in the list, and the oldest spelling is the one the service keeps.
        String known = books.list(null, null).stream()
                .filter(b -> !b.getId().equals(self) && asked.equalsIgnoreCase(b.getCategory()))
                .reduce((newer, older) -> older)
                .map(Book::getCategory)
                .orElse(null);
        String stored = known == null ? asked : known;
        if (!stored.equals(before)) {
            lines.add(line("Loại", before, known == null && !own ? stored + " (mới)" : stored));
        }
        return "|category:" + (known == null ? "new" : known);
    }

    /** Two books of one name are allowed; the card says so. */
    private String twin(List<Preview.Line> lines, String title, UUID self) {
        boolean there = books.list(null, null).stream()
                .anyMatch(b -> !b.getId().equals(self) && b.getTitle().equalsIgnoreCase(title));
        if (!there) {
            return "";
        }
        lines.add(line("Lưu ý", null, "Đã có cuốn cùng tên"));
        return "|twin";
    }

    /** Without the page being read, so reading does not outdate a card. */
    private String snapshot(Book b) {
        try {
            return json.writeValueAsString(Arrays.asList(b.getTitle(), b.getAuthor(), b.getStatus(), b.getCategory(),
                    b.getNote(), b.getFileName(), b.getFileSize()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void changed(List<Preview.Line> lines, String label, String before, String after) {
        if (!Objects.equals(before, after)) {
            lines.add(line(label, before, after == null ? "(bỏ)" : after));
        }
    }

    private static String status(String code) {
        return switch (code) {
            case "want" -> "Muốn đọc";
            case "reading" -> "Đang đọc";
            case "done" -> "Đã đọc";
            default -> code; // the service refuses it by name right after
        };
    }

    private static String orNone(String raw) {
        return NONE.equals(raw) ? null : raw;
    }

    /** A category the way the service stores it. */
    private static String clean(String category) {
        return category == null ? null : category.replaceAll("(?U)\\s+", " ").strip();
    }

    private static String brief(String text) {
        return text == null || text.length() <= SHOWN ? text : text.substring(0, SHOWN) + "…";
    }

    private static Preview.Line line(String label, String before, String after) {
        return new Preview.Line(label, before, after);
    }
}
