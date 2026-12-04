package com.thanghub.expense;

import com.thanghub.core.category.Category;
import com.thanghub.core.category.CategoryService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Gathers what goes into the exported workbook, all as of one moment. */
@Service
class ExportService {
    /**
     * {@code fingerprint} covers what the owner recorded (entries and the plan's assumptions), not the figures worked out
     * from today, so a new day alone does not make the data look changed.
     */
    record Snapshot(ExportWorkbook.Content content, String fingerprint) {
        int entries() {
            return content.entries().size();
        }
    }

    private final ExpenseEntryRepository entries;
    private final CategoryService categories;
    private final ExpenseService expenses;
    private final ReportService reports;
    private final PlanService plans;

    ExportService(ExpenseEntryRepository entries, CategoryService categories, ExpenseService expenses,
            ReportService reports, PlanService plans) {
        this.entries = entries;
        this.categories = categories;
        this.expenses = expenses;
        this.reports = reports;
        this.plans = plans;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    Snapshot snapshot() {
        Map<UUID, String> names = new HashMap<>();
        for (Category c : categories.list()) {
            names.put(c.getId(), c.getName());
        }
        List<ExportWorkbook.Entry> rows = entries.findAll(Sort.by("occurredOn", "createdAt", "id")).stream()
                .map(e -> new ExportWorkbook.Entry(e.getOccurredOn(), e.getKind(),
                        names.getOrDefault(e.getCategoryId(), ""), e.getAmount(), e.getNote()))
                .toList();
        LocalDate today = expenses.today();
        PlanService.View plan = plans.view().orElse(null);
        ExportWorkbook.Content content = new ExportWorkbook.Content(today, rows, reports.report(null, null), names,
                plan);
        return new Snapshot(content, fingerprint(rows, plan, names));
    }

    private static String fingerprint(List<ExportWorkbook.Entry> rows, PlanService.View plan, Map<UUID, String> names) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        rows.forEach(r -> add(digest, r.date(), r.kind(), r.category(), r.amount(), r.note()));
        if (plan != null) {
            add(digest, plan.assumptions(), plan.dues(), plan.excluded().stream().map(names::get).toList());
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    /** Each value is preceded by its length, so values cannot run into each other. */
    private static void add(MessageDigest digest, Object... values) {
        for (Object value : values) {
            byte[] bytes = Objects.toString(value, "").getBytes(StandardCharsets.UTF_8);
            digest.update((bytes.length + ":").getBytes(StandardCharsets.UTF_8));
            digest.update(bytes);
        }
    }
}
