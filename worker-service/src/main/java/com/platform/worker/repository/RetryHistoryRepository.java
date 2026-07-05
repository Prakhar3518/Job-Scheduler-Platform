package com.platform.worker.repository;

import com.platform.common.entity.RetryHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RetryHistoryRepository extends JpaRepository<RetryHistory, Long> {
    @Query("SELECT COALESCE(MAX(r.attemptNumber), 0) FROM RetryHistory r WHERE r.job.id = :jobId")
    int findMaxAttemptNumber(@Param("jobId") Long jobId);
}
