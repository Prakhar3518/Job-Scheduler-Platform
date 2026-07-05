package com.platform.api.dto;

public record QueueStatsResponse(
        Long queueId,
        long pending,      // QUEUED + SCHEDULED
        long running,      // CLAIMED + RUNNING
        long failed,       // FAILED + RETRY
        long completed,
        long deadLettered,
        long cancelled,
        long total
) {}
