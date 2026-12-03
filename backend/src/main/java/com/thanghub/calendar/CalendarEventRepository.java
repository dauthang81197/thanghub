package com.thanghub.calendar;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface CalendarEventRepository extends JpaRepository<CalendarEvent, UUID> {
    /** One-offs starting in {@code [from, to)} and every series already begun before {@code to}. */
    @Query("""
            select e from CalendarEvent e
            where e.startsAt < :to and (e.repeat <> 'none' or e.startsAt >= :from)""")
    List<CalendarEvent> happeningBetween(Instant from, Instant to);

    /** Taken by edit and delete before they touch the event's reminders. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from CalendarEvent e where e.id = :id")
    Optional<CalendarEvent> findForUpdate(UUID id);

    /** For the reminder scan, which must not wait: an edit holding the row plans the reminder itself. */
    @Query(value = "select * from cal_event where id = :id for update skip locked", nativeQuery = true)
    Optional<CalendarEvent> findUnlocked(UUID id);
}
