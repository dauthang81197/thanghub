package com.thanghub.task;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface TaskCreationRepository extends JpaRepository<TaskCreation, UUID> {}
