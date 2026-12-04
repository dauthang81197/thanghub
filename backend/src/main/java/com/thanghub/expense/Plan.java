package com.thanghub.expense;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The single savings plan: what the owner assumes. Nothing computed from it is stored. */
@Entity
@Table(name = "expense_plan")
class Plan {
    static final int ID = 1;

    @Embeddable
    record Assumptions(
            BigDecimal salary,
            BigDecimal rent,
            @Column(name = "saving_percent") BigDecimal savingPercent,
            @Column(name = "daily_spend") BigDecimal dailySpend,
            int payday,
            @Column(name = "balance_date") LocalDate balanceDate,
            @Column(name = "total_money") BigDecimal totalMoney,
            @Column(name = "savings_balance") BigDecimal savingsBalance,
            @Column(name = "emergency_rent") BigDecimal emergencyRent,
            @Column(name = "emergency_living") BigDecimal emergencyLiving,
            @Column(name = "emergency_months") int emergencyMonths,
            @Column(name = "emergency_tight") BigDecimal emergencyTight,
            @Column(name = "emergency_bonus") BigDecimal emergencyBonus,
            @Column(name = "emergency_tet_spend") BigDecimal emergencyTetSpend,
            @Column(name = "forecast_from") LocalDate forecastFrom,
            @Column(name = "tet_date") LocalDate tetDate,
            @Column(name = "tet_bonus") BigDecimal tetBonus,
            @Column(name = "tet_budget") BigDecimal tetBudget,
            String notes) {}

    @Embeddable
    record Due(String name, BigDecimal amount, @Column(name = "due_on") LocalDate dueOn, boolean paid) {}

    @Id
    private Integer id;

    @Embedded
    private Assumptions assumptions;

    @ElementCollection
    @CollectionTable(name = "expense_plan_due", joinColumns = @JoinColumn(name = "plan_id"))
    @OrderColumn(name = "position")
    private List<Due> dues = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "expense_plan_excluded", joinColumns = @JoinColumn(name = "plan_id"))
    @Column(name = "category_id")
    private Set<UUID> excluded = new HashSet<>();

    protected Plan() {}

    Plan(Assumptions assumptions) {
        this.id = ID;
        this.assumptions = assumptions;
    }

    void change(Assumptions assumptions, List<Due> newDues, Set<UUID> newExcluded) {
        this.assumptions = assumptions;
        dues.clear();
        dues.addAll(newDues);
        excluded.clear();
        excluded.addAll(newExcluded);
    }

    Assumptions getAssumptions() { return assumptions; }
    List<Due> getDues() { return dues; }
    Set<UUID> getExcluded() { return excluded; }
}
