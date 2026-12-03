package com.thanghub.book;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface BookRepository extends JpaRepository<Book, UUID> {
    List<Book> findAllByOrderByCreatedAtDesc();

    List<Book> findByStatusOrderByCreatedAtDesc(String status);

    Optional<Book> findFirstByCategoryIgnoreCaseAndIdNotOrderByCreatedAtAsc(String category, UUID id);
}
