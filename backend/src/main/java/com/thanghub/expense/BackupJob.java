package com.thanghub.expense;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Looks for changes every five minutes, so many edits in a row make one upload. Off unless asked for: a developer's
 * machine holding the same storage keys must not overwrite the server's backups.
 */
@Component
@ConditionalOnProperty(name = "app.expense.backup.auto", havingValue = "true")
class BackupJob {
    private final BackupService backups;

    BackupJob(BackupService backups) {
        this.backups = backups;
    }

    @Scheduled(fixedDelayString = "${app.expense.backup.scan-ms:300000}",
            initialDelayString = "${app.expense.backup.initial-delay-ms:60000}")
    void scan() {
        backups.backUpIfChanged();
    }
}
