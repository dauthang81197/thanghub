package com.thanghub.core.study;

import java.util.UUID;

/** Asked by the task module before it marks a task finished; the study module answers. */
public interface StudyLocks {
    /** True while the task may not be set to a finished status by hand. */
    boolean locksDone(UUID taskId);
}
