package com.platform.api.dto;

import java.time.LocalDateTime;

public record DeadLetterEntryResponse(
        Long id,
        Long jobId,
        String jobType,
        Long queueId,
        String finalError,
        Integer totalAttempts,
        LocalDateTime movedAt,
        Boolean resolved,
        String resolvedAction,
        LocalDateTime resolvedAt,
        String aiFailureSummary
) {}
