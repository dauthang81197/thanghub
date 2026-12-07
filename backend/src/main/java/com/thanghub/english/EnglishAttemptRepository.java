package com.thanghub.english;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface EnglishAttemptRepository extends JpaRepository<EnglishAttempt, UUID> {
    List<EnglishAttempt> findByLessonIdIn(Collection<UUID> lessonIds);
}
