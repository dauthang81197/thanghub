package com.thanghub.core.study;

import java.time.LocalDate;
import java.util.UUID;

/** What the study module needs from tasks; the task module implements it so study never depends on it. */
public interface StudyTasks {
    /** A new task with the first status, due on {@code due} (Vietnam date, no time of day). */
    UUID create(String title, String description, LocalDate due);

    /** Moves the task to the first finished status (the study lock does not apply); false when no status is finished. */
    boolean complete(UUID taskId);
}
