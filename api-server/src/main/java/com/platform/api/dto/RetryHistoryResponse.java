package com.platform.api.dto;

import java.time.LocalDateTime;

public record RetryHistoryResponse(
        Long id,
        Integer attemptNumber,
        String failureReason,
        Integer delayAppliedSeconds,
        LocalDateTime retriedAt
) {}
