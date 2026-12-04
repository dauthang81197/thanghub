package com.thanghub.expense;

import com.thanghub.core.category.Category;
import com.thanghub.core.category.CategoryService;
import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class ExpenseService {
    static final ZoneId LOCAL_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Set<String> KINDS = Set.of("expense", "income", "saving", "withdraw");
    private static final int MAX_INTEGER_DIGITS = 12; // numeric(14,2)
    static final int MAX_NOTE = 500;

    record Draft(String kind, String amount, String date, String categoryId, String note) {}

    private final ExpenseEntryRepository entries;
    private final CategoryService categories;
    private final Clock clock;

    ExpenseService(ExpenseEntryRepository entries, CategoryService categories, Clock clock) {
        this.entries = entries;
        this.categories = categories;
        this.clock = clock;
    }

    /** Categories that spent in each of the {@code months} months before {@code ym}. */
    List<ExpenseEntryRepository.History> history(YearMonth ym, int months) {
        return entries.history(ym.minusMonths(months).atDay(1), ym.atDay(1), months);
    }

    java.time.Instant lastRecordedAt() {
        return entries.lastCreatedAt();
    }

    LocalDate today() {
        return LocalDate.now(clock.withZone(LOCAL_ZONE));
    }

    private record Parsed(String kind, BigDecimal amount, LocalDate date, UUID categoryId, String note) {}

    ExpenseEntry create(Draft draft) {
        Parsed p = parse(draft, null);
        return entries.save(new ExpenseEntry(
                UuidV7.next(), p.kind(), p.amount(), p.date(), p.categoryId(), p.note(), Instant.now(clock)));
    }

    @Transactional
    ExpenseEntry update(UUID id, Draft draft) {
        ExpenseEntry entry = require(id);
        Parsed p = parse(draft, entry.getCategoryId());
        entry.update(p.kind(), p.amount(), p.date(), p.categoryId(), p.note());
        return entries.save(entry);
    }

    @Transactional
    void delete(UUID id) {
        entries.delete(require(id));
    }

    ExpenseEntry get(UUID id) {
        return require(id);
    }

    /** Newest first. */
    List<ExpenseEntry> between(LocalDate from, LocalDate to) {
        return entries.findByOccurredOnBetweenOrderByOccurredOnDescCreatedAtDesc(from, to);
    }

    private ExpenseEntry require(UUID id) {
        return entries.findById(id).orElseThrow(() -> ApiProblem.notFound("Khoản không còn tồn tại"));
    }

    /** Checks every field; {@code currentCategoryId} is the entry's own category when editing, which may stay. */
    private Parsed parse(Draft draft, UUID currentCategoryId) {
        String kind = draft.kind() == null ? "" : draft.kind().trim();
        if (!KINDS.contains(kind)) {
            throw ApiProblem.badRequest("kind",
                    "Loại phải là \"expense\" (chi), \"income\" (thu), \"saving\" (gửi) hoặc \"withdraw\" (rút)");
        }
        BigDecimal amount = parseAmount(draft.amount());
        LocalDate date = parseDate(draft.date());
        Category category = parseCategory(draft.categoryId());
        if (category.isArchived() && !category.getId().equals(currentCategoryId)) {
            throw ApiProblem.badRequest("categoryId", "Danh mục đã lưu trữ, hãy chọn danh mục khác");
        }
        String note = draft.note() == null || draft.note().isBlank() ? null : draft.note().trim();
        if (note != null && note.length() > MAX_NOTE) {
            throw ApiProblem.badRequest("note", "Ghi chú tối đa " + MAX_NOTE + " ký tự");
        }
        return new Parsed(kind, amount, date, category.getId(), note);
    }

    List<ExpenseEntry> listMonth(String month) {
        YearMonth ym = parseMonth(month);
        return entries.findByOccurredOnBetweenOrderByOccurredOnDescCreatedAtDesc(ym.atDay(1), ym.atEndOfMonth());
    }

    record CategoryTotal(UUID categoryId, BigDecimal total) {}

    /** Money moved to and from savings is in neither total: {@code balance} is income less spending only. */
    record Summary(YearMonth month, BigDecimal totalIncome, BigDecimal totalExpense, BigDecimal totalSaved,
            BigDecimal totalWithdrawn, List<CategoryTotal> expenseByCategory, List<CategoryTotal> incomeByCategory) {
        BigDecimal balance() {
            return totalIncome.subtract(totalExpense);
        }

        BigDecimal netSaving() {
            return totalSaved.subtract(totalWithdrawn);
        }

        /** Net saving as a percent of income to one decimal, or null when nothing came in. */
        BigDecimal savingRate() {
            return rate(netSaving(), totalIncome);
        }
    }

    static BigDecimal rate(BigDecimal part, BigDecimal whole) {
        return whole.signum() == 0 ? null
                : part.multiply(BigDecimal.valueOf(100)).divide(whole, 1, java.math.RoundingMode.HALF_UP);
    }

    Summary summarize(String month) {
        YearMonth ym = parseMonth(month);
        List<ExpenseEntryRepository.Total> rows = entries.totals(ym.atDay(1), ym.atEndOfMonth());
        List<CategoryTotal> expense = byKind(rows, "expense");
        List<CategoryTotal> income = byKind(rows, "income");
        return new Summary(ym, sum(income), sum(expense), sum(byKind(rows, "saving")), sum(byKind(rows, "withdraw")),
                expense, income);
    }

    private static List<CategoryTotal> byKind(List<ExpenseEntryRepository.Total> rows, String kind) {
        return rows.stream()
                .filter(r -> r.getKind().equals(kind))
                .map(r -> new CategoryTotal(r.getCategoryId(), r.getTotal()))
                .sorted(Comparator.comparing(CategoryTotal::total).reversed())
                .toList();
    }

    private static BigDecimal sum(List<CategoryTotal> totals) {
        return totals.stream().map(CategoryTotal::total).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    YearMonth parseMonth(String month) {
        try {
            return month == null || month.isBlank() ? YearMonth.from(today()) : YearMonth.parse(month.trim());
        } catch (DateTimeParseException e) {
            throw ApiProblem.badRequest("month", "Tháng phải có dạng YYYY-MM");
        }
    }

    static BigDecimal parseAmount(String raw) {
        return parseAmount(raw, "amount");
    }

    static BigDecimal parseAmount(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            throw ApiProblem.badRequest(field, "Cần nhập số tiền");
        }
        BigDecimal amount;
        try {
            amount = new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            throw ApiProblem.badRequest(field, "Số tiền không phải là số");
        }
        if (amount.signum() <= 0) {
            throw ApiProblem.badRequest(field, "Số tiền phải lớn hơn 0");
        }
        BigDecimal stripped = amount.stripTrailingZeros();
        if (stripped.scale() > 2) {
            throw ApiProblem.badRequest(field, "Số tiền tối đa 2 chữ số thập phân");
        }
        if (stripped.precision() - stripped.scale() > MAX_INTEGER_DIGITS) {
            throw ApiProblem.badRequest(field, "Số tiền quá lớn");
        }
        return amount.setScale(2);
    }

    private LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return today();
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw ApiProblem.badRequest("date", "Ngày phải có dạng YYYY-MM-DD");
        }
    }

    private Category parseCategory(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiProblem.badRequest("categoryId", "Cần chọn danh mục");
        }
        UUID id;
        try {
            id = UUID.fromString(raw.trim());
        } catch (IllegalArgumentException e) {
            throw ApiProblem.badRequest("categoryId", "Danh mục không hợp lệ");
        }
        return categories.find(id)
                .orElseThrow(() -> ApiProblem.badRequest("categoryId", "Danh mục không tồn tại"));
    }
}
