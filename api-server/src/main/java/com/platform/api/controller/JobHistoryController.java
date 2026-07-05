package com.platform.api.controller;

import com.platform.api.dto.*;
import com.platform.api.service.JobHistoryService;
import com.platform.api.util.PageableUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/projects/{projectId}/queues/{queueId}/jobs/{jobId}")
@RequiredArgsConstructor
@Tag(name = "Job History", description = "State transitions, retry history, and execution logs for a single job")
@PreAuthorize("@orgAccess.isMember(#organizationId, authentication)")
public class JobHistoryController {

    private final JobHistoryService historyService;

    @GetMapping("/transitions")
    @Operation(summary = "Full audit trail of status changes for this job")
    public ResponseEntity<PageResponse<JobStateTransitionResponse>> transitions(
            @PathVariable Long organizationId, @PathVariable Long projectId,
            @PathVariable Long queueId, @PathVariable Long jobId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(historyService.getTransitions(jobId, PageableUtils.buildDefault(page, size)));
    }

    @GetMapping("/retry-history")
    @Operation(summary = "Retry attempts for this job, most recent first")
    public ResponseEntity<PageResponse<RetryHistoryResponse>> retryHistory(
            @PathVariable Long organizationId, @PathVariable Long projectId,
            @PathVariable Long queueId, @PathVariable Long jobId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(historyService.getRetryHistory(jobId, PageableUtils.buildDefault(page, size)));
    }

    @GetMapping("/execution-logs")
    @Operation(summary = "Execution attempt logs for this job, including stack traces on failure")
    public ResponseEntity<PageResponse<ExecutionLogResponse>> executionLogs(
            @PathVariable Long organizationId, @PathVariable Long projectId,
            @PathVariable Long queueId, @PathVariable Long jobId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(historyService.getExecutionLogs(jobId, PageableUtils.buildDefault(page, size)));
    }
}
