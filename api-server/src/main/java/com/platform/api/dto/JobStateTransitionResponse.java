package com.platform.api.dto;

import java.time.LocalDateTime;

public record JobStateTransitionResponse(
        Long id,
        String fromStatus,
        String toStatus,
        String reason,
        Long workerId,
        LocalDateTime transitionedAt
) {}
