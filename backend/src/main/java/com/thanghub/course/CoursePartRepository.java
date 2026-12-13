package com.thanghub.course;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface CoursePartRepository extends JpaRepository<CoursePart, UUID> {
    List<CoursePart> findByLessonIdOrderByPositionAscCreatedAtAsc(UUID lessonId);

    List<CoursePart> findByLessonIdIn(Collection<UUID> lessonIds);

    @Query("select coalesce(max(p.position), 0) from CoursePart p where p.lessonId = :lessonId")
    int lastPosition(UUID lessonId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from CoursePart p where p.id = :id")
    Optional<CoursePart> findForUpdate(UUID id);
}
