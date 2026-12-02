package com.thanghub.expense;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface IncomeTargetRepository extends JpaRepository<IncomeTarget, UUID> {
    Optional<IncomeTarget> findByEffectiveFrom(LocalDate effectiveFrom);
}
