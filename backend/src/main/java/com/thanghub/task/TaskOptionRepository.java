package com.thanghub.task;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface TaskOptionRepository extends JpaRepository<TaskOption, UUID> {
    List<TaskOption> findAllByOrderByPropertyAscPositionAsc();

    List<TaskOption> findByPropertyOrderByPositionAsc(String property);

    Optional<TaskOption> findFirstByPropertyAndNameIgnoreCase(String property, String name);
}
