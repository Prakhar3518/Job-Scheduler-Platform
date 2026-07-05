package com.platform.api.controller;

import com.platform.api.dto.DeadLetterEntryResponse;
import com.platform.api.dto.PageResponse;
import com.platform.api.service.DeadLetterQueueService;
import com.platform.api.util.PageableUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/projects/{projectId}/queues/{queueId}/dlq")
@RequiredArgsConstructor
@Tag(name = "Dead Letter Queue", description = "Inspect, retry, delete, and export dead-lettered jobs")
@PreAuthorize("@orgAccess.isMember(#organizationId, authentication)")
public class DeadLetterQueueController {

    private final DeadLetterQueueService dlqService;

    @GetMapping
    @Operation(summary = "List unresolved DLQ entries for this queue")
    public ResponseEntity<PageResponse<DeadLetterEntryResponse>> list(
            @PathVariable Long organizationId, @PathVariable Long projectId, @PathVariable Long queueId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageableUtils.buildDefault(page, size);
        return ResponseEntity.ok(dlqService.list(queueId, pageable));
    }

    @GetMapping("/{entryId}")
    @Operation(summary = "Inspect a single DLQ entry in full detail")
    public ResponseEntity<DeadLetterEntryResponse> inspect(
            @PathVariable Long organizationId, @PathVariable Long projectId,
            @PathVariable Long queueId, @PathVariable Long entryId) {
        return ResponseEntity.ok(dlqService.inspect(entryId));
    }

    @PostMapping("/{entryId}/retry")
    @Operation(summary = "Requeue the dead-lettered job for another attempt (resets retryCount to 0)")
    public ResponseEntity<Void> retry(
            @PathVariable Long organizationId, @PathVariable Long projectId,
            @PathVariable Long queueId, @PathVariable Long entryId) {
        dlqService.retry(entryId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{entryId}")
    @Operation(summary = "Acknowledge and dismiss a DLQ entry (does not delete the underlying audit trail)")
    public ResponseEntity<Void> delete(
            @PathVariable Long organizationId, @PathVariable Long projectId,
            @PathVariable Long queueId, @PathVariable Long entryId) {
        dlqService.delete(entryId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @Operation(summary = "Export all unresolved DLQ entries for this queue as CSV")
    public ResponseEntity<String> export(
            @PathVariable Long organizationId, @PathVariable Long projectId, @PathVariable Long queueId) {
        String csv = dlqService.exportAsCsv(queueId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"dlq-export-" + queueId + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }
}
