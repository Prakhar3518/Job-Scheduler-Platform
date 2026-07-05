package com.platform.api.dto;

import java.time.LocalDateTime;

public record QueueResponse(
        Long id,
        Long projectId,
        String name,
        String description,
        Integer maxConcurrency,
        Integer rateLimitPerSec,
        Long defaultRetryPolicyId,
        Short priority,
        Boolean isPaused,
        Boolean isEnabled,
        Integer version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
