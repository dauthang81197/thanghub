package com.thanghub.core.reminder;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Scans every 15 seconds, so a reminder shows well within a minute of its time (AD-4: no queue). */
@Configuration
@EnableScheduling
class ReminderJob {
    private final ReminderService reminders;

    ReminderJob(ReminderService reminders) {
        this.reminders = reminders;
    }

    @Scheduled(fixedDelayString = "${app.reminders.scan-ms:15000}", initialDelayString = "${app.reminders.initial-delay-ms:5000}")
    void scan() {
        reminders.deliverDue();
    }
}
