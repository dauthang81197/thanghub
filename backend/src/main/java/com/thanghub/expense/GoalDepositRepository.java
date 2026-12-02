package com.thanghub.expense;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface GoalDepositRepository extends JpaRepository<GoalDeposit, UUID> {
    @Modifying
    @Query("delete from GoalDeposit d where d.goalId = :goalId")
    void deleteByGoalId(UUID goalId);
}
