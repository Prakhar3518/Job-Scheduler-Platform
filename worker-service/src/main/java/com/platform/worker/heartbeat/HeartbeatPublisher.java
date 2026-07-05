package com.platform.worker.heartbeat;

import com.platform.common.entity.WorkerHeartbeat;
import com.platform.worker.core.WorkerIdentity;
import com.platform.worker.repository.WorkerHeartbeatRepository;
import com.platform.worker.repository.WorkerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.math.BigDecimal;

/**
 * Writes one heartbeat row per tick for this worker process — NOT one per
 * in-flight job. schema.sql's worker_heartbeats.job_id is nullable
 * specifically to support this: a heartbeat says "this worker process is
 * alive", optionally noting which job it happened to be working on at that
 * moment for debugging, but liveness itself is a worker-level fact, not a
 * per-job one (see AbandonedJobReaper in api-server, which reasons about
 * jobs whose CLAIMING worker has gone quiet, via the worker's heartbeat
 * timestamps, not a job-specific heartbeat).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class HeartbeatPublisher {

    private final WorkerHeartbeatRepository heartbeatRepository;
    private final WorkerRepository workerRepository;
    private final WorkerIdentity workerIdentity;

    private static final OperatingSystemMXBean OS_BEAN = ManagementFactory.getOperatingSystemMXBean();

    @Scheduled(fixedDelayString = "${worker.heartbeat.interval-ms:10000}")
    @Transactional
    public void publish() {
        Long workerId = workerIdentity.getWorkerId();
        if (workerId == null) return;

        workerRepository.findById(workerId).ifPresent(worker -> {
            heartbeatRepository.save(WorkerHeartbeat.builder()
                    .worker(worker)
                    .cpuLoad(currentCpuLoad())
                    .memoryMb(currentMemoryMb())
                    .build());
        });
    }

    private BigDecimal currentCpuLoad() {
        double load = OS_BEAN.getSystemLoadAverage();
        return load >= 0 ? BigDecimal.valueOf(load).setScale(2, java.math.RoundingMode.HALF_UP) : null;
    }

    private Integer currentMemoryMb() {
        Runtime rt = Runtime.getRuntime();
        return (int) ((rt.totalMemory() - rt.freeMemory()) / (1024 * 1024));
    }
}
