package com.thanghub.expense;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface BudgetRepository extends JpaRepository<Budget, UUID> {
    Optional<Budget> findByCategoryIdAndEffectiveFrom(UUID categoryId, LocalDate effectiveFrom);

    Optional<Budget> findByCategoryIdIsNullAndEffectiveFrom(LocalDate effectiveFrom);
}
