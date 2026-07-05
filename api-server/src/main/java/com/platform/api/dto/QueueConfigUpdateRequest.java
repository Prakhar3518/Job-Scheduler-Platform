package com.platform.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Config-only update — pause/resume/enable/disable are separate endpoints
 * with their own pessimistic-lock semantics (see QueueService), not folded
 * into this DTO. Mixing "flip a boolean flag" operations with "edit
 * numeric config" operations into one PATCH would force every client to
 * always send the full object just to toggle pause, which is exactly the
 * kind of accidental-overwrite bug partial-update APIs are supposed to avoid.
 *
 * `version` is REQUIRED here and checked against the current row — this is
 * what turns Hibernate's @Version into an actual optimistic-lock contract
 * with the client: if the client's version is stale, the update is rejected
 * with a 409 rather than silently overwriting a concurrent admin's change.
 */
public record QueueConfigUpdateRequest(
        @NotNull @Min(1) @Max(1000) Integer maxConcurrency,
        Integer rateLimitPerSec,
        Long defaultRetryPolicyId,
        Short priority,
        @NotNull Integer version
) {}
