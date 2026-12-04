package com.thanghub.expense;

import com.thanghub.core.category.Category;
import com.thanghub.core.category.CategoryService;
import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Budgets and the alerts derived from them. Everything is computed from the entries when asked,
 * so editing or deleting an entry needs no bookkeeping here.
 */
@Service
class BudgetService {
    static final String TOTAL = "total";
    static final String NEAR = "near";
    static final String OVER = "over";
    static final String UNUSUAL = "unusual";
    static final int UNUSUAL_MONTHS = 3;
    /** Warnings of the savings plan: today over the daily cap, over the usual daily spending, the period's pace. */
    static final String DAY_MAX = "daymax";
    static final String DAY_USUAL = "dayusual";
    static final String PACE = "pace";
    private static final String PLAN_SCOPE = "plan:";
    private static final java.util.regex.Pattern PLAN_DAY = java.util.regex.Pattern.compile("plan:\\d{4}-\\d{2}-\\d{2}");

    /** What a budget has used so far. {@code categoryId} is null for the whole month. */
    record Usage(UUID categoryId, String name, boolean archived, BigDecimal amount, BigDecimal spent,
            BigDecimal remaining, int percent) {}

    record Alert(String scope, String level, UUID categoryId, String name, BigDecimal amount, BigDecimal spent,
            int percent) {}

    /** Month-end spending at the pace so far; {@code overBudget} is how far past the month budget, or null. */
    record Forecast(BigDecimal amount, BigDecimal overBudget) {}

    /** No entry recorded for {@code days} days (Vietnam time). */
    record Reminder(int days) {}

    static final int FORECAST_FROM_DAY = 5;
    static final int REMIND_AFTER_DAYS = 2;

    /** Wanted income for the month and how much has come in; {@code percent} is the real figure. */
    record IncomeGoal(BigDecimal amount, BigDecimal earned, BigDecimal remaining, int percent) {}

    record View(YearMonth month, Usage total, List<Usage> categories, List<Alert> alerts, Forecast forecast,
            Reminder reminder, IncomeGoal income) {}

    private final BudgetRepository budgets;
    private final AlertDismissalRepository dismissals;
    private final IncomeTargetRepository incomeTargets;
    private final ExpenseService expenses;
    private final CategoryService categories;
    private final PlanService plan;
    private final Clock clock;

    BudgetService(BudgetRepository budgets, AlertDismissalRepository dismissals, IncomeTargetRepository incomeTargets,
            ExpenseService expenses,
            CategoryService categories, PlanService plan, Clock clock) {
        this.plan = plan;
        this.budgets = budgets;
        this.dismissals = dismissals;
        this.incomeTargets = incomeTargets;
        this.expenses = expenses;
        this.categories = categories;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    View view(String month) {
        YearMonth ym = expenses.parseMonth(month);
        Map<UUID, BigDecimal> amounts = effectiveAmounts(ym);
        ExpenseService.Summary summary = expenses.summarize(ym.toString());
        Map<UUID, BigDecimal> spentBy = new HashMap<>();
        summary.expenseByCategory().forEach(t -> spentBy.put(t.categoryId(), t.total()));
        Map<UUID, Category> byId = new HashMap<>();
        categories.list().forEach(c -> byId.put(c.getId(), c));

        Usage total = null;
        if (amounts.containsKey(null)) {
            total = usage(null, "Cả tháng", false, amounts.get(null), summary.totalExpense());
        }
        List<Usage> perCategory = new ArrayList<>();
        amounts.forEach((id, amount) -> {
            if (id == null) {
                return;
            }
            Category c = byId.get(id);
            perCategory.add(usage(id, c == null ? "" : c.getName(), c != null && c.isArchived(), amount,
                    spentBy.getOrDefault(id, BigDecimal.ZERO.setScale(2))));
        });
        perCategory.sort(Comparator.comparing(Usage::archived).thenComparing(Usage::percent, Comparator.reverseOrder())
                .thenComparing(Usage::name));

        List<Alert> alerts = new ArrayList<>();
        if (ym.equals(YearMonth.from(expenses.today()))) {
            addAlert(alerts, ym, TOTAL, total);
            perCategory.forEach(u -> addAlert(alerts, ym, u.categoryId().toString(), u));
            addUnusual(alerts, ym, spentBy, byId);
            addPlan(alerts, ym);
        }
        boolean current = ym.equals(YearMonth.from(expenses.today()));
        return new View(ym, total, perCategory, alerts,
                current ? forecast(ym, summary.totalExpense(), total) : null, current ? reminder() : null,
                income(ym, summary.totalIncome()));
    }

    /** spent / day * days in month, multiplied first so nothing is lost before the single rounding to a dong. */
    private Forecast forecast(YearMonth ym, BigDecimal spent, Usage total) {
        int day = expenses.today().getDayOfMonth();
        if (day < FORECAST_FROM_DAY) {
            return null;
        }
        BigDecimal amount = spent.multiply(BigDecimal.valueOf(ym.lengthOfMonth()))
                .divide(BigDecimal.valueOf(day), 0, RoundingMode.HALF_UP);
        BigDecimal over = total != null && amount.compareTo(total.amount()) > 0 ? amount.subtract(total.amount()) : null;
        return new Forecast(amount, over);
    }

    private IncomeGoal income(YearMonth ym, BigDecimal earned) {
        LocalDate first = ym.atDay(1);
        BigDecimal amount = incomeTargets.findAll().stream()
                .filter(t -> !t.getEffectiveFrom().isAfter(first))
                .max(Comparator.comparing(IncomeTarget::getEffectiveFrom))
                .map(IncomeTarget::getAmount).orElse(null);
        if (amount == null) {
            return null;
        }
        int percent = earned.multiply(BigDecimal.valueOf(100)).divide(amount, 0, RoundingMode.DOWN).intValue();
        return new IncomeGoal(amount, earned, amount.subtract(earned).max(BigDecimal.ZERO.setScale(2)), percent);
    }

    @Transactional
    void setIncome(String month, String amount) {
        writeIncome(month, ExpenseService.parseAmount(amount));
    }

    @Transactional
    void clearIncome(String month) {
        writeIncome(month, null);
    }

    private void writeIncome(String month, BigDecimal amount) {
        LocalDate first = expenses.parseMonth(month).atDay(1);
        Optional<IncomeTarget> existing = incomeTargets.findByEffectiveFrom(first);
        if (existing.isPresent()) {
            existing.get().setAmount(amount);
        } else {
            incomeTargets.save(new IncomeTarget(UuidV7.next(), first, amount, Instant.now(clock)));
        }
    }

    private Reminder reminder() {
        Instant last = expenses.lastRecordedAt();
        if (last == null) {
            return null;
        }
        long days = java.time.temporal.ChronoUnit.DAYS.between(
                last.atZone(ExpenseService.LOCAL_ZONE).toLocalDate(), expenses.today());
        return days >= REMIND_AFTER_DAYS ? new Reminder((int) days) : null;
    }

    /**
     * A category whose spending this month is over 1.5 times its monthly average of the 3 months before, when all
     * 3 had spending. 1.5 x (sum / 3) is sum / 2, so the test is 2 x spent > sum, exact with no rounding.
     */
    private void addUnusual(List<Alert> alerts, YearMonth ym, Map<UUID, BigDecimal> spentBy, Map<UUID, Category> byId) {
        for (ExpenseEntryRepository.History h : expenses.history(ym, UNUSUAL_MONTHS)) {
            BigDecimal spent = spentBy.get(h.getCategoryId());
            if (spent == null || spent.multiply(BigDecimal.valueOf(2)).compareTo(h.getTotal()) <= 0) {
                continue;
            }
            String scope = h.getCategoryId().toString();
            if (dismissals.existsByMonthAndScopeAndLevel(ym.toString(), scope, UNUSUAL)) {
                continue;
            }
            Category c = byId.get(h.getCategoryId());
            int percent = spent.multiply(BigDecimal.valueOf(100)).divide(h.getAverage(), 0, RoundingMode.DOWN).intValue();
            alerts.add(new Alert(scope, UNUSUAL, h.getCategoryId(), c == null ? "" : c.getName(), h.getAverage(),
                    spent, percent));
        }
    }

    /** A day's warning is hidden for that day, the pace warning for its pay period. */
    private void addPlan(List<Alert> alerts, YearMonth ym) {
        plan.today().ifPresent(t -> {
            if (t.spentToday().signum() > 0 && t.status() != PlanMath.DayStatus.OK) {
                boolean max = t.status() == PlanMath.DayStatus.OVER_CAP;
                addPlanAlert(alerts, expenses.today(), max ? DAY_MAX : DAY_USUAL, max ? t.cap() : t.usual(),
                        t.spentToday());
            }
            if (t.overPace() && t.spent().signum() > 0) {
                addPlanAlert(alerts, t.from(), PACE, t.max(), t.projected());
            }
        });
    }

    private void addPlanAlert(List<Alert> alerts, LocalDate day, String level, BigDecimal amount,
            BigDecimal spent) {
        String scope = PLAN_SCOPE + day;
        // The scope carries the day, so a pay period that crosses a month stays hidden in both.
        if (dismissals.existsByScopeAndLevel(scope, level)) {
            return;
        }
        int percent = amount.signum() > 0
                ? spent.multiply(BigDecimal.valueOf(100)).divide(amount, 0, RoundingMode.DOWN).intValue() : 0;
        alerts.add(new Alert(scope, level, null, "", amount, spent, percent));
    }

    private void addAlert(List<Alert> alerts, YearMonth ym, String scope, Usage u) {
        if (u == null) {
            return;
        }
        // 100% and over replaces "near"; both thresholds count when exactly reached.
        String level = u.spent().compareTo(u.amount()) >= 0 ? OVER
                : u.spent().multiply(BigDecimal.valueOf(5)).compareTo(u.amount().multiply(BigDecimal.valueOf(4))) >= 0
                        ? NEAR : null;
        if (level == null || dismissals.existsByMonthAndScopeAndLevel(ym.toString(), scope, level)) {
            return;
        }
        alerts.add(new Alert(scope, level, u.categoryId(), u.name(), u.amount(), u.spent(), u.percent()));
    }

    private static Usage usage(UUID categoryId, String name, boolean archived, BigDecimal amount, BigDecimal spent) {
        int percent = spent.multiply(BigDecimal.valueOf(100)).divide(amount, 0, RoundingMode.DOWN).intValue();
        return new Usage(categoryId, name, archived, amount, spent, amount.subtract(spent), percent);
    }

    /** Latest row at or before the month, per scope; a cancelled scope has no entry. Null key is the whole month. */
    private Map<UUID, BigDecimal> effectiveAmounts(YearMonth ym) {
        LocalDate first = ym.atDay(1);
        Map<UUID, Budget> latest = new HashMap<>();
        for (Budget b : budgets.findAll()) {
            if (b.getEffectiveFrom().isAfter(first)) {
                continue;
            }
            Budget current = latest.get(b.getCategoryId());
            if (current == null || current.getEffectiveFrom().isBefore(b.getEffectiveFrom())) {
                latest.put(b.getCategoryId(), b);
            }
        }
        Map<UUID, BigDecimal> result = new HashMap<>();
        latest.forEach((id, b) -> {
            if (b.getAmount() != null) {
                result.put(id, b.getAmount());
            }
        });
        return result;
    }

    @Transactional
    void set(String month, UUID categoryId, String amount) {
        write(month, categoryId, ExpenseService.parseAmount(amount));
    }

    @Transactional
    void clear(String month, UUID categoryId) {
        write(month, categoryId, null);
    }

    private void write(String month, UUID categoryId, BigDecimal amount) {
        YearMonth ym = expenses.parseMonth(month);
        if (categoryId != null && categories.find(categoryId).isEmpty()) {
            throw ApiProblem.badRequest("categoryId", "Danh mục không tồn tại");
        }
        LocalDate first = ym.atDay(1);
        Optional<Budget> existing = categoryId == null
                ? budgets.findByCategoryIdIsNullAndEffectiveFrom(first)
                : budgets.findByCategoryIdAndEffectiveFrom(categoryId, first);
        if (existing.isPresent()) {
            existing.get().setAmount(amount);
        } else {
            budgets.save(new Budget(UuidV7.next(), categoryId, first, amount, Instant.now(clock)));
        }
    }

    @Transactional
    void dismiss(String month, String scope, String level) {
        YearMonth ym = expenses.parseMonth(month);
        boolean ofPlan = DAY_MAX.equals(level) || DAY_USUAL.equals(level) || PACE.equals(level);
        if (!ofPlan && !NEAR.equals(level) && !OVER.equals(level) && !UNUSUAL.equals(level)) {
            throw ApiProblem.badRequest("level", "Mức cảnh báo không hợp lệ");
        }
        if (scope == null || !(ofPlan ? PLAN_DAY.matcher(scope).matches() : TOTAL.equals(scope) || isUuid(scope))) {
            throw ApiProblem.badRequest("scope", "Phạm vi phải là \"total\" hoặc mã danh mục");
        }
        if (!dismissals.existsByMonthAndScopeAndLevel(ym.toString(), scope, level)) {
            dismissals.save(new AlertDismissal(UuidV7.next(), ym.toString(), scope, level, Instant.now(clock)));
        }
    }

    private static boolean isUuid(String s) {
        try {
            UUID.fromString(s);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
