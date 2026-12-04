package com.thanghub.expense;

import com.thanghub.core.web.ApiProblem;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Several months side by side. Everything is summed from the entries when asked. */
@Service
class ReportService {
    static final int MAX_MONTHS = 24;
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    /**
     * One month, or the whole range when {@code month} is null. {@code days} is what the daily average divides by:
     * the length of the month, except in the month of the newest entry not after today, which counts only up to it.
     */
    record Row(YearMonth month, BigDecimal income, BigDecimal expense, BigDecimal saved, BigDecimal withdrawn, int days) {
        BigDecimal netSaving() {
            return saved.subtract(withdrawn);
        }

        BigDecimal savingRate() {
            return ExpenseService.rate(netSaving(), income);
        }

        BigDecimal dailyExpense() {
            return days == 0 ? ZERO : expense.divide(BigDecimal.valueOf(days), 0, RoundingMode.HALF_UP).setScale(2);
        }
    }

    /** Spending of a category; {@code byMonth} follows the report's months. */
    record CategoryRow(UUID categoryId, List<BigDecimal> byMonth, BigDecimal total, BigDecimal share,
            BigDecimal monthlyAverage) {}

    record Day(LocalDate date, BigDecimal expense) {}

    record Report(YearMonth from, YearMonth to, List<Row> months, Row total, List<CategoryRow> categories,
            List<Day> days) {}

    private final ExpenseEntryRepository entries;
    private final ExpenseService expenses;

    ReportService(ExpenseEntryRepository entries, ExpenseService expenses) {
        this.entries = entries;
        this.expenses = expenses;
    }

    /**
     * Without bounds: from the first month with an entry to the last, keeping the newest {@value #MAX_MONTHS}. Entries
     * dated after today do not move the end, so one mistyped year cannot push every real month out of sight.
     */
    @Transactional(readOnly = true)
    Report report(String rawFrom, String rawTo) {
        LocalDate first = entries.firstDay();
        LocalDate last = entries.lastDayUpTo(expenses.today());
        YearMonth to = blank(rawTo) ? YearMonth.from(last == null ? expenses.today() : last) : month(rawTo, "to");
        YearMonth from;
        if (blank(rawFrom)) {
            YearMonth earliest = first == null ? to : YearMonth.from(first);
            YearMonth limit = to.minusMonths(MAX_MONTHS - 1);
            from = earliest.isBefore(limit) ? limit : earliest.isAfter(to) ? to : earliest;
        } else {
            from = month(rawFrom, "from");
        }
        if (from.isAfter(to)) {
            throw ApiProblem.badRequest("from", "Tháng bắt đầu phải trước tháng kết thúc");
        }
        long length = ChronoUnit.MONTHS.between(from, to) + 1;
        if (length > MAX_MONTHS) {
            throw ApiProblem.badRequest("from", "Xem tối đa " + MAX_MONTHS + " tháng một lần");
        }

        List<ExpenseEntryRepository.DayTotal> totals = entries.dayTotals(from.atDay(1), to.atEndOfMonth());
        Map<YearMonth, Map<String, BigDecimal>> byKind = new HashMap<>();
        Map<UUID, Map<YearMonth, BigDecimal>> byCategory = new HashMap<>();
        Map<LocalDate, BigDecimal> byDay = new TreeMap<>();
        for (ExpenseEntryRepository.DayTotal t : totals) {
            YearMonth ym = YearMonth.from(t.getDay());
            byKind.computeIfAbsent(ym, k -> new HashMap<>()).merge(t.getKind(), t.getTotal(), BigDecimal::add);
            if (t.getKind().equals("expense")) {
                byCategory.computeIfAbsent(t.getCategoryId(), k -> new HashMap<>())
                        .merge(ym, t.getTotal(), BigDecimal::add);
                byDay.merge(t.getDay(), t.getTotal(), BigDecimal::add);
            }
        }

        List<Row> months = new ArrayList<>();
        for (YearMonth ym = from; !ym.isAfter(to); ym = ym.plusMonths(1)) {
            Map<String, BigDecimal> sums = byKind.getOrDefault(ym, Map.of());
            months.add(new Row(ym, sums.getOrDefault("income", ZERO), sums.getOrDefault("expense", ZERO),
                    sums.getOrDefault("saving", ZERO), sums.getOrDefault("withdraw", ZERO), days(ym, last)));
        }
        Row total = months.stream().reduce(new Row(null, ZERO, ZERO, ZERO, ZERO, 0),
                (a, b) -> new Row(null, a.income().add(b.income()), a.expense().add(b.expense()),
                        a.saved().add(b.saved()), a.withdrawn().add(b.withdrawn()), a.days() + b.days()));

        List<CategoryRow> categories = byCategory.entrySet().stream().map(entry -> {
            List<BigDecimal> perMonth = months.stream()
                    .map(m -> entry.getValue().getOrDefault(m.month(), ZERO)).toList();
            BigDecimal sum = perMonth.stream().reduce(ZERO, BigDecimal::add);
            return new CategoryRow(entry.getKey(), perMonth, sum, ExpenseService.rate(sum, total.expense()),
                    sum.divide(BigDecimal.valueOf(months.size()), 0, RoundingMode.HALF_UP).setScale(2));
        }).sorted(Comparator.comparing(CategoryRow::total).reversed().thenComparing(CategoryRow::categoryId)).toList();

        List<Day> days = byDay.entrySet().stream().map(e -> new Day(e.getKey(), e.getValue())).toList();
        return new Report(from, to, months, total, categories, days);
    }

    private static int days(YearMonth ym, LocalDate newest) {
        if (newest == null || ym.isAfter(YearMonth.from(newest))) {
            return 0;
        }
        return ym.equals(YearMonth.from(newest)) ? newest.getDayOfMonth() : ym.lengthOfMonth();
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static YearMonth month(String raw, String field) {
        try {
            return YearMonth.parse(raw.trim());
        } catch (java.time.format.DateTimeParseException e) {
            throw ApiProblem.badRequest(field, "Tháng phải có dạng YYYY-MM");
        }
    }
}
