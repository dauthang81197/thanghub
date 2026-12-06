package com.thanghub.calendar;

import com.thanghub.core.study.StudyEvents;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponseException;

@Component
class StudyEventsAdapter implements StudyEvents {
    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");

    private final CalendarService calendar;

    StudyEventsAdapter(CalendarService calendar) {
        this.calendar = calendar;
    }

    @Override
    public UUID create(String title, LocalDate date, LocalTime time, String note) {
        return calendar.create(draft(title, date, time, note)).getId();
    }

    @Override
    public boolean update(UUID id, String title, LocalDate date, LocalTime time, String note) {
        try {
            calendar.update(id, draft(title, date, time, note));
            return true;
        } catch (ErrorResponseException e) {
            if (e.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) {
                return false;
            }
            throw e;
        }
    }

    private static CalendarService.Draft draft(String title, LocalDate date, LocalTime time, String note) {
        return new CalendarService.Draft(title, date.toString(), time.format(HOUR_MINUTE), note, "0", Recurrence.NONE);
    }
}
