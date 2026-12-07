package com.thanghub.core.study;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/** What the study module needs from the calendar; the calendar module implements it. Times are Vietnam local. */
public interface StudyEvents {
    /** A one-off event reminding at its start. */
    UUID create(String title, LocalDate date, LocalTime time, String note);

    /** Changes the event; false when it no longer exists. */
    boolean update(UUID id, String title, LocalDate date, LocalTime time, String note);
}
