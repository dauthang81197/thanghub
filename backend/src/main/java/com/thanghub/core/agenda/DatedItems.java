package com.thanghub.core.agenda;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Things with a date that are not calendar events, for whoever shows or sends the whole agenda. */
public interface DatedItems {
    /** {@code time} is null for something due on a day rather than at an hour. Date and time are Vietnam local. */
    record Item(UUID id, String title, String note, LocalDate date, LocalTime time, boolean done) {}

    List<Item> dated();
}
