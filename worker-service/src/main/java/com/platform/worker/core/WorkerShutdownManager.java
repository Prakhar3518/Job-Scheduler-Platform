package com.platform.worker.core;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Implements the "graceful shutdown" requirement concretely:
 *   1. Stop the poller from claiming new work (JobPoller.startDraining()).
 *   2. Ask the execution pool to shut down (no new tasks accepted, but
 *      already-submitted ones keep running).
 *   3. Wait up to `grace-period-seconds` for in-flight jobs to finish.
 *   4. If they don't finish in time, force-interrupt remaining threads —
 *      those jobs will be picked up by the reaper as abandoned once their
 *      heartbeat goes stale, which is the correct fallback: a job that
 *      can't finish within a generous grace period during a deliberate
 *      shutdown is treated the same as a crashed-worker scenario.
 *
 * Registered via @PreDestroy so this runs on normal Spring context shutdown
 * (SIGTERM from Docker/Kubernetes triggers this automatically) — no manual
 * signal handling needed.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WorkerShutdownManager {

    private final JobPoller jobPoller;
    private final ThreadPoolExecutor jobExecutionPool;

    @Value("${worker.shutdown.grace-period-seconds:30}")
    private int gracePeriodSeconds;

    @PreDestroy
    public void shutdown() {
        log.info("Graceful shutdown initiated — draining worker (grace period: {}s)", gracePeriodSeconds);
        jobPoller.startDraining();
        jobExecutionPool.shutdown();

        try {
            boolean finished = jobExecutionPool.awaitTermination(gracePeriodSeconds, TimeUnit.SECONDS);
            if (!finished) {
                log.warn("{} job(s) did not finish within the {}s grace period — forcing interrupt. " +
                        "These will be reclaimed by the reaper once their heartbeat goes stale.",
                        jobExecutionPool.getActiveCount(), gracePeriodSeconds);
                jobExecutionPool.shutdownNow();
            } else {
                log.info("All in-flight jobs completed cleanly during shutdown");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            jobExecutionPool.shutdownNow();
        }
    }
}
