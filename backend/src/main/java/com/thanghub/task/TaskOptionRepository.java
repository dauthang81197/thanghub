package com.thanghub.task;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface TaskOptionRepository extends JpaRepository<TaskOption, UUID> {
    List<TaskOption> findAllByOrderByPropertyAscPositionAscIdAsc();

    List<TaskOption> findByPropertyOrderByPositionAscIdAsc(String property);

    Optional<TaskOption> findFirstByPropertyAndNameIgnoreCase(String property, String name);

    /**
     * Locks every value of a column, in id order. A real {@code for update}: only that blocks the foreign key
     * check of a task being pointed at one of them.
     */
    @Query(value = "select * from task_option where property = ?1 order by id for update", nativeQuery = true)
    List<TaskOption> lockColumn(String property);

    /**
     * Holds the values a task is about to be pointed at, before the task itself is locked. A deletion takes
     * values first and tasks second as well, so the two wait for each other instead of deadlocking.
     */
    @Query(value = "select cast(id as varchar) from task_option where id in (?1) order by id for key share", nativeQuery = true)
    List<String> hold(Collection<UUID> ids);
}
