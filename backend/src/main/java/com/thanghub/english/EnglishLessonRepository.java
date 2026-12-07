package com.thanghub.english;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface EnglishLessonRepository extends JpaRepository<EnglishLesson, UUID> {
    boolean existsByTaskIdAndPassedAtIsNull(UUID taskId);

    List<EnglishLesson> findByNoteIdOrderByPosition(UUID noteId);

    List<EnglishLesson> findByStatusAndSessionIdIsNullOrderByCreatedAtAscPositionAsc(String status);

    List<EnglishLesson> findBySessionIdNotNullOrderByCreatedAtAscPositionAsc();

    List<EnglishLesson> findByNoteIdInOrderByPosition(Collection<UUID> noteIds);
}
