package com.thanghub.course;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface CourseLessonRepository extends JpaRepository<CourseLesson, UUID> {
    List<CourseLesson> findByCourseIdOrderByPositionAscCreatedAtAsc(UUID courseId);

    List<CourseLesson> findByCourseIdIn(Collection<UUID> courseIds);

    @Query("select coalesce(max(l.position), 0) from CourseLesson l where l.courseId = :courseId")
    int lastPosition(UUID courseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from CourseLesson l where l.id = :id")
    Optional<CourseLesson> findForUpdate(UUID id);
}
