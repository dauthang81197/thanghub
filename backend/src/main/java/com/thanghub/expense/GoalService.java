package com.thanghub.expense;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Savings goals and the amounts set aside for them. Totals are always summed from the deposits. */
@Service
class GoalService {
    private static final int MAX_NAME = 100;

    record Draft(String name, String target, String deadline) {}

    record DepositRow(UUID id, BigDecimal amount, Instant createdAt) {}

    /** {@code percent} is the real figure and may pass 100; {@code remaining} never goes below zero. */
    record Progress(Goal goal, BigDecimal saved, BigDecimal remaining, int percent, boolean completed,
            List<DepositRow> deposits) {}

    private final GoalRepository goals;
    private final GoalDepositRepository deposits;
    private final Clock clock;

    GoalService(GoalRepository goals, GoalDepositRepository deposits, Clock clock) {
        this.goals = goals;
        this.deposits = deposits;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    List<Progress> list() {
        Map<UUID, List<GoalDeposit>> byGoal = new HashMap<>();
        deposits.findAll().forEach(d -> byGoal.computeIfAbsent(d.getGoalId(), k -> new java.util.ArrayList<>()).add(d));
        return goals.findAllByOrderByCreatedAtAscIdAsc().stream()
                .map(g -> progress(g, byGoal.getOrDefault(g.getId(), List.of()))).toList();
    }

    @Transactional(readOnly = true)
    Progress get(UUID id) {
        Goal goal = require(id);
        return progress(goal, deposits.findAll().stream().filter(d -> d.getGoalId().equals(id)).toList());
    }

    private static Progress progress(Goal goal, List<GoalDeposit> rows) {
        BigDecimal saved = rows.stream().map(GoalDeposit::getAmount).reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        BigDecimal remaining = goal.getTarget().subtract(saved).max(BigDecimal.ZERO.setScale(2));
        int percent = saved.multiply(BigDecimal.valueOf(100)).divide(goal.getTarget(), 0, java.math.RoundingMode.DOWN)
                .intValue();
        List<DepositRow> sorted = rows.stream()
                .sorted(Comparator.comparing(GoalDeposit::getCreatedAt).thenComparing(GoalDeposit::getId).reversed())
                .map(d -> new DepositRow(d.getId(), d.getAmount(), d.getCreatedAt())).toList();
        return new Progress(goal, saved, remaining, percent, saved.compareTo(goal.getTarget()) >= 0, sorted);
    }

    @Transactional
    Progress create(Draft draft) {
        Goal goal = new Goal(UuidV7.next(), name(draft.name()), ExpenseService.parseAmount(draft.target(), "target"),
                deadline(draft.deadline()), Instant.now(clock));
        return progress(goals.save(goal), List.of());
    }

    @Transactional
    Progress update(UUID id, Draft draft) {
        Goal goal = require(id);
        goal.update(name(draft.name()), ExpenseService.parseAmount(draft.target(), "target"), deadline(draft.deadline()));
        goals.save(goal);
        return get(id);
    }

    /** Removes the goal and every amount set aside for it. */
    @Transactional
    void delete(UUID id) {
        Goal goal = require(id);
        deposits.deleteByGoalId(id);
        goals.delete(goal);
    }

    @Transactional
    Progress addDeposit(UUID goalId, String amount) {
        require(goalId);
        deposits.save(new GoalDeposit(UuidV7.next(), goalId, ExpenseService.parseAmount(amount, "amount"),
                Instant.now(clock)));
        return get(goalId);
    }

    @Transactional
    Progress updateDeposit(UUID goalId, UUID depositId, String amount) {
        GoalDeposit deposit = requireDeposit(goalId, depositId);
        deposit.setAmount(ExpenseService.parseAmount(amount, "amount"));
        deposits.save(deposit);
        return get(goalId);
    }

    @Transactional
    Progress deleteDeposit(UUID goalId, UUID depositId) {
        deposits.delete(requireDeposit(goalId, depositId));
        return get(goalId);
    }

    private Goal require(UUID id) {
        return goals.findById(id).orElseThrow(() -> ApiProblem.notFound("Mục tiêu không còn tồn tại"));
    }

    private GoalDeposit requireDeposit(UUID goalId, UUID depositId) {
        require(goalId);
        return deposits.findById(depositId).filter(d -> d.getGoalId().equals(goalId))
                .orElseThrow(() -> ApiProblem.notFound("Khoản đã dành không còn tồn tại"));
    }

    private static String name(String raw) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty()) {
            throw ApiProblem.badRequest("name", "Cần nhập tên mục tiêu");
        }
        if (name.length() > MAX_NAME) {
            throw ApiProblem.badRequest("name", "Tên tối đa " + MAX_NAME + " ký tự");
        }
        return name;
    }

    private static LocalDate deadline(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw ApiProblem.badRequest("deadline", "Hạn phải có dạng YYYY-MM-DD");
        }
    }
}
