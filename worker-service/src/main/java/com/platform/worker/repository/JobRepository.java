package com.platform.worker.repository;

import com.platform.common.entity.Job;
import com.platform.common.enums.JobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface JobRepository extends JpaRepository<Job, Long> {

    Optional<Job> findById(Long id);

    /** Reaper's scan — jobs stuck RUNNING with no recent heartbeat.
     *  Backed by idx_jobs_status_updated from schema.sql. */
    @Query("SELECT j FROM Job j WHERE j.status = :status AND j.updatedAt < :staleBefore")
    List<Job> findStale(@Param("status") JobStatus status, @Param("staleBefore") LocalDateTime staleBefore);
}
