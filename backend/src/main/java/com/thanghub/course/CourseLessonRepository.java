package com.thanghub.course;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface CourseLessonRepository extends JpaRepository<CourseLesson, UUID> {
    record Count(UUID courseId, long lessons) {}

    List<CourseLesson> findByCourseIdOrderByPositionAscCreatedAtAsc(UUID courseId);

    @Query("select new com.thanghub.course.CourseLessonRepository$Count(l.courseId, count(l)) from CourseLesson l group by l.courseId")
    List<Count> countByCourse();

    @Query("select coalesce(max(l.position), 0) from CourseLesson l where l.courseId = :courseId")
    int lastPosition(UUID courseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from CourseLesson l where l.id = :id")
    Optional<CourseLesson> findForUpdate(UUID id);
}
