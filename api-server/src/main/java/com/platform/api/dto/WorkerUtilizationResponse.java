package com.platform.api.dto;

public record WorkerUtilizationResponse(
        long totalWorkers,
        long busyWorkers,
        long idleWorkers,
        long offlineWorkers,
        double utilizationPercent // busy / (busy + idle), excludes offline from the denominator
) {}
