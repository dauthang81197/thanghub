package com.thanghub.calendar;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CalendarEventRepository extends JpaRepository<CalendarEvent, UUID> {
    List<CalendarEvent> findByStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAscTitleAsc(Instant from, Instant to);
}
