package com.thanghub.expense;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

/**
 * The formulas of the plan, from the assumptions and what was spent. Money worked out here is rounded to a dong, and
 * comparisons are made before rounding. A pay period runs from one payday up to, not including, the next.
 */
final class PlanMath {
    static final int MILESTONES = 12;
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    /** {@code actual}, {@code actualLeft} and {@code difference} are null for a period that has not started. */
    record Period(LocalDate from, LocalDate to, int days, BigDecimal income, BigDecimal rent, BigDecimal saving,
            BigDecimal expected, BigDecimal left, BigDecimal actual, BigDecimal actualLeft, BigDecimal difference) {}

    /** The pay period Tết falls in: its salary, the bonus and what Tết is expected to take. */
    record Tet(LocalDate payday, BigDecimal salary, BigDecimal bonus, BigDecimal budget, BigDecimal left,
            BigDecimal gathered) {}

    /** {@code total} has no dates; its actual figures add up only the periods that have started. */
    record Forecast(List<Period> periods, Period total, Tet tet) {}

    /** What is free to spend from the recorded balance until the payday after it. */
    record Spendable(LocalDate asOf, LocalDate nextPayday, BigDecimal totalMoney, BigDecimal savings, BigDecimal owed,
            BigDecimal amount, int days, BigDecimal perDay, boolean outdated) {}

    record Milestone(LocalDate date, BigDecimal transfer, BigDecimal bonus, BigDecimal tetSpend, BigDecimal withBonus,
            BigDecimal withBonusMonths, BigDecimal withBonusPercent, boolean withBonusReached, BigDecimal without,
            BigDecimal withoutMonths, boolean withoutReached) {}

    /** Months and percents are null when there is nothing to divide by. */
    record Emergency(BigDecimal essential, BigDecimal target, BigDecimal minimum, BigDecimal savings,
            BigDecimal transfer, BigDecimal gap, BigDecimal months, BigDecimal percent, LocalDate reachedWithBonus,
            LocalDate reachedWithout, List<Milestone> milestones) {}

    enum DayStatus { OK, ABOVE_USUAL, OVER_CAP }

    /** The pay period holding today. {@code needed} is null once no day of it is left after today. */
    record Today(LocalDate from, LocalDate to, int days, int elapsed, BigDecimal spentToday, BigDecimal usual,
            BigDecimal cap, DayStatus status, BigDecimal spent, BigDecimal average, BigDecimal projected,
            BigDecimal max, boolean overPace, BigDecimal needed) {}

    private PlanMath() {}

    static LocalDate paydayOnOrBefore(LocalDate day, int payday) {
        return day.getDayOfMonth() >= payday ? day.withDayOfMonth(payday) : day.minusMonths(1).withDayOfMonth(payday);
    }

    /** What goes to savings each pay period. */
    static BigDecimal saving(Plan.Assumptions a) {
        return a.salary().multiply(a.savingPercent()).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
    }

    /** {@code spent} gives the day-to-day spending of the days in [from, to). */
    static Forecast forecast(Plan.Assumptions a, LocalDate today, BiFunction<LocalDate, LocalDate, BigDecimal> spent) {
        BigDecimal saving = saving(a);
        LocalDate tetPayday = paydayOnOrBefore(a.tetDate(), a.payday());
        List<Period> periods = new ArrayList<>();
        for (LocalDate from = paydayOnOrBefore(a.forecastFrom(), a.payday()); from.isBefore(tetPayday);
                from = from.plusMonths(1)) {
            LocalDate to = from.plusMonths(1);
            int days = days(from, to);
            BigDecimal expected = a.dailySpend().multiply(BigDecimal.valueOf(days));
            BigDecimal left = a.salary().subtract(a.rent()).subtract(saving).subtract(expected);
            BigDecimal actual = from.isAfter(today) ? null : spent.apply(from, to);
            BigDecimal actualLeft = actual == null ? null
                    : a.salary().subtract(a.rent()).subtract(saving).subtract(actual);
            periods.add(new Period(from, to, days, a.salary(), a.rent(), saving, expected, left, actual, actualLeft,
                    actual == null ? null : actualLeft.subtract(left)));
        }
        Period total = new Period(null, null, periods.stream().mapToInt(Period::days).sum(),
                sum(periods, Period::income), sum(periods, Period::rent), sum(periods, Period::saving),
                sum(periods, Period::expected), sum(periods, Period::left), sum(periods, Period::actual),
                sum(periods, Period::actualLeft), sum(periods, Period::difference));
        BigDecimal tetLeft = a.salary().add(a.tetBonus()).subtract(a.tetBudget());
        return new Forecast(periods, total, new Tet(tetPayday, a.salary(), a.tetBonus(), a.tetBudget(), tetLeft,
                total.saving().add(total.left()).add(tetLeft)));
    }

    static Spendable spendable(Plan.Assumptions a, List<Plan.Due> dues, LocalDate today) {
        LocalDate next = paydayOnOrBefore(a.balanceDate(), a.payday()).plusMonths(1);
        BigDecimal owed = dues.stream()
                .filter(d -> !d.paid() && (d.dueOn() == null || d.dueOn().isBefore(next)))
                .map(Plan.Due::amount).reduce(ZERO, BigDecimal::add);
        BigDecimal amount = a.totalMoney().subtract(a.savingsBalance()).subtract(owed);
        int days = days(a.balanceDate(), next);
        return new Spendable(a.balanceDate(), next, a.totalMoney(), a.savingsBalance(), owed, amount, days,
                divide(amount, days), !next.isAfter(today));
    }

    /** {@code savings} is what is in savings today. */
    static Emergency emergency(Plan.Assumptions a, BigDecimal savings, LocalDate today) {
        BigDecimal essential = a.emergencyRent().add(a.emergencyLiving());
        BigDecimal target = essential.multiply(BigDecimal.valueOf(a.emergencyMonths()));
        BigDecimal transfer = saving(a);
        LocalDate tetPayday = paydayOnOrBefore(a.tetDate(), a.payday());
        List<Milestone> milestones = new ArrayList<>();
        milestones.add(milestone(today, ZERO, ZERO, ZERO, savings, savings, essential, target));
        BigDecimal with = savings;
        BigDecimal without = savings;
        LocalDate payday = paydayOnOrBefore(today, a.payday());
        for (int i = 0; i < MILESTONES; i++) {
            payday = payday.plusMonths(1);
            boolean tet = payday.equals(tetPayday);
            BigDecimal bonus = tet ? a.emergencyBonus() : ZERO;
            BigDecimal tetSpend = tet ? a.emergencyTetSpend() : ZERO;
            with = with.add(transfer).add(bonus).subtract(tetSpend);
            without = without.add(transfer).subtract(tetSpend);
            milestones.add(milestone(payday, transfer, bonus, tetSpend, with, without, essential, target));
        }
        return new Emergency(essential, target, a.emergencyTight().multiply(BigDecimal.valueOf(a.emergencyMonths())),
                savings, transfer, target.subtract(savings).max(ZERO), ratio(savings, essential),
                percent(savings, target),
                milestones.stream().filter(Milestone::withBonusReached).map(Milestone::date).findFirst().orElse(null),
                milestones.stream().filter(Milestone::withoutReached).map(Milestone::date).findFirst().orElse(null),
                milestones);
    }

    static Today today(Plan.Assumptions a, LocalDate today, BiFunction<LocalDate, LocalDate, BigDecimal> spent) {
        LocalDate from = paydayOnOrBefore(today, a.payday());
        LocalDate to = from.plusMonths(1);
        int days = days(from, to);
        int elapsed = days(from, today) + 1;
        BigDecimal spentToday = spent.apply(today, today.plusDays(1));
        BigDecimal soFar = spent.apply(from, today.plusDays(1));
        BigDecimal max = a.salary().subtract(a.rent()).subtract(saving(a)).max(ZERO);
        DayStatus status = spentToday.multiply(BigDecimal.valueOf(days)).compareTo(max) > 0 ? DayStatus.OVER_CAP
                : spentToday.compareTo(a.dailySpend()) > 0 ? DayStatus.ABOVE_USUAL : DayStatus.OK;
        boolean overPace = soFar.multiply(BigDecimal.valueOf(days))
                .compareTo(max.multiply(BigDecimal.valueOf(elapsed))) > 0;
        BigDecimal needed = days <= elapsed ? null : divide(max.subtract(soFar), days - elapsed).max(ZERO);
        return new Today(from, to, days, elapsed, spentToday, a.dailySpend(), divide(max, days), status, soFar,
                divide(soFar, elapsed), divide(soFar.multiply(BigDecimal.valueOf(days)), elapsed), max, overPace, needed);
    }

    private static Milestone milestone(LocalDate date, BigDecimal transfer, BigDecimal bonus, BigDecimal tetSpend,
            BigDecimal with, BigDecimal without, BigDecimal essential, BigDecimal target) {
        return new Milestone(date, transfer, bonus, tetSpend, with, ratio(with, essential), percent(with, target),
                target.signum() > 0 && with.compareTo(target) >= 0, without, ratio(without, essential), target.signum() > 0 && without.compareTo(target) >= 0);
    }

    private static BigDecimal sum(List<Period> periods, java.util.function.Function<Period, BigDecimal> figure) {
        return periods.stream().map(figure).filter(java.util.Objects::nonNull).reduce(ZERO, BigDecimal::add);
    }

    private static int days(LocalDate from, LocalDate to) {
        return (int) ChronoUnit.DAYS.between(from, to);
    }

    private static BigDecimal divide(BigDecimal amount, int by) {
        return amount.divide(BigDecimal.valueOf(by), 0, RoundingMode.HALF_UP);
    }

    private static BigDecimal ratio(BigDecimal part, BigDecimal whole) {
        return whole.signum() == 0 ? null : part.divide(whole, 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        return ExpenseService.rate(part, whole);
    }
}
