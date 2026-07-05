package com.platform.worker.executor;

import com.platform.common.entity.ExecutionLog;
import com.platform.common.entity.Job;
import com.platform.common.entity.Worker;
import com.platform.common.enums.ExecutionStatus;
import com.platform.common.enums.JobStatus;
import com.platform.worker.core.WorkerJobStateMachine;
import com.platform.worker.repository.ExecutionLogRepository;
import com.platform.worker.retry.RetryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Deliberately a separate Spring bean from JobExecutor, not package-private
 * methods on it. Spring's @Transactional works via a dynamic proxy wrapping
 * the bean; a call from one method to another WITHIN the same class (self-
 * invocation) goes directly through `this`, bypassing the proxy entirely —
 * so @Transactional on those methods would silently do nothing. This is one
 * of the most common real-world Spring correctness bugs, and splitting the
 * transactional steps into their own injected bean (so JobExecutor calls
 * `this.transactionalOps.recordSuccessAndLog(...)` through a real proxy) is
 * the standard fix.
 */
@Component
@RequiredArgsConstructor
public class JobExecutionTransactionalOps {

    private final WorkerJobStateMachine stateMachine;
    private final ExecutionLogRepository executionLogRepository;
    private final RetryService retryService;

    @Transactional
    public boolean transitionToRunning(Job job, Worker worker) {
        return stateMachine.tryTransition(job, JobStatus.RUNNING, "Execution started", worker);
    }

    @Transactional
    public void recordSuccessAndLog(Job job, Worker worker, LocalDateTime startedAt, long startNanos) {
        stateMachine.tryTransition(job, JobStatus.COMPLETED, "Execution succeeded", worker);
        job.setCompletedAt(LocalDateTime.now());

        int durationMs = (int) Duration.ofNanos(System.nanoTime() - startNanos).toMillis();
        executionLogRepository.save(ExecutionLog.builder()
                .job(job).worker(worker)
                .attemptNumber(job.getRetryCount() + 1)
                .status(ExecutionStatus.SUCCESS)
                .startedAt(startedAt).finishedAt(LocalDateTime.now())
                .durationMs(durationMs)
                .build());
    }

    @Transactional
    public void recordFailureAndLog(Job job, Worker worker, LocalDateTime startedAt, long startNanos, String error) {
        int durationMs = (int) Duration.ofNanos(System.nanoTime() - startNanos).toMillis();
        executionLogRepository.save(ExecutionLog.builder()
                .job(job).worker(worker)
                .attemptNumber(job.getRetryCount() + 1)
                .status(ExecutionStatus.FAILURE)
                .startedAt(startedAt).finishedAt(LocalDateTime.now())
                .durationMs(durationMs)
                .errorMessage(truncate(error, 2000))
                .stackTrace(error)
                .build());

        retryService.handleFailure(job, error);
    }

    private String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
