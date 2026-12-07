package com.thanghub.english;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface VocabNoteRepository extends JpaRepository<VocabNote, UUID> {
    List<VocabNote> findAllByOrderByCreatedAtDesc();

    @Transactional
    @Modifying
    @Query("update VocabNote n set n.status = 'failed' where n.status = 'processing'")
    int failProcessing();
}
