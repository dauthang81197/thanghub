package com.thanghub.english;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface EnglishNoteRepository extends JpaRepository<EnglishNote, UUID> {
    List<EnglishNote> findAllByOrderByCreatedAtDesc();

    /** After a restart nothing is working on a note that was being processed. */
    @Transactional
    @Modifying
    @Query("update EnglishNote n set n.status = 'failed' where n.status = 'processing'")
    int failProcessing();
}
