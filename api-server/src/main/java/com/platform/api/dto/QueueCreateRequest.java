package com.platform.api.dto;

import jakarta.validation.constraints.*;

public record QueueCreateRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 500) String description,

        @Min(1) @Max(1000) Integer maxConcurrency,

        // Null = unlimited. Explicitly nullable rather than defaulting to 0,
        // since 0 would ambiguously read as "paused via rate limit" instead
        // of "no rate limit configured".
        @Min(1) Integer rateLimitPerSec,

        Long defaultRetryPolicyId,

        Short priority
) {}
