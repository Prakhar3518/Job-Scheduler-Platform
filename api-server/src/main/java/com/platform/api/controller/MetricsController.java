package com.platform.api.controller;

import com.platform.api.dto.MetricPointResponse;
import com.platform.api.dto.WorkerUtilizationResponse;
import com.platform.api.repository.MetricRepository;
import com.platform.api.repository.WorkerRepository;
import com.platform.common.enums.WorkerStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/projects/{projectId}")
@RequiredArgsConstructor
@Tag(name = "Metrics", description = "Time-series queue metrics and live worker utilization")
@PreAuthorize("@orgAccess.isMember(#organizationId, authentication)")
public class MetricsController {

    private final MetricRepository metricRepository;
    private final WorkerRepository workerRepository;

    @GetMapping("/queues/{queueId}/metrics")
    @Operation(summary = "Time-series metrics for a queue: jobs/sec, avg duration, success/failure/retry rate, " +
            "one point per minute bucket")
    public List<MetricPointResponse> getQueueMetrics(
            @PathVariable Long organizationId, @PathVariable Long projectId, @PathVariable Long queueId,
            @RequestParam(defaultValue = "60") int lastMinutes) {
        LocalDateTime since = LocalDateTime.now().minusMinutes(lastMinutes);
        return metricRepository.findSince(queueId, since).stream()
                .map(MetricPointResponse::from)
                .toList();
    }

    @GetMapping("/workers/utilization")
    @Operation(summary = "Live worker pool utilization for this project (not historical — current snapshot)")
    public WorkerUtilizationResponse getWorkerUtilization(
            @PathVariable Long organizationId, @PathVariable Long projectId) {
        long busy = workerRepository.countByProjectIdAndStatus(projectId, WorkerStatus.BUSY);
        long idle = workerRepository.countByProjectIdAndStatus(projectId, WorkerStatus.IDLE);
        long offline = workerRepository.countByProjectIdAndStatus(projectId, WorkerStatus.OFFLINE);
        long total = busy + idle + offline;

        double utilization = (busy + idle) == 0 ? 0.0 : (double) busy / (busy + idle);
        return new WorkerUtilizationResponse(total, busy, idle, offline, utilization);
    }
}
