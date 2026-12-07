package com.thanghub.expense;

import com.thanghub.core.web.ApiProblem;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/expense/plan")
class PlanController {
    private static final String TOO_LARGE = "File tối đa 2 MB";

    record DueView(String name, String amount, LocalDate dueOn, boolean paid) {}

    /** Shaped like what saving takes, so the form can start from it. */
    record PlanView(String salary, String rent, String savingPercent, String dailySpend, String payday,
            LocalDate balanceDate, String totalMoney, String savingsBalance, String emergencyRent,
            String emergencyLiving, String emergencyMonths, String emergencyTight, String emergencyBonus,
            String emergencyTetSpend, LocalDate forecastFrom, LocalDate tetDate, String tetBonus, String tetBudget,
            String notes, List<UUID> excludedCategoryIds, List<DueView> dues) {}

    record TodayView(LocalDate from, LocalDate to, int days, int elapsed, String spentToday, String usual, String cap,
            String status, String spent, String average, String projected, String max, boolean overPace,
            String difference, String needed) {}

    record SpendableView(LocalDate asOf, LocalDate nextPayday, String totalMoney, String savings, String owed,
            String amount, int days, String perDay, boolean outdated) {}

    record PeriodView(LocalDate from, LocalDate to, int days, String income, String rent, String saving,
            String expected, String left, String actual, String actualLeft, String difference) {}

    record TetView(LocalDate payday, String salary, String bonus, String budget, String left, String gathered) {}

    record ForecastView(List<PeriodView> periods, PeriodView total, TetView tet) {}

    record MilestoneView(LocalDate date, String transfer, String bonus, String tetSpend, String withBonus,
            String withBonusMonths, String withBonusPercent, boolean withBonusReached, String without,
            String withoutMonths, boolean withoutReached) {}

    record EmergencyView(String essential, String target, String minimum, String savings, String transfer, String gap,
            String months, String percent, LocalDate reachedWithBonus, LocalDate reachedWithout,
            List<MilestoneView> milestones) {}

    record OverviewView(TodayView today, SpendableView spendable, ForecastView forecast, EmergencyView emergency) {}

    /** Both null until a plan is saved. */
    record Response(PlanView plan, OverviewView overview) {}

    record BalanceView(LocalDate asOf, LocalDate since, String recorded, String income, String expense, String total,
            String savings, String free) {}

    /** Null until a plan gives a recorded balance to start from. */
    record BalanceResponse(BalanceView balance) {}

    private final PlanService service;

    PlanController(PlanService service) {
        this.service = service;
    }

    @GetMapping
    Response get() {
        return service.view().map(PlanController::response).orElseGet(() -> new Response(null, null));
    }

    @GetMapping("/balance")
    BalanceResponse balance() {
        return new BalanceResponse(service.balance().map(PlanController::balanceView).orElse(null));
    }

    static BalanceView balanceView(PlanService.Balance b) {
        return new BalanceView(b.asOf(), b.since(), money(b.recorded()), money(b.income()), money(b.expense()),
                money(b.total()), money(b.savings()), money(b.free()));
    }

    @PutMapping
    Response save(@RequestBody PlanService.Draft draft) {
        return response(service.save(draft));
    }

    /** The assumptions found in a workbook. Writes nothing and keeps no file. */
    @PostMapping("/read")
    PlanWorkbookReader.Found read(@RequestParam("file") MultipartFile file) {
        if (file.getSize() > ImportController.MAX_BYTES) {
            throw ApiProblem.tooLarge("file", TOO_LARGE);
        }
        try (InputStream in = file.getInputStream()) {
            return PlanWorkbookReader.read(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail tooLarge() {
        return ApiProblem.tooLarge("file", TOO_LARGE).getBody();
    }

    static Response response(PlanService.View view) {
        Plan.Assumptions a = view.assumptions();
        PlanView p = new PlanView(plain(a.salary()), plain(a.rent()), plain(a.savingPercent()), plain(a.dailySpend()),
                String.valueOf(a.payday()), a.balanceDate(), plain(a.totalMoney()), plain(a.savingsBalance()),
                plain(a.emergencyRent()), plain(a.emergencyLiving()), String.valueOf(a.emergencyMonths()),
                plain(a.emergencyTight()), plain(a.emergencyBonus()), plain(a.emergencyTetSpend()), a.forecastFrom(),
                a.tetDate(), plain(a.tetBonus()), plain(a.tetBudget()), a.notes(),
                view.excluded(),
                view.dues().stream().map(d -> new DueView(d.name(), plain(d.amount()), d.dueOn(), d.paid())).toList());
        PlanService.Overview o = view.overview();
        return new Response(p, new OverviewView(today(o.today()), spendable(o.spendable()), forecast(o.forecast()),
                emergency(o.emergency())));
    }

    private static TodayView today(PlanMath.Today t) {
        return new TodayView(t.from(), t.to(), t.days(), t.elapsed(), money(t.spentToday()), money(t.usual()),
                money(t.cap()), t.status().name().toLowerCase(Locale.ROOT), money(t.spent()), money(t.average()),
                money(t.projected()), money(t.max()), t.overPace(), money(t.max().subtract(t.projected()).abs()),
                money(t.needed()));
    }

    private static SpendableView spendable(PlanMath.Spendable s) {
        return new SpendableView(s.asOf(), s.nextPayday(), money(s.totalMoney()), money(s.savings()), money(s.owed()),
                money(s.amount()), s.days(), money(s.perDay()), s.outdated());
    }

    private static ForecastView forecast(PlanMath.Forecast f) {
        PlanMath.Tet t = f.tet();
        return new ForecastView(f.periods().stream().map(PlanController::period).toList(), period(f.total()),
                new TetView(t.payday(), money(t.salary()), money(t.bonus()), money(t.budget()), money(t.left()),
                        money(t.gathered())));
    }

    private static PeriodView period(PlanMath.Period p) {
        return new PeriodView(p.from(), p.to(), p.days(), money(p.income()), money(p.rent()), money(p.saving()),
                money(p.expected()), money(p.left()), money(p.actual()), money(p.actualLeft()), money(p.difference()));
    }

    private static EmergencyView emergency(PlanMath.Emergency e) {
        return new EmergencyView(money(e.essential()), money(e.target()), money(e.minimum()), money(e.savings()),
                money(e.transfer()), money(e.gap()), plain(e.months()), plain(e.percent()), e.reachedWithBonus(),
                e.reachedWithout(), e.milestones().stream()
                        .map(m -> new MilestoneView(m.date(), money(m.transfer()), money(m.bonus()), money(m.tetSpend()),
                                money(m.withBonus()), plain(m.withBonusMonths()), plain(m.withBonusPercent()),
                                m.withBonusReached(), money(m.without()), plain(m.withoutMonths()), m.withoutReached()))
                        .toList());
    }

    private static String money(BigDecimal v) {
        // To a dong, written with two decimals like every other amount of the API.
        return v == null ? null : v.setScale(0, java.math.RoundingMode.HALF_UP).setScale(2).toPlainString();
    }

    /** As a person would type it back: no trailing zeros. */
    private static String plain(BigDecimal v) {
        if (v == null) {
            return null;
        }
        return v.signum() == 0 ? "0" : v.stripTrailingZeros().toPlainString();
    }
}
