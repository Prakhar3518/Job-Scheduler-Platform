package com.platform.api.dto;

import java.time.LocalDateTime;

public record ExecutionLogResponse(
        Long id,
        Long workerId,
        Integer attemptNumber,
        String status,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        Integer durationMs,
        String errorMessage,
        String stackTrace
) {}
