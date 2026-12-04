package com.thanghub.expense;

import com.thanghub.core.category.Category;
import com.thanghub.core.category.CategoryService;
import com.thanghub.core.common.UuidV7;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Brings the rows of a workbook in as entries. A row already recorded (same day, kind, category, amount and note) is
 * left out, counting repeats, so the same file can be imported again after more rows were added to it.
 */
@Service
class ImportService {
    /** Totals of every readable row of a month, imported or not, to compare with the workbook's own sums. */
    record Month(YearMonth month, int rows, int added, BigDecimal income, BigDecimal expense, BigDecimal saved,
            BigDecimal withdrawn) {}

    record Outcome(int added, int duplicates, List<String> newCategories, List<WorkbookReader.Problem> problems,
            List<Month> months) {}

    private record Key(LocalDate date, String kind, String category, BigDecimal amount, String note) {}

    private record Plan(List<WorkbookReader.Item> fresh, Outcome outcome) {}

    private final ExpenseEntryRepository entries;
    private final CategoryService categories;
    private final Clock clock;

    ImportService(ExpenseEntryRepository entries, CategoryService categories, Clock clock) {
        this.entries = entries;
        this.categories = categories;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    Outcome preview(InputStream file) {
        return plan(WorkbookReader.read(file)).outcome();
    }

    @Transactional
    Outcome run(InputStream file) {
        WorkbookReader.Content content = WorkbookReader.read(file);
        entries.lockImport();
        Plan plan = plan(content);
        Map<String, UUID> ids = new HashMap<>();
        categories.list().forEach(c -> ids.put(WorkbookReader.fold(c.getName()), c.getId()));
        Instant now = Instant.now(clock);
        List<ExpenseEntry> added = new ArrayList<>();
        for (WorkbookReader.Item item : plan.fresh()) {
            UUID category = ids.computeIfAbsent(WorkbookReader.fold(item.category()),
                    name -> categories.create(item.category()).getId());
            // A later row of the sheet counts as recorded later, so the lists keep its order within a day.
            added.add(new ExpenseEntry(UuidV7.next(), item.kind(), item.amount(), item.date(), category, item.note(),
                    now.plus(added.size(), ChronoUnit.MICROS)));
        }
        entries.saveAll(added);
        return plan.outcome();
    }

    private Plan plan(WorkbookReader.Content content) {
        Map<String, Category> existing = new HashMap<>();
        Map<UUID, String> names = new HashMap<>();
        categories.list().forEach(c -> {
            existing.put(WorkbookReader.fold(c.getName()), c);
            names.put(c.getId(), WorkbookReader.fold(c.getName()));
        });

        Map<Key, Integer> recorded = recorded(content.items(), names);
        List<WorkbookReader.Item> fresh = new ArrayList<>();
        Map<String, String> newCategories = new LinkedHashMap<>();
        Map<YearMonth, Month> months = new TreeMap<>();
        for (WorkbookReader.Item item : content.items()) {
            String category = WorkbookReader.fold(item.category());
            Key key = new Key(item.date(), item.kind(), category, item.amount(), item.note());
            boolean known = recorded.getOrDefault(key, 0) > 0;
            if (known) {
                recorded.merge(key, -1, Integer::sum);
            } else {
                fresh.add(item);
                if (!existing.containsKey(category)) {
                    newCategories.putIfAbsent(category, item.category());
                }
            }
            months.merge(YearMonth.from(item.date()), month(item, known ? 0 : 1), ImportService::add);
        }
        return new Plan(fresh, new Outcome(fresh.size(), content.items().size() - fresh.size(),
                List.copyOf(newCategories.values()), content.problems(), List.copyOf(months.values())));
    }

    /** How many times each row is already among the entries of the days the file covers. */
    private Map<Key, Integer> recorded(List<WorkbookReader.Item> items, Map<UUID, String> names) {
        Map<Key, Integer> counts = new HashMap<>();
        if (items.isEmpty()) {
            return counts;
        }
        LocalDate from = items.stream().map(WorkbookReader.Item::date).min(LocalDate::compareTo).orElseThrow();
        LocalDate to = items.stream().map(WorkbookReader.Item::date).max(LocalDate::compareTo).orElseThrow();
        for (ExpenseEntry e : entries.findByOccurredOnBetweenOrderByOccurredOnDescCreatedAtDesc(from, to)) {
            String note = WorkbookReader.clean(Objects.toString(e.getNote(), ""));
            counts.merge(new Key(e.getOccurredOn(), e.getKind(), names.get(e.getCategoryId()),
                    e.getAmount().setScale(2), note.isEmpty() ? null : note), 1, Integer::sum);
        }
        return counts;
    }

    private static Month month(WorkbookReader.Item item, int added) {
        return new Month(YearMonth.from(item.date()), 1, added, of(item, "income"), of(item, "expense"),
                of(item, "saving"), of(item, "withdraw"));
    }

    private static BigDecimal of(WorkbookReader.Item item, String kind) {
        return item.kind().equals(kind) ? item.amount() : BigDecimal.ZERO.setScale(2);
    }

    private static Month add(Month a, Month b) {
        return new Month(a.month(), a.rows() + b.rows(), a.added() + b.added(), a.income().add(b.income()),
                a.expense().add(b.expense()), a.saved().add(b.saved()), a.withdrawn().add(b.withdrawn()));
    }
}
