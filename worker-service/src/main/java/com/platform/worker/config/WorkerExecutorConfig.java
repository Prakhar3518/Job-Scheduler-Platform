package com.platform.worker.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The execution thread pool is completely separate from the polling loop's
 * scheduler thread (see JobPoller, which uses its own single-thread
 * scheduled executor). This separation is what makes "workers must run
 * multiple jobs concurrently" and "a slow job can't block polling" both
 * true at once: the poller's only job is to claim work and hand it off to
 * this pool; it never blocks waiting for a submitted job to finish.
 *
 * ThreadPoolExecutor is constructed directly rather than via
 * Executors.newFixedThreadPool(...) so the rejection policy is explicit:
 * CallerRunsPolicy means if the queue is full, the polling thread itself
 * executes the job inline, which naturally throttles claiming (the poller
 * can't claim more work while it's busy running a job) rather than either
 * silently dropping claimed jobs or growing the queue unboundedly.
 */
@Configuration
public class WorkerExecutorConfig {

    @Bean
    public ThreadPoolExecutor jobExecutionPool(
            @Value("${worker.execution-pool.core-size:4}") int coreSize,
            @Value("${worker.execution-pool.max-size:8}") int maxSize,
            @Value("${worker.execution-pool.queue-capacity:50}") int queueCapacity) {

        AtomicInteger threadCount = new AtomicInteger(1);
        ThreadFactory threadFactory = runnable -> {
            Thread t = new Thread(runnable, "job-executor-" + threadCount.getAndIncrement());
            // Must NOT be daemon — graceful shutdown needs to wait for
            // in-flight jobs; a daemon thread pool would let the JVM exit
            // mid-execution.
            t.setDaemon(false);
            return t;
        };

        return new ThreadPoolExecutor(
                coreSize,
                maxSize,
                60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(queueCapacity),
                threadFactory,
                new ThreadPoolExecutor.CallerRunsPolicy());
    }
}
