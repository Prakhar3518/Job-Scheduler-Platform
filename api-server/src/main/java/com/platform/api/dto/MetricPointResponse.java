package com.platform.api.dto;

import java.time.LocalDateTime;

public record MetricPointResponse(
        LocalDateTime bucketStart,
        int jobsCompleted,
        int jobsFailed,
        int jobsRetried,
        Integer avgDurationMs,
        double jobsPerSecond,     // jobsCompleted / 60 for a 1-minute bucket
        double successRate,       // completed / (completed + failed), 0 if no data
        double failureRate,
        double retryRate          // retried / (completed + failed), can exceed 1.0 for heavily-retried buckets
) {
    public static MetricPointResponse from(com.platform.common.entity.Metric m) {
        long finished = m.getJobsCompleted() + m.getJobsFailed();
        double success = finished == 0 ? 0.0 : (double) m.getJobsCompleted() / finished;
        double failure = finished == 0 ? 0.0 : (double) m.getJobsFailed() / finished;
        double retry = finished == 0 ? 0.0 : (double) m.getJobsRetried() / finished;
        return new MetricPointResponse(
                m.getBucketStart(), m.getJobsCompleted(), m.getJobsFailed(), m.getJobsRetried(),
                m.getAvgDurationMs(), m.getJobsCompleted() / 60.0, success, failure, retry);
    }
}
