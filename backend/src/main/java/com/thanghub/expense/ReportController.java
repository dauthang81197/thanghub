package com.thanghub.expense;

import static com.thanghub.expense.ExpenseController.money;

import com.thanghub.core.category.Category;
import com.thanghub.core.category.CategoryService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/expense/report")
class ReportController {
    /** {@code month} is null on the total row; {@code savingRate} is null when nothing came in. */
    record RowView(String month, String income, String expense, String saved, String withdrawn, String netSaving,
            String savingRate, int days, String dailyExpense) {}

    record CategoryView(UUID categoryId, String name, List<String> byMonth, String total, String share,
            String monthlyAverage) {}

    record DayView(LocalDate date, String expense) {}

    record ReportView(String from, String to, List<RowView> months, RowView total, List<CategoryView> categories,
            List<DayView> days) {}

    private final ReportService service;
    private final CategoryService categories;

    ReportController(ReportService service, CategoryService categories) {
        this.service = service;
        this.categories = categories;
    }

    @GetMapping
    ReportView report(@RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        ReportService.Report r = service.report(from, to);
        Map<UUID, String> names = categories.list().stream()
                .collect(Collectors.toMap(Category::getId, Category::getName));
        return new ReportView(r.from().toString(), r.to().toString(), r.months().stream().map(ReportController::row).toList(),
                row(r.total()), r.categories().stream()
                        .map(c -> new CategoryView(c.categoryId(), names.getOrDefault(c.categoryId(), ""),
                                c.byMonth().stream().map(ExpenseController::money).toList(), money(c.total()),
                                text(c.share()), money(c.monthlyAverage())))
                        .toList(),
                r.days().stream().map(d -> new DayView(d.date(), money(d.expense()))).toList());
    }

    private static RowView row(ReportService.Row r) {
        return new RowView(r.month() == null ? null : r.month().toString(), money(r.income()), money(r.expense()),
                money(r.saved()), money(r.withdrawn()), money(r.netSaving()), text(r.savingRate()), r.days(),
                money(r.dailyExpense()));
    }

    private static String text(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}
