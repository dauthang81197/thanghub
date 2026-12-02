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

    /** Spending of a category over the months in a range, summed in the database in numeric. */
    interface History {
        UUID getCategoryId();

        BigDecimal getTotal();

        BigDecimal getAverage();
    }

    /**
     * For each category that spent in every one of {@code months} calendar months of [from, to): the sum over
     * those months and the monthly average rounded to two places. Categories missing a month are left out.
     */
    @Query(value = """
            select category_id as categoryId, sum(month_total) as total, round(sum(month_total) / :months, 2) as average
            from (select category_id, date_trunc('month', occurred_on) as month, sum(amount) as month_total
                  from expense_entry
                  where kind = 'expense' and occurred_on >= :from and occurred_on < :to
                  group by category_id, date_trunc('month', occurred_on)) per_month
            group by category_id
            having count(*) = :months""", nativeQuery = true)
    List<History> history(LocalDate from, LocalDate to, int months);
}
