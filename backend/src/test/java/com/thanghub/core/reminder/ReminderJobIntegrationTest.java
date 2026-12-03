package com.thanghub.core.reminder;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.annotation.DirtiesContext;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** The background scan itself: a due reminder shows without anyone calling the service. */
@Testcontainers
@DirtiesContext // the scanner must not outlive its database
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    "app.reminders.initial-delay-ms=0",
    "app.reminders.scan-ms=200"
})
class ReminderJobIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired ReminderService reminders;

    @Test
    void showsADueReminderOnItsOwn() throws Exception {
        Instant soon = Instant.now().plusSeconds(1);
        reminders.schedule("test.job", UUID.randomUUID(), "Đến hạn", soon, soon);
        long deadline = System.nanoTime() + 15_000_000_000L;
        while (reminders.showing().isEmpty() && System.nanoTime() < deadline) {
            Thread.sleep(100);
        }
        assertThat(reminders.showing()).extracting(Reminder::getTitle).containsExactly("Đến hạn");
    }
}
