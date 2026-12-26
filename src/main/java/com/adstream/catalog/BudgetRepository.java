package com.adstream.catalog;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface BudgetRepository extends JpaRepository<Budget, UUID> {

    @Modifying
    @Query(value = """
            INSERT INTO campaign_budgets (campaign_id, total_micros, daily_limit_micros)
            VALUES (:campaignId, :total, :dailyLimit)
            ON CONFLICT (campaign_id) DO NOTHING
            """, nativeQuery = true)
    int insert(@Param("campaignId") UUID campaignId, @Param("total") long total,
               @Param("dailyLimit") long dailyLimit);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select budget from Budget budget where budget.campaignId = :campaignId")
    Optional<Budget> findForUpdate(@Param("campaignId") UUID campaignId);
}
