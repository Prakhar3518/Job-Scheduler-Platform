package com.platform.api.dto;

import com.platform.common.enums.JobKind;
import jakarta.validation.constraints.*;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Single unified request shape for all five job kinds, discriminated by
 * `jobKind`. An alternative design would be five separate DTOs/endpoints
 * (POST /jobs/immediate, /jobs/delayed, etc.) — rejected because the actual
 * difference between kinds is just "how is next_run_at computed", which is
 * a few lines of branching in the service, not enough divergence to justify
 * five parallel controller methods and five OpenAPI schemas that clients
 * would need to switch on anyway.
 *
 * Validation of which fields are REQUIRED per jobKind happens in
 * JobService.validateKindSpecificFields, not via Bean Validation groups —
 * cross-field conditional validation like "delaySeconds required only if
 * jobKind=DELAYED" is awkward to express cleanly with annotations and reads
 * far more clearly as an explicit switch statement.
 */
public record JobCreateRequest(
        @NotBlank @Size(max = 150) String jobType,
        @NotNull Map<String, Object> payload,
        Map<String, Object> metadata,

        @NotNull JobKind jobKind,

        // DELAYED
        @Min(1) Long delaySeconds,

        // SCHEDULED (one-off future timestamp) and RECURRING (first fire time)
        LocalDateTime scheduledAt,

        // RECURRING only — standard 6-field Spring CronExpression syntax
        // (sec min hour day month weekday), e.g. "0 0 * * * *" for hourly.
        String cronExpression,

        // BATCH only — additional payloads sharing this submission's batch_id.
        // The first job is built from `payload` above; these are the rest.
        java.util.List<Map<String, Object>> additionalBatchPayloads,

        // Workflow dependency. If set, this job will not be
        // claimable until the referenced job reaches COMPLETED (enforced in
        // JobClaimRepository's claim query, not here — this field just
        // records the intent).
        Long dependsOnJobId,

        String idempotencyKey,

        Short priority,
        @Min(1) Integer timeoutSeconds,
        Long retryPolicyId,
        @Min(0) @Max(20) Integer maxRetries
) {}
