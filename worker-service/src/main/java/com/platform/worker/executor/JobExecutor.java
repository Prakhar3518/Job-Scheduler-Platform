package com.platform.worker.executor;

import com.platform.common.entity.Job;
import com.platform.common.entity.Worker;
import com.platform.worker.handler.JobHandler;
import com.platform.worker.handler.JobHandlerRegistry;
import com.platform.worker.repository.JobRepository;
import com.platform.worker.repository.WorkerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Orchestrates a single claimed job's execution. All actual DB-mutating
 * steps are delegated to JobExecutionTransactionalOps (a separate bean —
 * see its javadoc for why: Spring's @Transactional is silently ignored on
 * self-invoked methods within the same class, so those steps could not
 * live here as plain package-private methods without that guarantee
 * quietly disappearing).
 *
 * Timeout enforcement caveat: Future.get(timeout) will make this calling
 * thread stop waiting, but Java fundamentally cannot force a running thread
 * to stop — a handler that ignores InterruptedException in a tight loop
 * will keep consuming a pool thread past the nominal timeout. The platform
 * treats the JOB as failed/timed-out at that point (correct from the
 * scheduling perspective) without claiming the underlying thread is
 * actually killed — that's a real Java limitation, not an oversight.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JobExecutor {

    private final JobRepository jobRepository;
    private final WorkerRepository workerRepository;
    private final JobHandlerRegistry handlerRegistry;
    private final JobExecutionTransactionalOps transactionalOps;
    private final ThreadPoolExecutor jobExecutionPool;

    public void execute(Long jobId, Long workerId) {
        Job job = jobRepository.findById(jobId).orElse(null);
        if (job == null) {
            log.error("Claimed job {} vanished before execution — skipping", jobId);
            return;
        }
        Worker worker = workerRepository.findById(workerId).orElse(null);

        if (!transactionalOps.transitionToRunning(job, worker)) {
            return; // already handled by another process (e.g. reaper reclaim race)
        }

        LocalDateTime startedAt = LocalDateTime.now();
        long startNanos = System.nanoTime();

        Optional<JobHandler> handlerLookup = handlerRegistry.find(job.getJobType());
        if (handlerLookup.isEmpty()) {
            transactionalOps.recordFailureAndLog(job, worker, startedAt, startNanos,
                    "No JobHandler registered for jobType '" + job.getJobType() + "'");
            return;
        }
        JobHandler handler = handlerLookup.get();

        Future<Void> future = jobExecutionPool.submit(() -> {
            handler.handle(job);
            return null;
        });

        try {
            future.get(job.getTimeoutSeconds(), TimeUnit.SECONDS);
            transactionalOps.recordSuccessAndLog(job, worker, startedAt, startNanos);
        } catch (TimeoutException e) {
            future.cancel(true); // best-effort interrupt — see class javadoc caveat
            transactionalOps.recordFailureAndLog(job, worker, startedAt, startNanos,
                    "Job exceeded timeout of " + job.getTimeoutSeconds() + "s");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            transactionalOps.recordFailureAndLog(job, worker, startedAt, startNanos, stackTraceOf(cause));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            transactionalOps.recordFailureAndLog(job, worker, startedAt, startNanos, "Execution interrupted (worker shutting down)");
        }
    }

    private String stackTraceOf(Throwable t) {
        java.io.StringWriter sw = new java.io.StringWriter();
        t.printStackTrace(new java.io.PrintWriter(sw));
        return sw.toString();
    }
}
