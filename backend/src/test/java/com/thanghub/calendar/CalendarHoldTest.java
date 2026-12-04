package com.thanghub.calendar;

import static org.assertj.core.api.Assertions.assertThat;

import com.thanghub.core.reminder.ReminderService;
import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** A hold on a series that is then thrown away, as a chat preview does, must not cost it its next reminder. */
@Testcontainers
@SpringBootTest(properties = {
    "app.allowed-email=owner@example.com",
    "app.jwt.secret=test-secret-test-secret-test-secret-0123456789",
    "app.frontend-url=http://localhost:5173",
    "app.reminders.initial-delay-ms=3600000"
})
class CalendarHoldTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired CalendarService calendar;
    @Autowired ReminderService reminders;
    @Autowired PlatformTransactionManager transactions;
    @Autowired JdbcTemplate jdbc;

    @Test
    void theScanWaitsForAHeldSeriesAndStillPlansItsNextTime() throws Exception {
        CalendarEvent series = calendar.create(new CalendarService.Draft("Hằng ngày",
                LocalDate.now(CalendarService.LOCAL_ZONE).plusDays(2).toString(), "09:00", null, "0", "daily"));
        jdbc.update("update core_reminder set due_at = now(), next_at = now()");
        CountDownLatch held = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CompletableFuture<Void> preview = CompletableFuture.runAsync(() ->
                new TransactionTemplate(transactions).executeWithoutResult(status -> {
                    status.setRollbackOnly();
                    calendar.get(series.getId());
                    held.countDown();
                    try {
                        release.await(10, TimeUnit.SECONDS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }));
        assertThat(held.await(10, TimeUnit.SECONDS)).isTrue();
        CompletableFuture<Integer> scan = CompletableFuture.supplyAsync(reminders::deliverDue);
        Thread.sleep(500);
        assertThat(scan).isNotDone();
        release.countDown();
        preview.get(10, TimeUnit.SECONDS);
        assertThat(scan.get(10, TimeUnit.SECONDS)).isOne();
        assertThat(jdbc.queryForObject("select count(*) from core_reminder where delivered_at is null", Integer.class))
                .isOne();
    }
}
