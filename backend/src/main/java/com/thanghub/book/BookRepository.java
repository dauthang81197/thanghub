package com.thanghub.book;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface BookRepository extends JpaRepository<Book, UUID> {
    List<Book> findAllByOrderByCreatedAtDesc();

    List<Book> findByStatusOrderByCreatedAtDesc(String status);

    Optional<Book> findFirstByCategoryIgnoreCaseAndIdNotOrderByCreatedAtAsc(String category, UUID id);

    /** Holds the row until the transaction ends, so writers take turns and none writes back stale columns. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Book b where b.id = :id")
    Optional<Book> findForUpdate(UUID id);

    /** Touches only the page, and only while the book still has the same file. */
    @Transactional
    @Modifying
    @Query("update Book b set b.lastPage = :page where b.id = :id and b.fileKey = :fileKey")
    void savePage(UUID id, String fileKey, int page);
}
