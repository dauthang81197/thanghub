package com.thanghub.course;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface CourseAttemptRepository extends JpaRepository<CourseAttempt, UUID> {
    /** Every hand-in of these lessons; the caller picks the best of each. */
    List<CourseAttempt> findByLessonIdIn(Collection<UUID> lessonIds);
}
