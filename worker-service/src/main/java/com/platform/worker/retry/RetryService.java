package com.platform.worker.retry;

import com.platform.common.entity.DeadLetterQueueEntry;
import com.platform.common.entity.Job;
import com.platform.common.entity.RetryHistory;
import com.platform.common.entity.RetryPolicy;
import com.platform.common.enums.JobStatus;
import com.platform.worker.core.WorkerJobStateMachine;
import com.platform.worker.repository.DeadLetterQueueRepository;
import com.platform.worker.repository.RetryHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class RetryService {

    private final RetryHistoryRepository retryHistoryRepository;
    private final DeadLetterQueueRepository deadLetterQueueRepository;
    private final RetryDelayCalculator delayCalculator;
    private final WorkerJobStateMachine stateMachine;

    private static final RetryPolicy FALLBACK_POLICY = RetryPolicy.builder()
            .name("fallback-default")
            .strategy(com.platform.common.enums.RetryStrategy.EXPONENTIAL)
            .baseDelaySeconds(5)
            .maxDelaySeconds(3600)
            .multiplier(new java.math.BigDecimal("2.00"))
            .maxRetries(3)
            .build();

    /**
     * Called after a job execution attempt fails. Decides retry vs DLQ based
     * on retryCount vs maxRetries, and either schedules the next attempt or
     * moves the job to the dead letter queue — never both, and never neither
     * (a failed job always ends up in exactly one of those two states,
     * enforced by this method being the single call site for post-failure
     * handling in JobExecutor).
     */
    @Transactional
    public void handleFailure(Job job, String errorMessage) {
        // Must land on FAILED first — RUNNING can only transition to
        // COMPLETED or FAILED per JobStatus's legal-transition map; it
        // cannot go directly to RETRY or DEAD_LETTER. tryTransition() fails
        // closed (returns false rather than throwing), so skipping this
        // step would silently no-op every failure instead of retrying.
        boolean reachedFailed = stateMachine.tryTransition(job, JobStatus.FAILED, errorMessage, job.getClaimedByWorker());
        if (!reachedFailed) {
            log.warn("Job {} failure handling skipped — illegal transition to FAILED from {}, " +
                    "likely already handled by another process", job.getId(), job.getStatus());
            return;
        }

        job.setRetryCount(job.getRetryCount() + 1);
        RetryPolicy policy = job.getRetryPolicy() != null ? job.getRetryPolicy() : FALLBACK_POLICY;

        boolean willRetry = job.getRetryCount() <= job.getMaxRetries();
        JobStatus target = willRetry ? JobStatus.RETRY : JobStatus.DEAD_LETTER;

        stateMachine.tryTransition(job, target, errorMessage, job.getClaimedByWorker());

        if (willRetry) {
            int delaySeconds = delayCalculator.calculateDelaySeconds(policy, job.getRetryCount());
            job.setNextRunAt(LocalDateTime.now().plusSeconds(delaySeconds));
            job.setClaimedByWorker(null);
            job.setClaimedAt(null);

            retryHistoryRepository.save(RetryHistory.builder()
                    .job(job)
                    .attemptNumber(job.getRetryCount())
                    .failureReason(truncate(errorMessage, 1000))
                    .delayAppliedSeconds(delaySeconds)
                    .build());

            // Immediately flip back to QUEUED so the claim query can pick it
            // up once next_run_at elapses — RETRY is a transient audit-trail
            // state, not where the job actually sits waiting. Both
            // transitions are recorded (RUNNING->RETRY, RETRY->QUEUED) rather
            // than skipping straight to QUEUED, preserving the fact that a
            // failure occurred in the audit trail rather than looking
            // identical to a fresh submission.
            stateMachine.tryTransition(job, JobStatus.QUEUED, "Re-queued for retry attempt " + job.getRetryCount(), null);
        } else {
            moveToDeadLetter(job, errorMessage);
        }
    }

    private void moveToDeadLetter(Job job, String errorMessage) {
        deadLetterQueueRepository.save(DeadLetterQueueEntry.builder()
                .job(job)
                .queue(job.getQueue())
                .finalError(truncate(errorMessage, 2000))
                .totalAttempts(job.getRetryCount())
                .build());
        log.warn("Job {} moved to dead letter queue after {} attempts", job.getId(), job.getRetryCount());
    }

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
