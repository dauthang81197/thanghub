package com.thanghub.core.reminder;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface ReminderRepository extends JpaRepository<Reminder, UUID> {
    /** Due and not yet shown. Rows another scan holds are skipped, so a reminder is delivered once. */
    @Query(value = """
            select * from core_reminder
            where delivered_at is null and seen_at is null and next_at <= :now
            order by next_at
            for update skip locked""", nativeQuery = true)
    List<Reminder> lockDue(Instant now);

    List<Reminder> findByDeliveredAtIsNotNullAndSeenAtIsNullOrderByDueAtDesc();

    @Modifying
    @Query("delete from Reminder r where r.sourceType = :sourceType and r.sourceId = :sourceId and r.firstDeliveredAt is null")
    int deleteNeverShown(String sourceType, UUID sourceId);
}
