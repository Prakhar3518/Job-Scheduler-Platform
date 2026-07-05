package com.platform.api.repository;

import com.platform.common.entity.RetryHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface RetryHistoryRepository extends JpaRepository<RetryHistory, Long> {
    Page<RetryHistory> findByJobIdOrderByAttemptNumberDesc(Long jobId, Pageable pageable);

    @Query("SELECT r.job.queue.id as queueId, COUNT(r) as retryCount FROM RetryHistory r " +
           "WHERE r.retriedAt >= :bucketStart AND r.retriedAt < :bucketEnd GROUP BY r.job.queue.id")
    List<QueueRetryCount> countRetriesByQueue(@Param("bucketStart") LocalDateTime bucketStart,
                                                @Param("bucketEnd") LocalDateTime bucketEnd);

    interface QueueRetryCount {
        Long getQueueId();
        Long getRetryCount();
    }
}
