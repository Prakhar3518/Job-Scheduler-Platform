package com.platform.api.repository;

import com.platform.common.entity.ExecutionLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Metrics-specific view onto execution_logs, kept separate from
 * worker-service's own ExecutionLogRepository (which only needs a save
 * path) since api-server's needs here are purely read/aggregate.
 */
public interface MetricsSourceRepository extends JpaRepository<ExecutionLog, Long> {

    @Query("SELECT l.job.queue.id as queueId, " +
           "SUM(CASE WHEN l.status = 'SUCCESS' THEN 1 ELSE 0 END) as completed, " +
           "SUM(CASE WHEN l.status = 'FAILURE' THEN 1 ELSE 0 END) as failed, " +
           "AVG(l.durationMs) as avgDurationMs " +
           "FROM ExecutionLog l WHERE l.startedAt >= :bucketStart AND l.startedAt < :bucketEnd " +
           "GROUP BY l.job.queue.id")
    List<QueueBucketAggregate> aggregateByQueue(@Param("bucketStart") LocalDateTime bucketStart,
                                                  @Param("bucketEnd") LocalDateTime bucketEnd);

    interface QueueBucketAggregate {
        Long getQueueId();
        Long getCompleted();
        Long getFailed();
        Double getAvgDurationMs();
    }
}
