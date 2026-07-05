package com.platform.api.repository;

import com.platform.common.entity.ScheduledJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface ScheduledJobRepository extends JpaRepository<ScheduledJob, Long> {

    /**
     * The dispatcher's core scan, backed by idx_scheduled_jobs_due from
     * schema.sql. Uses a plain SELECT, not SKIP LOCKED — that pattern is
     * for the worker-service claim query, where many worker processes
     * contend for the same rows at high frequency. Multiple api-server
     * replicas calling this concurrently is handled by ScheduledJobDispatcher
     * acquiring a named lock before dispatching, not by anything in this query.
     */
    @Query("SELECT s FROM ScheduledJob s WHERE s.isEnabled = true AND s.nextFireAt <= :now")
    List<ScheduledJob> findDue(LocalDateTime now);
}
