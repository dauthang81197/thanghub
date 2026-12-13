package com.thanghub.course;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface CourseLessonFileRepository extends JpaRepository<CourseLessonFile, UUID> {
    List<CourseLessonFile> findByLessonIdIn(Collection<UUID> lessonIds);

    @Query("select coalesce(max(f.position), 0) from CourseLessonFile f where f.lessonId = :lessonId")
    int lastPosition(UUID lessonId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from CourseLessonFile f where f.id = :id")
    Optional<CourseLessonFile> findForUpdate(UUID id);
}
