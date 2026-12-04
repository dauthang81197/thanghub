package com.thanghub.expense;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface BackupRepository extends JpaRepository<Backup, LocalDate> {
    List<Backup> findAllByOrderByDayDesc();
}
