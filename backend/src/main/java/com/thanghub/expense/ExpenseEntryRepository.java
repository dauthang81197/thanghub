package com.thanghub.expense;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ExpenseEntryRepository extends JpaRepository<ExpenseEntry, UUID> {
    List<ExpenseEntry> findByOccurredOnBetweenOrderByOccurredOnDescCreatedAtDesc(LocalDate from, LocalDate to);

    /** One row per (kind, category) with the exact sum, computed by the database in numeric. */
    interface Total {
        String getKind();

        UUID getCategoryId();

        BigDecimal getTotal();
    }

    @Query("""
            select e.kind as kind, e.categoryId as categoryId, sum(e.amount) as total
            from ExpenseEntry e where e.occurredOn between :from and :to
            group by e.kind, e.categoryId""")
    List<Total> totals(LocalDate from, LocalDate to);

    /** When the most recent entry was recorded, or null if none ever was. */
    @Query("select max(e.createdAt) from ExpenseEntry e")
    java.time.Instant lastCreatedAt();
}
