package com.thanghub.expense;

import com.thanghub.core.category.Category;
import com.thanghub.core.category.CategoryService;
import com.thanghub.core.web.ApiProblem;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.BiFunction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class PlanService {
    static final int MAX_NOTES = 2000;
    static final int MAX_DUES = 50;
    static final int MAX_PERIODS = 36;

    record DueDraft(String name, String amount, String dueOn, boolean paid) {}

    /** Every figure is text so a wrong one is reported by name. */
    record Draft(String salary, String rent, String savingPercent, String dailySpend, String payday, String balanceDate,
            String totalMoney, String savingsBalance, String emergencyRent, String emergencyLiving,
            String emergencyMonths, String emergencyTight, String emergencyBonus, String emergencyTetSpend,
            String forecastFrom, String tetDate, String tetBonus, String tetBudget, String notes,
            List<String> excludedCategoryIds, List<DueDraft> dues) {}

    record Overview(PlanMath.Today today, PlanMath.Spendable spendable, PlanMath.Forecast forecast,
            PlanMath.Emergency emergency) {}

    /**
     * The money there is today: the recorded balance moved on by everything recorded after its day. {@code total} is
     * the whole account, savings included.
     */
    record Balance(LocalDate asOf, LocalDate since, BigDecimal recorded, BigDecimal income, BigDecimal expense,
            BigDecimal total, BigDecimal savings, BigDecimal free) {}

    record View(Plan.Assumptions assumptions, List<Plan.Due> dues, List<UUID> excluded, Overview overview) {}

    private final PlanRepository plans;
    private final ExpenseEntryRepository entries;
    private final ExpenseService expenses;
    private final CategoryService categories;

    PlanService(PlanRepository plans, ExpenseEntryRepository entries, ExpenseService expenses,
            CategoryService categories) {
        this.plans = plans;
        this.entries = entries;
        this.expenses = expenses;
        this.categories = categories;
    }

    @Transactional(readOnly = true)
    Optional<View> view() {
        return plans.findById(Plan.ID).map(this::viewOf);
    }

    /** Nothing when there is no plan, so no recorded balance to start from. */
    @Transactional(readOnly = true)
    Optional<Balance> balance() {
        return plans.findById(Plan.ID).map(plan -> {
            Plan.Assumptions a = plan.getAssumptions();
            LocalDate today = expenses.today();
            Moved moved = movedSince(a.balanceDate(), today);
            BigDecimal total = a.totalMoney().add(moved.income()).subtract(moved.expense());
            BigDecimal savings = a.savingsBalance().add(moved.savings());
            return new Balance(today, a.balanceDate(), a.totalMoney(), moved.income(), moved.expense(), total, savings,
                    total.subtract(savings));
        });
    }

    /** The pay period holding today, or nothing when there is no plan yet. */
    @Transactional(readOnly = true)
    Optional<PlanMath.Today> today() {
        return plans.findById(Plan.ID).map(plan -> {
            LocalDate today = expenses.today();
            LocalDate from = PlanMath.paydayOnOrBefore(today, plan.getAssumptions().payday());
            return PlanMath.today(plan.getAssumptions(), today, spending(plan, from, today));
        });
    }

    @Transactional
    View save(Draft draft) {
        Plan.Assumptions a = parse(draft);
        List<Plan.Due> dues = parseDues(draft.dues());
        Set<UUID> excluded = parseExcluded(draft.excludedCategoryIds());
        Plan plan = plans.findById(Plan.ID).orElseGet(() -> new Plan(a));
        plan.change(a, dues, excluded);
        return viewOf(plans.save(plan));
    }

    private View viewOf(Plan plan) {
        Plan.Assumptions a = plan.getAssumptions();
        LocalDate today = expenses.today();
        LocalDate forecastStart = PlanMath.paydayOnOrBefore(a.forecastFrom(), a.payday());
        LocalDate periodStart = PlanMath.paydayOnOrBefore(today, a.payday());
        LocalDate tetPayday = PlanMath.paydayOnOrBefore(a.tetDate(), a.payday());
        BiFunction<LocalDate, LocalDate, BigDecimal> spent = spending(plan,
                forecastStart.isBefore(periodStart) ? forecastStart : periodStart,
                tetPayday.isAfter(today) ? tetPayday : today);
        return new View(a, List.copyOf(plan.getDues()), plan.getExcluded().stream().sorted().toList(), new Overview(PlanMath.today(a, today, spent),
                PlanMath.spendable(a, plan.getDues(), today), PlanMath.forecast(a, today, spent),
                PlanMath.emergency(a, savings(a, today), today)));
    }

    /** Day-to-day spending of the days in [from, to), read once for the days in [first, last]. */
    private BiFunction<LocalDate, LocalDate, BigDecimal> spending(Plan plan, LocalDate first, LocalDate last) {
        TreeMap<LocalDate, BigDecimal> byDay = new TreeMap<>();
        if (!first.isAfter(last)) {
            entries.dayTotals(first, last).stream()
                    .filter(t -> t.getKind().equals("expense") && !plan.getExcluded().contains(t.getCategoryId()))
                    .forEach(t -> byDay.merge(t.getDay(), t.getTotal(), BigDecimal::add));
        }
        return (from, to) -> byDay.subMap(from, true, to, false).values().stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Savings are the recorded ones, plus what went in after that day and less what came out, up to today. */
    private BigDecimal savings(Plan.Assumptions a, LocalDate today) {
        return a.savingsBalance().add(movedSince(a.balanceDate(), today).savings());
    }

    /** {@code savings} is deposits less withdrawals. */
    private record Moved(BigDecimal income, BigDecimal expense, BigDecimal savings) {}

    /** What was recorded on the days after {@code day} up to today; that day itself is in the recorded balance. */
    private Moved movedSince(LocalDate day, LocalDate today) {
        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expense = BigDecimal.ZERO;
        BigDecimal savings = BigDecimal.ZERO;
        LocalDate first = day.plusDays(1);
        if (!first.isAfter(today)) {
            for (ExpenseEntryRepository.DayTotal t : entries.dayTotals(first, today)) {
                switch (t.getKind()) {
                    case "income" -> income = income.add(t.getTotal());
                    case "expense" -> expense = expense.add(t.getTotal());
                    case "saving" -> savings = savings.add(t.getTotal());
                    case "withdraw" -> savings = savings.subtract(t.getTotal());
                    default -> throw new IllegalStateException("Unknown kind " + t.getKind());
                }
            }
        }
        return new Moved(income, expense, savings);
    }

    private Plan.Assumptions parse(Draft d) {
        int payday = whole(d.payday(), "payday", 1, 28, "Ngày lương từ 1 đến 28");
        BigDecimal percent = money(d.savingPercent(), "savingPercent");
        if (percent.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw ApiProblem.badRequest("savingPercent", "Tỷ lệ tiết kiệm từ 0 đến 100");
        }
        String notes = d.notes() == null || d.notes().isBlank() ? null : d.notes().strip();
        if (notes != null && notes.length() > MAX_NOTES) {
            throw ApiProblem.badRequest("notes", "Ghi chú tối đa " + MAX_NOTES + " ký tự");
        }
        Plan.Assumptions a = new Plan.Assumptions(money(d.salary(), "salary"), money(d.rent(), "rent"), percent,
                money(d.dailySpend(), "dailySpend"), payday, date(d.balanceDate(), "balanceDate"),
                money(d.totalMoney(), "totalMoney"), money(d.savingsBalance(), "savingsBalance"),
                money(d.emergencyRent(), "emergencyRent"), money(d.emergencyLiving(), "emergencyLiving"),
                whole(d.emergencyMonths(), "emergencyMonths", 1, 60, "Số tháng dự phòng từ 1 đến 60"),
                money(d.emergencyTight(), "emergencyTight"), money(d.emergencyBonus(), "emergencyBonus"),
                money(d.emergencyTetSpend(), "emergencyTetSpend"), date(d.forecastFrom(), "forecastFrom"),
                date(d.tetDate(), "tetDate"), money(d.tetBonus(), "tetBonus"), money(d.tetBudget(), "tetBudget"), notes);
        if (ChronoUnit.MONTHS.between(PlanMath.paydayOnOrBefore(a.forecastFrom(), payday),
                PlanMath.paydayOnOrBefore(a.tetDate(), payday)) > MAX_PERIODS) {
            throw ApiProblem.badRequest("tetDate", "Dự báo tối đa " + MAX_PERIODS + " kỳ lương");
        }
        return a;
    }

    private static List<Plan.Due> parseDues(List<DueDraft> drafts) {
        List<Plan.Due> dues = new ArrayList<>();
        if (drafts == null) {
            return dues;
        }
        if (drafts.size() > MAX_DUES) {
            throw ApiProblem.badRequest("dues", "Tối đa " + MAX_DUES + " khoản phải trả");
        }
        for (DueDraft d : drafts) {
            String name = d == null || d.name() == null ? "" : d.name().strip();
            if (name.isEmpty() || name.length() > 100) {
                throw ApiProblem.badRequest("dues", "Mỗi khoản phải trả cần tên, tối đa 100 ký tự");
            }
            dues.add(new Plan.Due(name, money(d.amount(), "dues"),
                    d.dueOn() == null || d.dueOn().isBlank() ? null : date(d.dueOn(), "dues"), d.paid()));
        }
        return dues;
    }

    private Set<UUID> parseExcluded(List<String> ids) {
        Set<UUID> known = new LinkedHashSet<>(categories.list().stream().map(Category::getId).toList());
        Set<UUID> excluded = new LinkedHashSet<>();
        for (String raw : ids == null ? List.<String>of() : ids) {
            UUID id;
            try {
                id = UUID.fromString(raw);
            } catch (IllegalArgumentException | NullPointerException e) {
                throw ApiProblem.badRequest("excludedCategoryIds", "Danh mục không hợp lệ");
            }
            if (!known.contains(id)) {
                throw ApiProblem.badRequest("excludedCategoryIds", "Danh mục không tồn tại");
            }
            excluded.add(id);
        }
        return excluded;
    }

    /** An amount or percent of zero or more, with at most two decimals. */
    private static BigDecimal money(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            throw ApiProblem.badRequest(field, "Cần nhập số");
        }
        BigDecimal value;
        try {
            value = new BigDecimal(raw.strip());
        } catch (NumberFormatException e) {
            throw ApiProblem.badRequest(field, "Không phải là số");
        }
        if (value.signum() < 0) {
            throw ApiProblem.badRequest(field, "Không được là số âm");
        }
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() > 2) {
            throw ApiProblem.badRequest(field, "Tối đa 2 chữ số thập phân");
        }
        if (stripped.precision() - stripped.scale() > 12) {
            throw ApiProblem.badRequest(field, "Số quá lớn");
        }
        return value.setScale(2);
    }

    private static int whole(String raw, String field, int min, int max, String message) {
        try {
            int value = Integer.parseInt(raw.strip());
            if (value >= min && value <= max) {
                return value;
            }
        } catch (NumberFormatException | NullPointerException e) {
            // said below
        }
        throw ApiProblem.badRequest(field, message);
    }

    private static LocalDate date(String raw, String field) {
        try {
            LocalDate date = LocalDate.parse(raw.strip());
            if (date.getYear() >= 2000 && date.getYear() <= 2100) {
                return date;
            }
        } catch (DateTimeParseException | NullPointerException e) {
            // said below
        }
        throw ApiProblem.badRequest(field, "Cần ngày hợp lệ");
    }
}
