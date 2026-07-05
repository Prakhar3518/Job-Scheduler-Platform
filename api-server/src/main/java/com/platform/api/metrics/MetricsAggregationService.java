package com.platform.api.metrics;

import com.platform.api.concurrency.DistributedLock;
import com.platform.api.repository.MetricRepository;
import com.platform.api.repository.MetricsSourceRepository;
import com.platform.api.repository.QueueRepository;
import com.platform.api.repository.RetryHistoryRepository;
import com.platform.common.entity.Metric;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;

/**
 * Runs once per minute, aggregating the previous minute's execution logs
 * and retries into per-queue Metric rows. Uses the same distributed lock
 * as ScheduledJobDispatcher: without it, horizontally scaled api-server
 * replicas would each aggregate the same bucket independently. The
 * aggregation itself is idempotent (update-in-place per queue and bucket),
 * so a duplicate run wouldn't corrupt data, but it would waste database
 * work on every tick with no benefit — the lock keeps this both correct
 * and efficient under horizontal scaling.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class MetricsAggregationService {

    private static final String LOCK_NAME = "metrics-aggregation";

    private final MetricsSourceRepository metricsSourceRepository;
    private final RetryHistoryRepository retryHistoryRepository;
    private final MetricRepository metricRepository;
    private final QueueRepository queueRepository;
    private final DistributedLock distributedLock;

    @Scheduled(cron = "0 * * * * *") // top of every minute
    public void aggregatePreviousMinute() {
        distributedLock.runIfLocked(LOCK_NAME, this::aggregatePreviousMinuteLocked);
    }

    private void aggregatePreviousMinuteLocked() {
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime bucketStart = now.minusMinutes(1);
        LocalDateTime bucketEnd = now;

        Map<Long, MetricsSourceRepository.QueueBucketAggregate> executionAggregates = new HashMap<>();
        metricsSourceRepository.aggregateByQueue(bucketStart, bucketEnd)
                .forEach(agg -> executionAggregates.put(agg.getQueueId(), agg));

        Map<Long, Long> retryCounts = new HashMap<>();
        retryHistoryRepository.countRetriesByQueue(bucketStart, bucketEnd)
                .forEach(rc -> retryCounts.put(rc.getQueueId(), rc.getRetryCount()));

        // Union of queue ids that had EITHER executions or retries this
        // bucket — a queue with only retries and no completions/failures
        // yet (still mid-retry-delay) still deserves a metrics row.
        var allQueueIds = new java.util.HashSet<Long>();
        allQueueIds.addAll(executionAggregates.keySet());
        allQueueIds.addAll(retryCounts.keySet());

        for (Long queueId : allQueueIds) {
            var exec = executionAggregates.get(queueId);
            long completed = exec != null ? exec.getCompleted() : 0;
            long failed = exec != null ? exec.getFailed() : 0;
            Integer avgDuration = exec != null && exec.getAvgDurationMs() != null
                    ? exec.getAvgDurationMs().intValue() : null;
            long retried = retryCounts.getOrDefault(queueId, 0L);

            Metric metric = metricRepository.findByQueueIdAndBucketStart(queueId, bucketStart)
                    .orElseGet(() -> Metric.builder()
                            .queue(queueRepository.getReferenceById(queueId))
                            .bucketStart(bucketStart)
                            .build());

            metric.setJobsCompleted((int) completed);
            metric.setJobsFailed((int) failed);
            metric.setJobsRetried((int) retried);
            metric.setAvgDurationMs(avgDuration);
            metricRepository.save(metric);
        }

        if (!allQueueIds.isEmpty()) {
            log.debug("Aggregated metrics for {} queue(s) for bucket {}", allQueueIds.size(), bucketStart);
        }
    }
}
