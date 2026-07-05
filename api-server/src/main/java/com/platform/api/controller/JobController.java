package com.platform.api.controller;

import com.platform.api.dto.*;
import com.platform.api.service.JobService;
import com.platform.api.util.PageableUtils;
import com.platform.common.enums.JobStatus;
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

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/projects/{projectId}/queues/{queueId}/jobs")
@RequiredArgsConstructor
@Tag(name = "Jobs", description = "Job submission (immediate/delayed/scheduled/recurring/batch), search, and cancellation")
@PreAuthorize("@orgAccess.isMember(#organizationId, authentication)")
public class JobController {

    private static final Set<String> SORTABLE_FIELDS = Set.of("priority", "nextRunAt", "createdAt", "status");

    private final JobService jobService;

    @PostMapping
    @Operation(summary = "Submit a job — jobKind determines required fields (see JobCreateRequest). " +
            "Returns JobResponse for IMMEDIATE/DELAYED/SCHEDULED, ScheduledJobResponse for RECURRING, " +
            "or a JobResponse[] for BATCH.")
    public ResponseEntity<Object> create(
            @PathVariable Long organizationId, @PathVariable Long projectId, @PathVariable Long queueId,
            @Valid @RequestBody JobCreateRequest request) {
        Object result = jobService.create(organizationId, projectId, queueId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @GetMapping("/{jobId}")
    @Operation(summary = "Get a job by id")
    public ResponseEntity<JobResponse> getById(
            @PathVariable Long organizationId, @PathVariable Long projectId,
            @PathVariable Long queueId, @PathVariable Long jobId) {
        return ResponseEntity.ok(jobService.getById(queueId, jobId));
    }

    @GetMapping
    @Operation(summary = "Job Explorer: search/filter/sort/paginate jobs in this queue")
    public ResponseEntity<PageResponse<JobResponse>> search(
            @PathVariable Long organizationId, @PathVariable Long projectId, @PathVariable Long queueId,
            @RequestParam(required = false) JobStatus status,
            @RequestParam(required = false) String jobType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        Pageable pageable = PageableUtils.build(page, size, sortBy, direction, SORTABLE_FIELDS, "createdAt");
        return ResponseEntity.ok(jobService.search(queueId, status, jobType, pageable));
    }

    @PostMapping("/{jobId}/cancel")
    @Operation(summary = "Cancel a job — only legal while QUEUED or SCHEDULED, not once it has started RUNNING")
    public ResponseEntity<JobResponse> cancel(
            @PathVariable Long organizationId, @PathVariable Long projectId,
            @PathVariable Long queueId, @PathVariable Long jobId) {
        return ResponseEntity.ok(jobService.cancel(queueId, jobId));
    }
}
