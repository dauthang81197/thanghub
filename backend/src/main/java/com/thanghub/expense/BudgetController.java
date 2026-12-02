package com.thanghub.expense;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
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
class BudgetController {
    /** Amount stays text so a wrong one is reported by name, like entries. */
    record SetBudget(String amount) {}

    record DismissAlert(String month, String scope, String level) {}

    record UsageView(UUID categoryId, String name, boolean archived, String amount, String spent, String remaining,
            int percent) {}

    record AlertView(String scope, String level, UUID categoryId, String name, String amount, String spent,
            int percent) {}

    record ForecastView(String amount, String overBudget) {}

    record ReminderView(int days) {}

    record IncomeView(String amount, String earned, String remaining, int percent) {}

    record BudgetsView(String month, UsageView total, List<UsageView> categories, List<AlertView> alerts,
            ForecastView forecast, ReminderView reminder, IncomeView income) {}

    private final BudgetService service;

    BudgetController(BudgetService service) {
        this.service = service;
    }

    @GetMapping("/budgets")
    BudgetsView get(@RequestParam(required = false) String month) {
        BudgetService.View v = service.view(month);
        return new BudgetsView(v.month().toString(), v.total() == null ? null : usage(v.total()),
                v.categories().stream().map(BudgetController::usage).toList(),
                v.alerts().stream().map(BudgetController::alert).toList(),
                v.forecast() == null ? null
                        : new ForecastView(money(v.forecast().amount()),
                                v.forecast().overBudget() == null ? null : money(v.forecast().overBudget())),
                v.reminder() == null ? null : new ReminderView(v.reminder().days()),
                v.income() == null ? null
                        : new IncomeView(money(v.income().amount()), money(v.income().earned()),
                                money(v.income().remaining()), v.income().percent()));
    }

    @PutMapping("/budgets/total")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setTotal(@RequestParam(required = false) String month, @RequestBody SetBudget body) {
        service.set(month, null, body.amount());
    }

    @DeleteMapping("/budgets/total")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearTotal(@RequestParam(required = false) String month) {
        service.clear(month, null);
    }

    @PutMapping("/budgets/categories/{categoryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setCategory(@PathVariable UUID categoryId, @RequestParam(required = false) String month,
            @RequestBody SetBudget body) {
        service.set(month, categoryId, body.amount());
    }

    @DeleteMapping("/budgets/categories/{categoryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearCategory(@PathVariable UUID categoryId, @RequestParam(required = false) String month) {
        service.clear(month, categoryId);
    }

    @PutMapping("/budgets/income")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setIncome(@RequestParam(required = false) String month, @RequestBody SetBudget body) {
        service.setIncome(month, body.amount());
    }

    @DeleteMapping("/budgets/income")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearIncome(@RequestParam(required = false) String month) {
        service.clearIncome(month);
    }

    @PostMapping("/alerts/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void dismiss(@RequestBody DismissAlert body) {
        service.dismiss(body.month(), body.scope(), body.level());
    }

    private static String money(BigDecimal v) {
        return v.setScale(2).toPlainString();
    }

    private static UsageView usage(BudgetService.Usage u) {
        return new UsageView(u.categoryId(), u.name(), u.archived(), money(u.amount()), money(u.spent()),
                money(u.remaining()), u.percent());
    }

    private static AlertView alert(BudgetService.Alert a) {
        return new AlertView(a.scope(), a.level(), a.categoryId(), a.name(), money(a.amount()), money(a.spent()),
                a.percent());
    }
}
