package com.thanghub.core.common;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Something not finished on its day moves two days on, and again each time that day passes too. */
public final class Rollover {
    public static final int STEP_DAYS = 2;

    private Rollover() {}

    /** The first day at or after {@code today} that is a whole number of steps after {@code due}. */
    public static LocalDate next(LocalDate due, LocalDate today) {
        long late = ChronoUnit.DAYS.between(due, today);
        return late <= 0 ? due : due.plusDays((late + STEP_DAYS - 1) / STEP_DAYS * STEP_DAYS);
    }
}
