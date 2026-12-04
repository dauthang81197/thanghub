package com.thanghub.expense;

import com.thanghub.core.category.Category;
import com.thanghub.core.category.CategoryService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/expense")
class ExpenseController {
    /** Every field is text so a wrong one is reported by name instead of as a generic parse error. */
    record CreateEntry(String kind, String amount, String date, String categoryId, String note) {}

    /** Amount stays text ("0.10") so JavaScript never rounds it. */
    record EntryView(UUID id, String kind, String amount, String currency, LocalDate date, UUID categoryId,
            String categoryName, String note, Instant createdAt) {}

    record CategoryTotalView(UUID categoryId, String name, String total) {}

    /** {@code savingRate} is a percent of income, null when nothing came in. */
    record SummaryView(String month, String totalIncome, String totalExpense, String balance, String totalSaved,
            String totalWithdrawn, String netSaving, String savingRate,
            List<CategoryTotalView> expenseByCategory, List<CategoryTotalView> incomeByCategory) {}

    private final ExpenseService service;
    private final CategoryService categories;

    ExpenseController(ExpenseService service, CategoryService categories) {
        this.service = service;
        this.categories = categories;
    }

    @PostMapping("/entries")
    @ResponseStatus(HttpStatus.CREATED)
    EntryView create(@RequestBody CreateEntry body) {
        ExpenseEntry entry = service.create(
                new ExpenseService.Draft(body.kind(), body.amount(), body.date(), body.categoryId(), body.note()));
        return view(entry, categories.find(entry.getCategoryId()).map(Category::getName).orElse(""));
    }

    @PutMapping("/entries/{id}")
    EntryView update(@PathVariable UUID id, @RequestBody CreateEntry body) {
        ExpenseEntry entry = service.update(
                id, new ExpenseService.Draft(body.kind(), body.amount(), body.date(), body.categoryId(), body.note()));
        return view(entry, categories.find(entry.getCategoryId()).map(Category::getName).orElse(""));
    }

    @DeleteMapping("/entries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        service.delete(id);
    }

    @GetMapping("/entries")
    List<EntryView> list(@RequestParam(required = false) String month) {
        Map<UUID, String> names = categoryNames();
        return service.listMonth(month).stream()
                .map(e -> view(e, names.getOrDefault(e.getCategoryId(), "")))
                .toList();
    }

    @GetMapping("/summary")
    SummaryView summary(@RequestParam(required = false) String month) {
        Map<UUID, String> names = categoryNames();
        ExpenseService.Summary s = service.summarize(month);
        return new SummaryView(s.month().toString(), money(s.totalIncome()), money(s.totalExpense()),
                money(s.balance()), money(s.totalSaved()), money(s.totalWithdrawn()), money(s.netSaving()),
                s.savingRate() == null ? null : s.savingRate().toPlainString(),
                totals(s.expenseByCategory(), names), totals(s.incomeByCategory(), names));
    }

    private Map<UUID, String> categoryNames() {
        return categories.list().stream()
                .collect(Collectors.toMap(Category::getId, Category::getName, (a, b) -> a));
    }

    private static List<CategoryTotalView> totals(List<ExpenseService.CategoryTotal> totals, Map<UUID, String> names) {
        return totals.stream()
                .map(t -> new CategoryTotalView(t.categoryId(), names.getOrDefault(t.categoryId(), ""), money(t.total())))
                .toList();
    }

    static String money(java.math.BigDecimal value) {
        return value.setScale(2).toPlainString();
    }

    private static EntryView view(ExpenseEntry e, String categoryName) {
        return new EntryView(e.getId(), e.getKind(), e.getAmount().toPlainString(), e.getCurrency(),
                e.getOccurredOn(), e.getCategoryId(), categoryName, e.getNote(), e.getCreatedAt());
    }
}
