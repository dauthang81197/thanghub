package com.thanghub.english;

import com.thanghub.core.study.StudyLocks;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** A review task may not be finished by hand until its quiz is passed. */
@Component
class EnglishLocks implements StudyLocks {
    private final EnglishLessonRepository lessons;

    EnglishLocks(EnglishLessonRepository lessons) {
        this.lessons = lessons;
    }

    @Override
    public boolean locksDone(UUID taskId) {
        return lessons.existsByTaskIdAndPassedAtIsNull(taskId);
    }
}
