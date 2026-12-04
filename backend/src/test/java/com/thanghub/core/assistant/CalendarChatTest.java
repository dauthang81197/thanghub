package com.thanghub.core.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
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

/** Calendar and reminders through the chat with a scripted model. */
@Testcontainers
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    "app.assistant.api-key=test-key",
    "app.assistant.query-password=read-only",
    "app.reminders.initial-delay-ms=3600000"
})
class CalendarChatTest {
    private static final FakeClaude CLAUDE = new FakeClaude();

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

    final LocalDate later = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(3);

    @BeforeEach
    void cleanUp() {
        for (String table : List.of("core_reminder", "cal_event", "core_chat_message")) {
            jdbc.update("delete from " + table);
        }
        CLAUDE.reset();
    }

    private ChatService.Exchange send(String text) {
        return chat.send(new ChatService.Incoming(UUID.randomUUID().toString(), text, null, null));
    }

    private ChatService.Exchange confirm(ChatService.Exchange e) {
        return chat.confirm(e.row().getId());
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

    private String createWeekly() {
        CLAUDE.calls("add_event", args("title", "Họp nhóm", "date", later.toString(), "time", "09:00", "lead", "30",
                "repeat", "weekly", "note", "phòng 2"));
        CLAUDE.says("Xác nhận nhé.");
        confirm(send("họp nhóm hằng tuần"));
        CLAUDE.reset();
        return jdbc.queryForObject("select id::text from cal_event where title = 'Họp nhóm'", String.class);
    }

    @Test
    void anEventAndItsReminderAppearOnlyAfterConfirmation() {
        CLAUDE.calls("add_event", args("title", "Họp", "date", later.toString(), "time", "09:00", "lead", "30"));
        CLAUDE.says("Xác nhận nhé.");
        ChatService.Exchange card = send("9h họp, nhắc trước 30 phút");
        assertThat(shown(card)).contains("Thêm sự kiện", "Họp", "09:00", "Trước 30 phút", "Không lặp")
                .doesNotContain("sẽ không nhắc");
        assertThat(count("cal_event")).isZero();
        assertThat(count("core_reminder")).isZero();
        assertThat(CLAUDE.sent.get(0)).contains("Bây giờ (giờ Việt Nam)", "task chưa hỗ trợ", "ai.calendar_events",
                "ai.reminders", "amount là tiền VND");

        assertThat(confirm(card).row().getStatus()).isEqualTo("done");
        assertThat(jdbc.queryForObject(
                "select extract(epoch from event_at - due_at)::int from core_reminder", Integer.class)).isEqualTo(1800);
    }

    @Test
    void aPastOneOffSaysItWillNotRemindAndAnUnknownLeadMakesNoCard() {
        CLAUDE.calls("add_event", args("title", "Cũ", "date", "2020-01-01", "time", "09:00"));
        CLAUDE.says("Ok.");
        assertThat(shown(send("ghi sự kiện cũ"))).contains("sẽ không nhắc");

        CLAUDE.reset();
        CLAUDE.calls("add_event", args("title", "X", "date", later.toString(), "time", "09:00", "lead", "120"));
        CLAUDE.calls("add_event", args("title", "X", "date", later.toString()));
        CLAUDE.says("Chỉ có 0, 10, 30, 60 phút và 1 ngày.");
        ChatService.Exchange none = send("nhắc trước 2 tiếng");
        assertThat(none.actions()).isEmpty();
        assertThat(CLAUDE.sent.get(1)).contains("is_error\":true", "Mức nhắc phải là");
        assertThat(CLAUDE.sent.get(2)).contains("Thiếu time");

        CLAUDE.reset();
        CLAUDE.says("Task chưa hỗ trợ, đặt vào lịch nhé?");
        assertThat(send("mai nộp báo cáo").row().getStatus()).isEqualTo("none");
    }

    @Test
    void editingAndDeletingASeriesSaySoAndRefuseIfItMoved() {
        String id = createWeekly();
        CLAUDE.calls("find_events", args("text", "PHÒNG"));
        CLAUDE.calls("update_event", args("event_id", id, "time", "10:00", "note", "none"));
        CLAUDE.says("Sửa nhé.");
        ChatService.Exchange edit = send("dời họp sang 10h, bỏ ghi chú");
        assertThat(CLAUDE.sent.get(1)).contains(id, "Họp nhóm");
        assertThat(shown(edit)).contains("cả chuỗi", "before=09:00, after=10:00", "(bỏ)");
        confirm(edit);
        assertThat(jdbc.queryForObject("select note from cal_event", String.class)).isNull();
        assertThat(jdbc.queryForObject(
                "select (starts_at at time zone 'Asia/Ho_Chi_Minh')::time::text from cal_event", String.class))
                .isEqualTo("10:00:00");
        assertThat(count("core_reminder")).isOne();

        CLAUDE.reset();
        CLAUDE.calls("delete_event", args("event_id", id));
        CLAUDE.says("Xóa nhé.");
        ChatService.Exchange removal = send("xóa họp nhóm");
        assertThat(shown(removal)).contains("Xóa sự kiện lặp (cả chuỗi)");
        jdbc.update("update cal_event set title = 'Khác'");
        assertThat(confirm(removal).row().getStatus()).isEqualTo("failed");
        assertThat(count("cal_event")).isOne();

        CLAUDE.reset();
        CLAUDE.calls("delete_event", args("event_id", id));
        CLAUDE.says("Xóa nhé.");
        confirm(send("xóa lại"));
        assertThat(count("cal_event")).isZero();
        assertThat(count("core_reminder")).isZero();
    }

    @Test
    void lookingAtTheCalendarAnswersFromIt() {
        createWeekly();
        CLAUDE.calls("list_events", args("from", later.toString(), "to", later.plusDays(14).toString()));
        CLAUDE.calls("list_events", args("from", later.toString(), "to", later.plusDays(90).toString()));
        CLAUDE.calls("query_data", args("sql", "select title, starts_at_vietnam from ai.calendar_events"));
        CLAUDE.says("Có 3 buổi.");
        assertThat(send("hai tuần tới có gì").actions()).isEmpty();
        assertThat(CLAUDE.sent.get(1)).contains("count\\\":3");
        assertThat(CLAUDE.sent.get(2)).contains("62 ngày");
        assertThat(CLAUDE.sent.get(3)).contains(later + " 09:00:00");
        assertThat(query.query("select event_at_vietnam::time::text from ai.reminders").get("rows"))
                .isEqualTo(List.of(List.of("09:00:00")));
        assertThat((List<?>) query.query("select * from ai.reminders").get("rows")).hasSize(1);
    }

    @Test
    void searchesPutWhatIsStillToComeFirstAndOneEndOfARangeIsEnough() {
        for (int i = 1; i <= 55; i++) {
            jdbc.update("insert into cal_event (id, title, starts_at, lead_minutes, repeat_kind, created_at) values "
                    + "(gen_random_uuid(), ?, now() - make_interval(days => ?), 0, 'none', now())", "họp cũ " + i, i);
        }
        createWeekly();
        CLAUDE.calls("find_events", args("text", "họp"));
        CLAUDE.calls("list_events", args("from", later.toString()));
        CLAUDE.says("Ok.");
        send("họp nào");
        assertThat(CLAUDE.sent.get(1)).contains("count\\\":56", "Họp nhóm", "họp cũ 1\\\"").doesNotContain("họp cũ 55");
        assertThat(CLAUDE.sent.get(2)).contains("count\\\":5", "truncated\\\":false");
    }

    @Test
    void aCardThatDidNotWarnGoesStaleOnceItsReminderMomentPasses() throws InterruptedException {
        java.time.ZonedDateTime soon = java.time.ZonedDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusMinutes(1)
                .truncatedTo(java.time.temporal.ChronoUnit.MINUTES);
        CLAUDE.calls("add_event", args("title", "Sắp", "date", soon.toLocalDate().toString(), "time",
                soon.toLocalTime().toString()));
        CLAUDE.says("Ok.");
        ChatService.Exchange card = send("sắp tới");
        Thread.sleep(java.time.Duration.between(java.time.Instant.now(), soon.toInstant()).toMillis() + 500);
        assertThat(confirm(card).row().getStatus()).isEqualTo("failed");
        assertThat(count("cal_event")).isZero();
    }

    @Test
    void showingRemindersAreDismissedOrSnoozedOnlyAfterConfirmation() {
        for (String title : List.of("Uống thuốc", "Gọi mẹ")) {
            jdbc.update("insert into core_reminder (id, source_type, source_id, title, event_at, due_at, next_at, "
                    + "delivered_at, first_delivered_at, created_at) values (gen_random_uuid(), 'calendar.event', "
                    + "gen_random_uuid(), ?, now(), now(), now(), now(), now(), now())", title);
        }
        List<String> ids = jdbc.queryForList("select id::text from core_reminder order by title desc", String.class);
        CLAUDE.calls("list_reminders", args());
        CLAUDE.calls("snooze_reminder", args("reminder_id", ids.get(0)));
        CLAUDE.calls("reminder_seen", args("reminder_id", ids.get(1)));
        CLAUDE.says("Xác nhận nhé.");
        ChatService.Exchange card = send("hoãn uống thuốc, gọi mẹ xem rồi");
        assertThat(CLAUDE.sent.get(1)).contains("Uống thuốc", "Gọi mẹ");
        assertThat(jdbc.queryForObject("select count(*) from core_reminder where delivered_at is not null "
                + "and seen_at is null", Integer.class)).isEqualTo(2);
        assertThat(confirm(card).row().getStatus()).isEqualTo("done");
        assertThat(jdbc.queryForObject("select count(*) from core_reminder where seen_at is not null", Integer.class))
                .isOne();
        assertThat(jdbc.queryForObject("select count(*) from core_reminder where delivered_at is null "
                + "and next_at > now()", Integer.class)).isOne();

        CLAUDE.reset();
        jdbc.update("update core_reminder set delivered_at = now(), seen_at = null");
        CLAUDE.calls("reminder_seen", args("reminder_id", ids.get(0)));
        CLAUDE.says("Ok.");
        ChatService.Exchange gone = send("xem rồi");
        jdbc.update("update core_reminder set seen_at = now()");
        ChatService.Exchange refused = confirm(gone);
        assertThat(refused.row().getStatus()).isEqualTo("failed");
        assertThat(refused.row().getStatusNote()).contains("không còn hiện");
    }
}
