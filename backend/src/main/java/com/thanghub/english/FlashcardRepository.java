package com.thanghub.english;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface FlashcardRepository extends JpaRepository<Flashcard, UUID> {
    List<Flashcard> findByNoteId(UUID noteId);

    @Query("""
            select c from Flashcard c
            where lower(c.word) like lower(concat('%', :q, '%')) or lower(c.meaning) like lower(concat('%', :q, '%'))
            order by c.createdAt desc, c.word""")
    List<Flashcard> search(String q);

    List<Flashcard> findAllByOrderByCreatedAtDescWordAsc();
}
