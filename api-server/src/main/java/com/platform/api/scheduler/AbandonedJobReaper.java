package com.platform.api.scheduler;

import com.platform.api.repository.JobRepository;
import com.platform.api.service.JobStateMachine;
import com.platform.common.entity.Job;
import com.platform.common.enums.JobStatus;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Runs on api-server so job recovery still happens if every worker-service
 * process is down or crash-looping. Recovers two failure modes:
 *
 * 1. Stuck CLAIMED: a worker claimed a job but crashed before transitioning
 *    it to RUNNING. Detected via the job's own updated_at (set at claim
 *    time) against a stale threshold. CLAIMED -> QUEUED is a legal
 *    transition directly, per JobStatus's transition map.
 *
 * 2. Stuck RUNNING: a worker died mid-execution. RUNNING cannot transition
 *    directly to QUEUED — the state machine only allows RUNNING -> COMPLETED
 *    or RUNNING -> FAILED. Recovery mirrors RetryService's failure handling:
 *    RUNNING -> FAILED -> RETRY -> QUEUED, three legal hops. retryCount is
 *    not incremented for this path (see reclaimStaleRunning) — a worker
 *    crash is an infrastructure failure, not the job's own logic failing,
 *    so it shouldn't consume a retry attempt.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AbandonedJobReaper {

    private final JobRepository jobRepository;
    private final JobStateMachine jobStateMachine;
    private final EntityManager entityManager;

    @Value("${app.reaper.stale-heartbeat-threshold-seconds:60}")
    private int staleThresholdSeconds;

    @Scheduled(fixedDelayString = "${app.reaper.scan-interval-ms:15000}")
    @Transactional
    public void reclaimAbandonedJobs() {
        LocalDateTime staleBefore = LocalDateTime.now().minusSeconds(staleThresholdSeconds);

        for (Long jobId : findStaleIds(JobStatus.CLAIMED, staleBefore)) {
            reclaimStaleClaimed(jobId);
        }
        for (Long jobId : findStaleIds(JobStatus.RUNNING, staleBefore)) {
            reclaimStaleRunning(jobId);
        }
    }

    private void reclaimStaleClaimed(Long jobId) {
        Job job = jobRepository.findById(jobId).orElse(null);
        if (job == null) return;

        boolean requeued = jobStateMachine.tryTransition(job, JobStatus.QUEUED,
                "Reclaimed by reaper — stale CLAIMED (worker likely crashed before starting execution)", null);
        if (requeued) {
            resetForRequeue(job);
            log.warn("Reaper reclaimed abandoned job {} from CLAIMED", jobId);
        }
    }

    private void reclaimStaleRunning(Long jobId) {
        Job job = jobRepository.findById(jobId).orElse(null);
        if (job == null) return;

        String reason = "Reclaimed by reaper — stale RUNNING (worker likely crashed mid-execution, no update for "
                + staleThresholdSeconds + "s)";

        boolean reachedFailed = jobStateMachine.tryTransition(job, JobStatus.FAILED, reason, null);
        if (!reachedFailed) return; // lost the race — job legitimately completed/failed in the meantime

        boolean reachedRetry = jobStateMachine.tryTransition(job, JobStatus.RETRY, reason, null);
        if (!reachedRetry) return;

        boolean requeued = jobStateMachine.tryTransition(job, JobStatus.QUEUED, reason, null);
        if (requeued) {
            resetForRequeue(job);
            log.warn("Reaper reclaimed abandoned job {} from RUNNING (routed through FAILED->RETRY->QUEUED, " +
                    "retryCount NOT incremented — infrastructure failure, not a job logic failure)", jobId);
        }
    }

    private void resetForRequeue(Job job) {
        job.setClaimedByWorker(null);
        job.setClaimedAt(null);
        job.setNextRunAt(LocalDateTime.now());
    }

    @SuppressWarnings("unchecked")
    private List<Long> findStaleIds(JobStatus status, LocalDateTime staleBefore) {
        // Native query for the same reason as JobClaimRepository: this scan
        // runs frequently against idx_jobs_status_updated and we only need
        // ids, not full entity graphs, for jobs we may not even end up
        // touching (some will lose the race to a legitimate completion).
        return entityManager.createNativeQuery(
                "SELECT id FROM jobs WHERE status = :status AND updated_at < :staleBefore")
                .setParameter("status", status.name())
                .setParameter("staleBefore", staleBefore)
                .getResultList();
    }
}
