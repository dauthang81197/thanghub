package com.thanghub.core.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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

/** Tasks through the chat with a scripted model. */
@Testcontainers
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    "app.assistant.api-key=test-key",
    "app.assistant.query-password=read-only",
    "app.reminders.initial-delay-ms=3600000"
})
class TaskChatTest {
    private static final FakeClaude CLAUDE = new FakeClaude();
    private static final UUID HOURS = UUID.fromString("019b1111-0000-7000-8000-000000000001");
    private static final UUID PLACE = UUID.fromString("019b1111-0000-7000-8000-000000000002");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void claude(DynamicPropertyRegistry registry) {
        registry.add("app.assistant.base-url", CLAUDE::url);
    }

    @Autowired ChatService chat;
    @Autowired QueryTool query;
    @Autowired JdbcTemplate jdbc;

    final LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    final LocalDate later = today.plusDays(3);

    @BeforeEach
    void cleanUp() {
        for (String table : List.of("core_reminder", "task_item", "task_creation", "task_column", "core_chat_message")) {
            jdbc.update("delete from " + table);
        }
        jdbc.update("delete from task_option where property in ('tags') or name = 'Báo cáo'");
        jdbc.update("insert into task_column (id, name, kind, position) values (?, 'Số giờ', 'number', 1)", HOURS);
        jdbc.update("insert into task_column (id, name, kind, position) values (?, 'Nơi', 'select', 2)", PLACE);
        jdbc.update("insert into task_option (id, property, name, color, position, column_id)"
                + " values (gen_random_uuid(), ?, 'Văn phòng', 'blue', 1, ?)", PLACE.toString(), PLACE);
        CLAUDE.reset();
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

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    private String one(String sql) {
        return jdbc.queryForObject(sql, String.class);
    }

    private String create(String title, String... more) {
        String[] pairs = new String[more.length + 2];
        pairs[0] = "title";
        pairs[1] = title;
        System.arraycopy(more, 0, pairs, 2, more.length);
        assertThat(confirm(propose("add_task", pairs)).row().getStatus()).isEqualTo("done");
        return jdbc.queryForObject("select id::text from task_item where title = ?", String.class, title);
    }

    @Test
    void aTaskWithNewTagsAndColumnCellsAppearsOnlyAfterConfirmation() {
        ChatService.Exchange card = propose("add_task", "title", "Nộp báo cáo", "priority", "high", "due_date",
                later.toString(), "tags", "gấp", "type", "Báo cáo", "values", "{\"số giờ\":\"3,50\",\"Nơi\":\"văn phòng\"}");
        assertThat(shown(card)).contains("Thêm task", "Nộp báo cáo", "High", "Not started", "gấp (mới)",
                "Báo cáo (mới)", "after=3.5", "Văn phòng");
        assertThat(CLAUDE.sent.get(0)).contains("Not started", "Số giờ (number)", "ai.tasks", "chi tiêu, task, lịch, nhắc việc và sách");
        assertThat(count("task_item")).isZero();
        assertThat(jdbc.queryForObject("select count(*) from task_option where name in ('gấp', 'Báo cáo')", Integer.class)).isZero();

        assertThat(confirm(card).row().getStatus()).isEqualTo("done");
        assertThat(one("select due_has_time::text from task_item")).isEqualTo("false");
        assertThat(one("select o.name from task_item_tag g join task_option o on o.id = g.option_id")).isEqualTo("gấp");
        assertThat(count("task_value")).isOne();
        assertThat(count("task_value_choice")).isOne();
        assertThat(count("task_creation")).isOne();
        assertThat(count("core_reminder")).isZero();
    }

    @Test
    void unknownValuesAndWrongKindsAreRefusedWithTheReason() {
        CLAUDE.calls("add_task", args("title", "X", "priority", "khẩn"));
        CLAUDE.calls("add_task", args("title", "X", "values", "{\"Số giờ\":\"nhiều\"}"));
        CLAUDE.calls("add_task", args("title", "X", "values", "{\"Nơi\":\"Nhà\"}"));
        CLAUDE.calls("add_task", args("title", "X", "values", "{\"Lạ\":\"1\"}"));
        CLAUDE.says("Không làm được.");
        assertThat(send("thêm").actions()).isEmpty();
        assertThat(CLAUDE.sent.get(1)).contains("Ưu tiên không có", "High");
        assertThat(CLAUDE.sent.get(2)).contains("Hãy nhập một số");
        assertThat(CLAUDE.sent.get(3)).contains("Văn phòng");
        assertThat(CLAUDE.sent.get(4)).contains("Không có cột", "Số giờ");
    }

    @Test
    void aReviewTaskThatHasNotPassedItsQuizCannotBeSetDoneFromChat() {
        String id = create("Ôn tiếng Anh: have went");
        UUID note = UUID.randomUUID();
        jdbc.update("insert into eng_note (id, body, status) values (?, 'x', 'done')", note);
        jdbc.update("insert into eng_lesson (id, note_id, position, topic, status, task_id) values (gen_random_uuid(), ?, 0, 't', 'ready', ?::uuid)", note, id);
        try {
            CLAUDE.reset();
            CLAUDE.calls("update_task", args("task_id", id, "status", "Done"));
            CLAUDE.says("Không làm được.");
            assertThat(send("xong rồi").actions()).isEmpty();
            assertThat(CLAUDE.sent.get(1)).contains("trắc nghiệm", "8/10");
            assertThat(one("select s.name from task_item t join task_option s on s.id = t.status_id")).isEqualTo("Not started");

            jdbc.update("update eng_lesson set passed_at = now()");
            assertThat(confirm(propose("update_task", "task_id", id, "status", "Done")).row().getStatus()).isEqualTo("done");
            assertThat(one("select s.name from task_item t join task_option s on s.id = t.status_id")).isEqualTo("Done");
        } finally {
            jdbc.update("delete from eng_note where id = ?", note);
        }
    }

    @Test
    void anEditChangesOnlyWhatWasNamedAndCanEmptyCells() {
        String id = create("Báo cáo tuần", "due_date", later.toString(), "due_time", "17:00", "tags", "gấp, nhà",
                "priority", "Low", "values", "{\"Số giờ\":\"2\"}");
        LocalDate moved = later.plusDays(1);
        ChatService.Exchange card = propose("update_task", "task_id", id, "status", "done", "due_date", moved.toString(),
                "remove_tags", "NHÀ", "priority", "none", "values", "{\"Số giờ\":null}");
        assertThat(shown(card)).contains("before=Not started, after=Done", "17:00", "before=gấp, nhà, after=gấp",
                "before=Low, after=(bỏ)", "before=2, after=(bỏ)").doesNotContain("Mô tả");
        assertThat(confirm(card).row().getStatus()).isEqualTo("done");
        assertThat(one("select s.name from task_item t join task_option s on s.id = t.status_id")).isEqualTo("Done");
        assertThat(one("select to_char(due_at at time zone 'Asia/Ho_Chi_Minh', 'YYYY-MM-DD HH24:MI') from task_item"))
                .isEqualTo(moved + " 17:00");
        assertThat(count("task_item_tag")).isOne();
        assertThat(count("task_value")).isZero();

        CLAUDE.reset();
        CLAUDE.calls("update_task", args("task_id", id, "status", "none"));
        CLAUDE.calls("update_task", args("task_id", id, "status", "Done"));
        CLAUDE.says("Không có gì để làm.");
        assertThat(send("bỏ trạng thái").actions()).isEmpty();
        assertThat(CLAUDE.sent.get(1)).contains("luôn phải có trạng thái");
        assertThat(CLAUDE.sent.get(2)).contains("Không có gì thay đổi");
    }

    @Test
    void severalChangesShareOneCardEvenWhenTheyShareANewTag() {
        String a = create("A");
        String b = create("B");
        CLAUDE.reset();
        CLAUDE.calls("update_task", args("task_id", a, "add_tags", "đợt"));
        CLAUDE.calls("update_task", args("task_id", b, "add_tags", "đợt"));
        CLAUDE.calls("update_task", args("task_id", a, "due_date", later.toString()));
        CLAUDE.says("Ba thay đổi.");
        ChatService.Exchange card = send("gắn tag đợt cho cả hai và đặt hạn A");
        assertThat(card.actions()).hasSize(3);
        assertThat(confirm(card).row().getStatus()).isEqualTo("done");
        assertThat(count("task_item_tag")).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from task_option where name = 'đợt'", Integer.class)).isOne();
    }

    @Test
    void aCardWhoseTaskOrValueMovedWritesNothing() {
        String id = create("Cũ", "tags", "nhà");
        ChatService.Exchange delete = propose("delete_task", "task_id", id);
        assertThat(shown(delete)).contains("Xóa task", "Cũ", "nhà");
        jdbc.update("update task_item set description = 'đã đổi'");
        assertThat(confirm(delete).row().getStatus()).isEqualTo("failed");
        assertThat(count("task_item")).isOne();

        // The tag shown as existing is gone by the time of confirming: it is not brought back silently.
        ChatService.Exchange add = propose("add_task", "title", "Mới", "tags", "nhà");
        jdbc.update("delete from task_item_tag");
        jdbc.update("delete from task_option where name = 'nhà'");
        assertThat(confirm(add).row().getStatus()).isEqualTo("failed");
        assertThat(count("task_item")).isOne();

        ChatService.Exchange again = propose("delete_task", "task_id", id);
        assertThat(confirm(again).row().getStatus()).isEqualTo("done");
        assertThat(count("task_item")).isZero();
    }

    @Test
    void findingAndAnalysingAnswerAtOnce() {
        create("Trễ", "due_date", today.minusDays(1).toString(), "values", "{\"Số giờ\":\"2\",\"Nơi\":\"Văn phòng\"}");
        create("Trễ đã xong", "due_date", today.minusDays(2).toString(), "status", "Done");
        create("Hôm nay", "due_date", today.toString());
        create("Không hạn");

        CLAUDE.reset();
        CLAUDE.calls("find_tasks", args("state", "overdue"));
        CLAUDE.says("Một task quá hạn.");
        assertThat(send("task nào quá hạn").actions()).isEmpty();
        // Earlier cards are remembered in the request, so only the tool's answer is looked at.
        String answer = CLAUDE.sent.get(1).substring(CLAUDE.sent.get(1).indexOf("tool_result"));
        assertThat(answer).contains("count\\\":1", "Trễ", "Văn phòng", today.minusDays(1).toString())
                .doesNotContain("Trễ đã xong");

        assertThat(query.tool()).isPresent();
        assertThat(run("select title, status, done, due_date_vietnam from ai.tasks where title = 'Trễ'"))
                .contains("Not started", today.minusDays(1).toString());
        assertThat(run("select column_name, value from ai.task_values order by column_name"))
                .contains("Văn phòng", "Số giờ", "2");
        assertThat(run("select count(*) from ai.task_creations")).contains("4");
    }

    @Test
    void aColumnNamedLikeABuiltInOneKeepsItsOwnLineAndADefaultStatusStaysAsShown() {
        jdbc.update("update task_column set name = 'Hạn' where id = ?", HOURS);
        ChatService.Exchange card = propose("add_task", "title", "Trùng", "due_date", later.toString(),
                "values", "{\"Hạn\":\"7\"}", "type", "Lỗi,  giao diện");
        assertThat(shown(card)).contains("label=Hạn, before=null", "label=Hạn (cột riêng), before=null, after=7",
                "Lỗi, giao diện (mới)", "after=Not started");
        jdbc.update("update task_option set position = -1 where name = 'In progress'");
        try {
            assertThat(confirm(card).row().getStatus()).isEqualTo("done");
            assertThat(one("select s.name from task_item t join task_option s on s.id = t.status_id"))
                    .isEqualTo("Not started");
        } finally {
            jdbc.update("update task_option set position = 2 where name = 'In progress'");
            jdbc.update("update task_item set type_id = null");
            jdbc.update("delete from task_option where name = 'Lỗi, giao diện'");
        }
    }

    @Test
    void filtersNarrowTheSearchAndALongResultSaysThereIsMore() {
        for (int i = 0; i < 55; i++) {
            jdbc.update("insert into task_item (id, title, status_id, due_at, created_at) select gen_random_uuid(),"
                    + " 'việc cũ', id, now() - interval '400 days', now() from task_option where name = 'Done'");
        }
        jdbc.update("update task_column set kind = 'date', name = 'Ngày gửi' where id = ?", HOURS);
        create("việc mới", "due_date", later.toString(), "priority", "High", "tags", "nhà",
                "values", "{\"Ngày gửi\":\"" + later + " 08:30\"}");

        String all = found("text", "VIỆC");
        assertThat(all).contains("count\\\":56", "truncated\\\":true", "việc mới", later + " 08:30");
        assertThat(found("state", "open")).contains("count\\\":1", "việc mới");
        assertThat(found("state", "done")).contains("count\\\":55");
        assertThat(found("priority", "high", "tag", "nhà", "status", "not started")).contains("count\\\":1");
        assertThat(found("due_from", today.toString(), "due_to", later.toString())).contains("count\\\":1");
    }

    private String found(String... filters) {
        CLAUDE.reset();
        CLAUDE.calls("find_tasks", args(filters));
        CLAUDE.says("Đây.");
        send("tìm");
        return CLAUDE.sent.get(1).substring(CLAUDE.sent.get(1).lastIndexOf("tool_result"));
    }

    private String run(String sql) {
        var read = (AssistantTool.Read) query.tool().orElseThrow();
        var input = new com.fasterxml.jackson.databind.ObjectMapper().createObjectNode().put("sql", sql);
        return String.valueOf(read.read().apply(new ToolInput(input)));
    }
}
