package com.thanghub.english;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface EnglishQuestionRepository extends JpaRepository<EnglishQuestion, UUID> {
    List<EnglishQuestion> findByLessonIdOrderByPosition(UUID lessonId);
}
