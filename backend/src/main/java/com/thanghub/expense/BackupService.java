package com.thanghub.expense;

import com.thanghub.core.web.ApiProblem;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Keeps one backup per day of the exported workbook, the newest {@value #KEEP} days. The file is stored before the row
 * that names it, and old files go only after the new one is safe. One backup runs at a time.
 */
@Service
class BackupService {
    static final int KEEP = 30;
    static final String NOT_CONFIGURED = "Chưa cấu hình nơi sao lưu (Cloudflare R2)";
    static final String UNREACHABLE = "Không kết nối được nơi sao lưu, hãy thử lại sau";
    static final String FAILED = "Không tạo được bản sao lưu";
    private static final Logger LOG = LoggerFactory.getLogger(BackupService.class);

    /** The last attempt that failed, forgotten once one succeeds. */
    record Failure(String reason, Instant at) {}

    record Status(boolean configured, boolean auto, boolean upToDate, Failure failure, List<Backup> files) {}

    record File(LocalDate day, byte[] content) {}

    private final ExportService export;
    private final BackupRepository backups;
    private final BackupStore store;
    private final ExpenseService expenses;
    private final Clock clock;
    private final boolean auto;
    private volatile Failure failure;

    BackupService(ExportService export, BackupRepository backups, BackupStore store, ExpenseService expenses,
            Clock clock, @Value("${app.expense.backup.auto:false}") boolean auto) {
        this.export = export;
        this.backups = backups;
        this.store = store;
        this.expenses = expenses;
        this.clock = clock;
        this.auto = auto;
    }

    /** The workbook as the data is now. */
    File current() {
        ExportService.Snapshot now = export.snapshot();
        return new File(now.content().today(), ExportWorkbook.write(now.content()));
    }

    Status status() {
        List<Backup> files = backups.findAllByOrderByDayDesc();
        boolean upToDate = !files.isEmpty() && files.getFirst().getFingerprint().equals(export.snapshot().fingerprint());
        return new Status(store.configured(), auto, upToDate, failure, files);
    }

    /** Asked for by the owner: backs up even when nothing changed. */
    synchronized Status backUpNow() {
        requireStore();
        ExportService.Snapshot now = export.snapshot();
        if (now.entries() == 0) {
            throw ApiProblem.badRequest("file", "Chưa có khoản nào để sao lưu");
        }
        if (!attempt(now)) {
            throw ApiProblem.of(HttpStatus.SERVICE_UNAVAILABLE, failure.reason());
        }
        return status();
    }

    /**
     * Backs up if what is recorded differs from the newest backup, or the last attempt failed. With no entry at all
     * nothing is written, so an emptied database cannot replace a good backup.
     */
    synchronized void backUpIfChanged() {
        if (!store.configured()) {
            return;
        }
        try {
            ExportService.Snapshot now = export.snapshot();
            List<Backup> files = backups.findAllByOrderByDayDesc();
            boolean unchanged = !files.isEmpty() && files.getFirst().getFingerprint().equals(now.fingerprint());
            if (now.entries() == 0 || (unchanged && failure == null)) {
                return;
            }
            attempt(now);
        } catch (RuntimeException e) {
            LOG.error("Expense backup check failed", e);
            failure = new Failure(FAILED, Instant.now(clock));
        }
    }

    File stored(LocalDate day) {
        Backup backup = backups.findById(day)
                .orElseThrow(() -> ApiProblem.notFound("Không có bản sao lưu của ngày này"));
        requireStore();
        return new File(day, reach(() -> store.get(backup.getObjectKey())));
    }

    private boolean attempt(ExportService.Snapshot now) {
        LocalDate day = expenses.today();
        String key = "backup/expense/chi-tieu-" + day + ".xlsx";
        String reason = FAILED;
        try {
            byte[] content = ExportWorkbook.write(now.content());
            reason = UNREACHABLE;
            store.put(key, content);
            reason = FAILED;
            backups.save(new Backup(day, key, now.fingerprint(), Instant.now(clock), content.length, now.entries()));
        } catch (RuntimeException e) {
            LOG.warn("Expense backup failed", e);
            failure = new Failure(reason, Instant.now(clock));
            return false;
        }
        failure = null;
        prune();
        return true;
    }

    /** A file that cannot be deleted keeps its row and is tried again after the next backup. */
    private void prune() {
        backups.findAllByOrderByDayDesc().stream().skip(KEEP).forEach(old -> {
            try {
                store.delete(old.getObjectKey());
                backups.delete(old);
            } catch (RuntimeException e) {
                LOG.warn("Could not delete the old backup {}", old.getObjectKey(), e);
            }
        });
    }

    private void requireStore() {
        if (!store.configured()) {
            throw ApiProblem.of(HttpStatus.SERVICE_UNAVAILABLE, NOT_CONFIGURED);
        }
    }

    private static <T> T reach(Supplier<T> call) {
        try {
            return call.get();
        } catch (RuntimeException e) {
            LOG.warn("Backup storage failed", e);
            throw ApiProblem.of(HttpStatus.SERVICE_UNAVAILABLE, UNREACHABLE);
        }
    }
}
