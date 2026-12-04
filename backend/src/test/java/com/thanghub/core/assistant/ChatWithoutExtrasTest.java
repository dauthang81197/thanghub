package com.thanghub.core.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.ErrorResponseException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** No API key and no read-only password: the app starts, the chat says so, and the read-only login is off. */
@Testcontainers
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    "app.assistant.api-key=",
    "app.assistant.query-password="
})
class ChatWithoutExtrasTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired ChatService chat;
    @Autowired QueryTool query;
    @Autowired JdbcTemplate jdbc;

    @Test
    void theRestWorksWithoutThem() throws Exception {
        assertThatThrownBy(() -> chat.send(new ChatService.Incoming(
                        "7b0c2f4e-1f0a-4a55-9d1e-0c9b6a3f2d11", "x", null, null)))
                .isInstanceOfSatisfying(ErrorResponseException.class,
                        e -> assertThat(e.getStatusCode().value()).isEqualTo(503));
        assertThat(query.tool()).isEmpty();

        jdbc.execute("alter role " + QueryTool.ROLE + " login password 'left-over'");
        query.run(null);
        assertThat(jdbc.queryForObject("select rolcanlogin from pg_roles where rolname = ?", Boolean.class,
                QueryTool.ROLE)).isFalse();
    }
}
