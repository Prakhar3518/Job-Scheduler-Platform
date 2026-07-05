package com.platform.api.dto;

import com.platform.common.enums.JobKind;
import com.platform.common.enums.JobStatus;

import java.time.LocalDateTime;
import java.util.Map;

public record JobResponse(
        Long id,
        Long queueId,
        String jobType,
        Map<String, Object> payload,
        Map<String, Object> metadata,
        String idempotencyKey,
        Short priority,
        JobStatus status,
        JobKind jobKind,
        LocalDateTime nextRunAt,
        Integer timeoutSeconds,
        Long retryPolicyId,
        Integer maxRetries,
        Integer retryCount,
        Long batchId,
        Long dependsOnJobId,
        Long claimedByWorkerId,
        LocalDateTime claimedAt,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
