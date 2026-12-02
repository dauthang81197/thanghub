package com.thanghub.expense;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/expense/goals")
class GoalController {
    /** Text fields so a wrong one is reported by name. */
    record GoalBody(String name, String target, String deadline) {}

    record DepositBody(String amount) {}

    record DepositView(UUID id, String amount, Instant createdAt) {}

    record GoalView(UUID id, String name, String target, LocalDate deadline, String saved, String remaining,
            int percent, boolean completed, List<DepositView> deposits) {}

    private final GoalService service;

    GoalController(GoalService service) {
        this.service = service;
    }

    @GetMapping
    List<GoalView> list() {
        return service.list().stream().map(GoalController::view).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    GoalView create(@RequestBody GoalBody body) {
        return view(service.create(new GoalService.Draft(body.name(), body.target(), body.deadline())));
    }

    @PutMapping("/{id}")
    GoalView update(@PathVariable UUID id, @RequestBody GoalBody body) {
        return view(service.update(id, new GoalService.Draft(body.name(), body.target(), body.deadline())));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        service.delete(id);
    }

    @PostMapping("/{id}/deposits")
    @ResponseStatus(HttpStatus.CREATED)
    GoalView addDeposit(@PathVariable UUID id, @RequestBody DepositBody body) {
        return view(service.addDeposit(id, body.amount()));
    }

    @PutMapping("/{id}/deposits/{depositId}")
    GoalView updateDeposit(@PathVariable UUID id, @PathVariable UUID depositId, @RequestBody DepositBody body) {
        return view(service.updateDeposit(id, depositId, body.amount()));
    }

    @DeleteMapping("/{id}/deposits/{depositId}")
    GoalView deleteDeposit(@PathVariable UUID id, @PathVariable UUID depositId) {
        return view(service.deleteDeposit(id, depositId));
    }

    private static String money(BigDecimal v) {
        return v.setScale(2).toPlainString();
    }

    private static GoalView view(GoalService.Progress p) {
        return new GoalView(p.goal().getId(), p.goal().getName(), money(p.goal().getTarget()), p.goal().getDeadline(),
                money(p.saved()), money(p.remaining()), p.percent(), p.completed(),
                p.deposits().stream().map(d -> new DepositView(d.id(), money(d.amount()), d.createdAt())).toList());
    }
}
