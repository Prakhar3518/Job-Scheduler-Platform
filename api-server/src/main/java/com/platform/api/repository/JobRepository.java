package com.platform.api.repository;

import com.platform.common.entity.Job;
import com.platform.common.enums.JobStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JobRepository extends JpaRepository<Job, Long> {

    Optional<Job> findByIdAndQueueId(Long id, Long queueId);

    Optional<Job> findByQueueIdAndIdempotencyKey(Long queueId, String idempotencyKey);

    List<Job> findByBatchId(Long batchId);

    /**
     * Job Explorer's core query. All filters are optional (NULL-checked in
     * JPQL) so this single query backs the "no filters", "status only",
     * "type only", and "status + type" cases without four separate methods —
     * Spring Data JPA has no clean way to express "optional filter" via
     * derived query methods, so this is a hand-written JPQL query rather
     * than a Specification/Criteria API build, which would be overkill for
     * two filter dimensions.
     */
    @Query("SELECT j FROM Job j WHERE j.queue.id = :queueId " +
           "AND (:status IS NULL OR j.status = :status) " +
           "AND (:jobType IS NULL OR j.jobType = :jobType)")
    Page<Job> search(@Param("queueId") Long queueId,
                      @Param("status") JobStatus status,
                      @Param("jobType") String jobType,
                      Pageable pageable);

    @Query("SELECT j.status as status, COUNT(j) as count FROM Job j WHERE j.queue.id = :queueId GROUP BY j.status")
    List<StatusCount> countByStatusForQueue(@Param("queueId") Long queueId);

    interface StatusCount {
        JobStatus getStatus();
        long getCount();
    }
}
