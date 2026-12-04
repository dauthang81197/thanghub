package com.thanghub.core.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Exchanges stored by the first, expense-only chat survive the move and still say what they recorded. */
@Testcontainers
class ChatMigrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    void oldExchangesKeepWhatTheyRecorded() {
        var source = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        Flyway.configure().dataSource(source).target("15").load().migrate();
        var jdbc = new JdbcTemplate(source);
        jdbc.execute("insert into core_category (id, name, created_at) values ('00000000-0000-0000-0000-000000000001', 'Ăn uống', now())");
        jdbc.execute("insert into expense_entry (id, kind, amount, occurred_on, category_id, created_at) values "
                + "('00000000-0000-0000-0000-000000000002', 'expense', 45000, '2026-12-01', "
                + "'00000000-0000-0000-0000-000000000001', now())");
        jdbc.execute("insert into expense_chat_message (id, text, reply, entry_ids, created_at) values "
                + "(gen_random_uuid(), 'phở', 'Đã ghi.', '00000000-0000-0000-0000-000000000002', now()), "
                + "(gen_random_uuid(), 'chào', 'Chào bạn.', '', now())");

        Flyway.configure().dataSource(source).load().migrate();

        assertThat(jdbc.queryForList("select reply from core_chat_message order by reply desc", String.class))
                .containsExactly("Đã ghi.\n• Chi 45000 ₫, Ăn uống, 01/12/2026", "Chào bạn.");
    }
}
