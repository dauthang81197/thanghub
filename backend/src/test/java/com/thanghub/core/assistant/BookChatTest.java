package com.thanghub.core.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Books through the chat with a scripted model; a stand-in file store records what is deleted from it. */
@Testcontainers
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    "app.assistant.api-key=test-key",
    "app.assistant.query-password=read-only",
    "app.reminders.initial-delay-ms=3600000",
    "app.r2.access-key-id=id",
    "app.r2.secret-access-key=secret",
    "app.r2.bucket=library"
})
class BookChatTest {
    private static final FakeClaude CLAUDE = new FakeClaude();
    private static final List<String> STORE = new CopyOnWriteArrayList<>();
    private static final HttpServer R2 = store();

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void outside(DynamicPropertyRegistry registry) {
        registry.add("app.assistant.base-url", CLAUDE::url);
        registry.add("app.r2.endpoint", () -> "http://127.0.0.1:" + R2.getAddress().getPort());
    }

    private static HttpServer store() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", exchange -> {
                STORE.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
                exchange.sendResponseHeaders(204, -1);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Autowired ChatService chat;
    @Autowired QueryTool query;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void cleanUp() {
        jdbc.update("delete from book_book");
        jdbc.update("delete from core_chat_message");
        CLAUDE.reset();
        STORE.clear();
    }

    private ChatService.Exchange send(String text) {
        return chat.send(new ChatService.Incoming(UUID.randomUUID().toString(), text, null, null));
    }

    private ChatService.Exchange confirm(ChatService.Exchange e) {
        return chat.confirm(e.row().getId());
    }

    private ChatService.Exchange propose(String tool, String... pairs) {
        CLAUDE.reset();
        CLAUDE.calls(tool, args(pairs));
        CLAUDE.says("Xác nhận nhé.");
        return send(tool);
    }

    private static Map<String, String> args(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }

    private static String shown(ChatService.Exchange e) {
        return e.actions().stream().map(a -> a.preview().title() + " " + a.preview().lines())
                .reduce("", (x, y) -> x + y + "\n");
    }

    private int books() {
        return jdbc.queryForObject("select count(*) from book_book", Integer.class);
    }

    private String one(String column) {
        return jdbc.queryForObject("select " + column + " from book_book", String.class);
    }

    private String seed(String title, String category, String file) {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into book_book (id, title, status, category, file_key, file_name, file_size)"
                + " values (?, ?, 'want', ?, ?, ?, ?)", id, title, category,
                file == null ? null : "books/" + id + "/a.pdf", file, file == null ? null : 10L);
        return id.toString();
    }

    @Test
    void aBookAppearsOnlyAfterConfirmationWithOnlyWhatWasSaid() {
        seed("Atomic Habits", "Kỹ năng", null);
        ChatService.Exchange card = propose("add_book", "title", "atomic habits", "category", "kỹ  NĂNG");
        assertThat(shown(card)).contains("Thêm sách", "Muốn đọc", "after=Kỹ năng", "Đã có cuốn cùng tên")
                .doesNotContain("(mới)");
        assertThat(CLAUDE.sent.get(0)).contains("Loại sách đang có: Kỹ năng", "ai.books", "chi tiêu, task, lịch, nhắc việc và sách");
        assertThat(books()).isOne();
        assertThat(confirm(card).row().getStatus()).isEqualTo("done");
        assertThat(books()).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from book_book where author is null and category = 'Kỹ năng'",
                Integer.class)).isEqualTo(2);

        assertThat(shown(propose("add_book", "title", "Mới", "category", "Văn"))).contains("Văn (mới)");
        assertThat(propose("add_book", "author", "Ai đó").actions()).isEmpty();
        assertThat(CLAUDE.sent.get(1)).contains("Thiếu title");
    }

    @Test
    void anEditChangesOnlyWhatWasNamedAndANoteIsAddedToTheOldOne() {
        String id = seed("Atomic Habits", "Kỹ năng", null);
        jdbc.update("update book_book set author = 'James Clear', note = 'chương 1'");
        ChatService.Exchange card = propose("update_book", "book_id", id, "status", "done", "add_note", "chương 2 hay",
                "author", "none");
        assertThat(shown(card)).contains("before=Muốn đọc, after=Đã đọc", "before=James Clear, after=(bỏ)",
                "before=chương 1, after=chương 1\nchương 2 hay").doesNotContain("label=Loại");
        assertThat(confirm(card).row().getStatus()).isEqualTo("done");
        assertThat(one("note")).isEqualTo("chương 1\nchương 2 hay");
        assertThat(one("author")).isNull();
        assertThat(one("category")).isEqualTo("Kỹ năng");

        assertThat(propose("update_book", "book_id", id, "status", "done").actions()).isEmpty();
        assertThat(CLAUDE.sent.get(1)).contains("Không có gì thay đổi");
        assertThat(propose("update_book", "book_id", id, "status", "none").actions()).isEmpty();
        assertThat(CLAUDE.sent.get(1)).contains("luôn phải có tên và trạng thái");
        assertThat(propose("update_book", "book_id", id, "add_note", "x".repeat(5000)).actions()).isEmpty();
        assertThat(CLAUDE.sent.get(1)).contains("Ghi chú tối đa");
    }

    @Test
    void theFileGoesOnlyWhenADeletionIsConfirmedAndWritten() {
        String id = seed("Sách PDF", null, "sach.pdf");
        ChatService.Exchange cancelled = propose("delete_book", "book_id", id);
        assertThat(shown(cancelled)).contains("Xóa sách và file PDF", "sach.pdf (sẽ bị xóa vĩnh viễn)");
        chat.cancel(cancelled.row().getId());
        assertThat(STORE).isEmpty();

        // Reading on does not outdate a card, but a change to the book does, and then nothing is deleted.
        ChatService.Exchange stale = propose("delete_book", "book_id", id);
        jdbc.update("update book_book set note = 'đã đổi'");
        assertThat(confirm(stale).row().getStatus()).isEqualTo("failed");
        assertThat(books()).isOne();
        assertThat(STORE).isEmpty();

        // A later change in the same card fails: the whole card is undone and the file stays.
        String other = seed("Khác", null, null);
        CLAUDE.reset();
        CLAUDE.calls("delete_book", args("book_id", id));
        CLAUDE.calls("update_book", args("book_id", other, "status", "reading"));
        CLAUDE.says("Hai thay đổi.");
        ChatService.Exchange both = send("xóa và sửa");
        jdbc.update("delete from book_book where id = ?::uuid", other);
        assertThat(confirm(both).row().getStatus()).isEqualTo("failed");
        assertThat(books()).isOne();
        assertThat(STORE).isEmpty();

        ChatService.Exchange confirmed = propose("delete_book", "book_id", id);
        jdbc.update("update book_book set last_page = 7");
        assertThat(STORE).isEmpty();
        assertThat(confirm(confirmed).row().getStatus()).isEqualTo("done");
        assertThat(books()).isZero();
        assertThat(STORE).containsExactly("DELETE /library/books/" + id + "/a.pdf");
    }

    @Test
    void aCategoryInAnotherCaseIsNeitherNewNorAnEmptyChange() {
        String id = seed("Một", "Kỹ năng", null);
        assertThat(shown(propose("update_book", "book_id", id, "category", "kỹ năng")))
                .contains("before=Kỹ năng, after=kỹ năng").doesNotContain("(mới)");

        seed("Hai", "Kỹ năng", null);
        assertThat(propose("update_book", "book_id", id, "category", "KỸ NĂNG").actions()).isEmpty();
        assertThat(CLAUDE.sent.get(1)).contains("Không có gì thay đổi");
    }

    @Test
    void aShortenedNoteSaysSoAndCanBeReadWhole() {
        String id = seed("Dài", null, null);
        jdbc.update("update book_book set note = repeat('a', 300) || 'hết'");
        for (int i = 0; i < 5; i++) {
            seed("Dài " + i, null, null);
        }
        CLAUDE.calls("find_books", args("text", "Dài"));
        CLAUDE.calls("find_books", args("book_id", id));
        CLAUDE.says("Đây.");
        send("đọc ghi chú");
        assertThat(CLAUDE.sent.get(1)).contains("note_shortened\\\":true").doesNotContain("aaahết");
        assertThat(CLAUDE.sent.get(2).substring(CLAUDE.sent.get(2).lastIndexOf("tool_result")))
                .contains("aaahết", "count\\\":1");
    }

    @Test
    void findingAndAnalysingAnswerAtOnce() {
        seed("Dune", "Văn", "dune.pdf");
        seed("Emma", "Văn", null);
        jdbc.update("update book_book set status = 'reading', last_page = 42 where title = 'Dune'");
        CLAUDE.calls("find_books", args("status", "reading"));
        CLAUDE.says("Dune, trang 42.");
        assertThat(send("đang đọc cuốn nào").actions()).isEmpty();
        assertThat(CLAUDE.sent.get(1)).contains("Dune", "dune.pdf", "last_page\\\":42", "count\\\":1")
                .doesNotContain("Emma", "books/");

        var read = (AssistantTool.Read) query.tool().orElseThrow();
        var sql = new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode()
                .put("sql", "select category, count(*) from ai.books group by category");
        assertThat(String.valueOf(read.read().apply(new ToolInput(sql)))).contains("Văn", "2");
    }
}
