package com.platform.api.controller;

import com.platform.api.dto.*;
import com.platform.api.service.QueueService;
import com.platform.api.util.PageableUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

/**
 * Action endpoints (pause/resume/enable/disable) are modeled as their own
 * POST routes rather than folded into a generic PATCH /queues/{id} with a
 * status field — this is a deliberate REST design choice. A PATCH that
 * accepts {"isPaused": true} invites clients to also sneak in unrelated
 * field changes in the same request, and it's harder to apply distinct
 * authorization or audit-logging rules to "changed the concurrency limit"
 * vs "paused the queue" if they're the same endpoint. Distinct action
 * endpoints keep each operation's intent, locking strategy, and audit trail
 * unambiguous.
 */
@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/projects/{projectId}/queues")
@RequiredArgsConstructor
@Tag(name = "Queues", description = "Queue configuration, lifecycle, and statistics")
@PreAuthorize("@orgAccess.isMember(#organizationId, authentication)")
public class QueueController {

    private static final Set<String> SORTABLE_FIELDS = Set.of("name", "priority", "createdAt");

    private final QueueService queueService;

    @PostMapping
    @Operation(summary = "Create a queue in this project")
    public ResponseEntity<QueueResponse> create(
            @PathVariable Long organizationId, @PathVariable Long projectId,
            @Valid @RequestBody QueueCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(queueService.create(organizationId, projectId, request));
    }

    @GetMapping("/{queueId}")
    @Operation(summary = "Get a queue by id")
    public ResponseEntity<QueueResponse> getById(
            @PathVariable Long organizationId, @PathVariable Long projectId, @PathVariable Long queueId) {
        return ResponseEntity.ok(queueService.getById(projectId, queueId));
    }

    @GetMapping
    @Operation(summary = "List queues in this project (paginated, sortable)")
    public ResponseEntity<PageResponse<QueueResponse>> list(
            @PathVariable Long organizationId, @PathVariable Long projectId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        Pageable pageable = PageableUtils.build(page, size, sortBy, direction, SORTABLE_FIELDS, "priority");
        return ResponseEntity.ok(queueService.list(projectId, pageable));
    }

    @PatchMapping("/{queueId}/config")
    @Operation(summary = "Update queue configuration (concurrency, rate limit, priority, retry policy) — requires current `version` for optimistic-lock safety")
    public ResponseEntity<QueueResponse> updateConfig(
            @PathVariable Long organizationId, @PathVariable Long projectId, @PathVariable Long queueId,
            @Valid @RequestBody QueueConfigUpdateRequest request) {
        return ResponseEntity.ok(queueService.updateConfig(projectId, queueId, request));
    }

    @PostMapping("/{queueId}/pause")
    @Operation(summary = "Pause the queue — workers stop claiming new jobs from it, in-flight jobs continue")
    public ResponseEntity<QueueResponse> pause(
            @PathVariable Long organizationId, @PathVariable Long projectId, @PathVariable Long queueId) {
        return ResponseEntity.ok(queueService.setPaused(projectId, queueId, true));
    }

    @PostMapping("/{queueId}/resume")
    @Operation(summary = "Resume a paused queue")
    public ResponseEntity<QueueResponse> resume(
            @PathVariable Long organizationId, @PathVariable Long projectId, @PathVariable Long queueId) {
        return ResponseEntity.ok(queueService.setPaused(projectId, queueId, false));
    }

    @PostMapping("/{queueId}/enable")
    @Operation(summary = "Enable a disabled queue")
    public ResponseEntity<QueueResponse> enable(
            @PathVariable Long organizationId, @PathVariable Long projectId, @PathVariable Long queueId) {
        return ResponseEntity.ok(queueService.setEnabled(projectId, queueId, true));
    }

    @PostMapping("/{queueId}/disable")
    @Operation(summary = "Disable a queue — distinct from pause: disabled queues also reject new job submissions, not just claiming")
    public ResponseEntity<QueueResponse> disable(
            @PathVariable Long organizationId, @PathVariable Long projectId, @PathVariable Long queueId) {
        return ResponseEntity.ok(queueService.setEnabled(projectId, queueId, false));
    }

    @GetMapping("/{queueId}/stats")
    @Operation(summary = "Get job-count statistics for this queue (pending/running/failed/completed/DLQ)")
    public ResponseEntity<QueueStatsResponse> getStats(
            @PathVariable Long organizationId, @PathVariable Long projectId, @PathVariable Long queueId) {
        return ResponseEntity.ok(queueService.getStats(projectId, queueId));
    }

    @DeleteMapping("/{queueId}")
    @PreAuthorize("@orgAccess.isMember(#organizationId, authentication) " +
                  "and @orgAccess.isOrgAdmin(#organizationId, authentication)")
    @Operation(summary = "Delete a queue and all its jobs — irreversible (ORG_ADMIN only)")
    public ResponseEntity<Void> delete(
            @PathVariable Long organizationId, @PathVariable Long projectId, @PathVariable Long queueId) {
        queueService.delete(projectId, queueId);
        return ResponseEntity.noContent().build();
    }
}
