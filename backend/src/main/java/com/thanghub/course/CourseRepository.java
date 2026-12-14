package com.thanghub.course;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface CourseRepository extends JpaRepository<Course, UUID> {
    List<Course> findAllByOrderByCreatedAtAsc();

    List<Course> findByParentIdIsNullOrderByCreatedAtAsc();

    long countBySubjectId(UUID subjectId);

    List<Course> findByParentIdOrderByCreatedAtAsc(UUID parentId);

    /** Holds the row until the transaction ends, so writers take turns. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Course c where c.id = :id")
    Optional<Course> findForUpdate(UUID id);
}
