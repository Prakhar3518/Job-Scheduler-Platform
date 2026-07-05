package com.platform.worker.core;

import com.platform.worker.executor.JobExecutor;
import com.platform.worker.repository.JobClaimRepository;
import com.platform.worker.repository.QueueRepository;
import com.platform.worker.repository.WorkerRepository;
import com.platform.common.entity.Queue;
import com.platform.common.enums.WorkerStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Runs on Spring's @Scheduled task executor — a small pool separate from
 * BOTH the job-execution pool (WorkerExecutorConfig) and any web-request
 * threads (there are none here, this process has no web stack). Each tick:
 *
 *   1. Ask which queues are active for this worker's target project.
 *   2. For each, atomically claim up to `claim-batch-size` jobs (SKIP LOCKED).
 *   3. Submit each claimed job to the execution pool and move on immediately
 *      — this method never blocks waiting for a job to finish executing.
 *
 * The `draining` flag is what makes graceful shutdown correct: once set,
 * this method returns immediately without claiming new work, so in-flight
 * jobs can finish (bounded by the executor pool's shutdown grace period)
 * without the worker picking up MORE work mid-shutdown.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JobPoller {

    private final JobClaimRepository claimRepository;
    private final QueueRepository queueRepository;
    private final WorkerRepository workerRepository;
    private final WorkerIdentity workerIdentity;
    private final JobExecutor jobExecutor;
    private final ThreadPoolExecutor jobExecutionPool;

    @Value("${worker.target-project-id}")
    private Long targetProjectId;

    @Value("${worker.claim-batch-size:10}")
    private int claimBatchSize;

    private final AtomicBoolean draining = new AtomicBoolean(false);

    @Scheduled(fixedDelayString = "${worker.poll-interval-ms:1000}")
    public void poll() {
        if (draining.get()) {
            return;
        }

        Long workerId = workerIdentity.getWorkerId();
        if (workerId == null) {
            return; // not yet registered (startup race) — next tick will catch it
        }

        // Back-pressure: don't claim more work than the execution pool could
        // even start soon. Without this check, a fast poller against a slow
        // execution pool would claim jobs far ahead of the pool's capacity —
        // those jobs would sit CLAIMED (not RUNNING) for a long time, which
        // looks identical to a stuck/abandoned claim to the reaper and could
        // trigger a false-positive reclaim.
        int availableCapacity = jobExecutionPool.getMaximumPoolSize()
                - jobExecutionPool.getActiveCount()
                - jobExecutionPool.getQueue().size();
        if (availableCapacity <= 0) {
            return;
        }

        List<Queue> activeQueues = queueRepository.findActiveQueuesForProject(targetProjectId);
        for (Queue queue : activeQueues) {
            if (draining.get()) return;

            int batchSize = Math.min(claimBatchSize, availableCapacity);
            List<Long> claimedJobIds = claimRepository.claimNextBatch(
                    queue.getId(), batchSize, queue.getRateLimitPerSec(), workerId);

            if (!claimedJobIds.isEmpty()) {
                log.debug("Worker {} claimed {} job(s) from queue '{}'", workerId, claimedJobIds.size(), queue.getName());
                updateWorkerStatus(workerId, WorkerStatus.BUSY);
                for (Long jobId : claimedJobIds) {
                    jobExecutionPool.submit(() -> jobExecutor.execute(jobId, workerId));
                }
                availableCapacity -= claimedJobIds.size();
                if (availableCapacity <= 0) return;
            }
        }
    }

    /** Called by WorkerShutdownManager at the start of graceful shutdown. */
    public void startDraining() {
        draining.set(true);
        log.info("Worker entering DRAINING state — will stop claiming new jobs");
    }

    private void updateWorkerStatus(Long workerId, WorkerStatus status) {
        workerRepository.findById(workerId).ifPresent(w -> {
            w.setStatus(status);
            workerRepository.save(w);
        });
    }
}
