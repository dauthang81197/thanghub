package com.thanghub.english;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface EnglishSessionRepository extends JpaRepository<EnglishSession, UUID> {
    List<EnglishSession> findByDayGreaterThanEqualOrderByDay(LocalDate day);

    List<EnglishSession> findByDayLessThanOrderByDay(LocalDate day);

    Optional<EnglishSession> findByDay(LocalDate day);
}
