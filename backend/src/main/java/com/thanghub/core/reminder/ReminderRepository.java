package com.thanghub.core.reminder;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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

    /** Locks the row, so "seen" and "snooze" arriving together are applied one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reminder r where r.id = :id")
    Optional<Reminder> findForUpdate(UUID id);

    /** Closes snoozed reminders that wait to come back; the row stays as a record of having shown. */
    @Modifying
    @Query("""
            update Reminder r set r.seenAt = :now
            where r.sourceType = :sourceType and r.sourceId = :sourceId
            and r.firstDeliveredAt is not null and r.deliveredAt is null and r.seenAt is null""")
    int closeSnoozed(String sourceType, UUID sourceId, Instant now);

    @Modifying
    @Query("update Reminder r set r.title = :title where r.sourceType = :sourceType and r.sourceId = :sourceId and r.firstDeliveredAt is null")
    int retitleNeverShown(String sourceType, UUID sourceId, String title);

    @Modifying
    @Query("delete from Reminder r where r.sourceType = :sourceType and r.sourceId = :sourceId and r.firstDeliveredAt is null")
    int deleteNeverShown(String sourceType, UUID sourceId);

    /** Held by every scan until it commits; scans share it, so they still run side by side. */
    @Query(value = "select count(*) from (select pg_advisory_xact_lock_shared(727100)) held", nativeQuery = true)
    long joinDelivery();

    /** Held by whoever must not overlap a scan, until its transaction ends. */
    @Query(value = "select count(*) from (select pg_advisory_xact_lock(727100)) held", nativeQuery = true)
    long holdDelivery();
}
