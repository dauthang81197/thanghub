package com.thanghub.expense;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ExpenseEntryRepository extends JpaRepository<ExpenseEntry, UUID> {
    List<ExpenseEntry> findByOccurredOnBetweenOrderByOccurredOnDescCreatedAtDesc(LocalDate from, LocalDate to);
}
