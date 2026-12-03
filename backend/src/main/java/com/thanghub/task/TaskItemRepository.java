package com.thanghub.task;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface TaskItemRepository extends JpaRepository<TaskItem, UUID> {
    /** Oldest first (a new task goes to the end), tags loaded in the same query. */
    @Query("select t from TaskItem t left join fetch t.tags order by t.createdAt, t.id")
    List<TaskItem> findAllWithTags();

    /** Locks the row so two edits of different cells apply one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TaskItem t where t.id = ?1")
    Optional<TaskItem> findForUpdate(UUID id);
}
