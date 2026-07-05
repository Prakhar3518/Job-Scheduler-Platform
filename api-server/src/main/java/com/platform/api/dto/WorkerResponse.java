package com.platform.api.dto;

import java.time.LocalDateTime;

public record WorkerResponse(
        Long id,
        String workerName,
        Long queueId,
        Long projectId,
        String status,
        Integer concurrency,
        LocalDateTime startedAt,
        LocalDateTime stoppedAt,
        LocalDateTime lastHeartbeatAt
) {}
