package com.thanghub.expense;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface AlertDismissalRepository extends JpaRepository<AlertDismissal, UUID> {
    boolean existsByMonthAndScopeAndLevel(String month, String scope, String level);

    boolean existsByScopeAndLevel(String scope, String level);
}
