package com.platform.api.repository;

import com.platform.common.entity.Metric;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MetricRepository extends JpaRepository<Metric, Long> {

    Optional<Metric> findByQueueIdAndBucketStart(Long queueId, LocalDateTime bucketStart);

    @Query("SELECT m FROM Metric m WHERE m.queue.id = :queueId AND m.bucketStart >= :since ORDER BY m.bucketStart ASC")
    List<Metric> findSince(@Param("queueId") Long queueId, @Param("since") LocalDateTime since);
}
