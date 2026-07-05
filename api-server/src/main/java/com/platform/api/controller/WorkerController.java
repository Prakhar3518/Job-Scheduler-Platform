package com.platform.api.controller;

import com.platform.api.dto.PageResponse;
import com.platform.api.dto.WorkerResponse;
import com.platform.api.service.WorkerService;
import com.platform.api.util.PageableUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/projects/{projectId}/workers")
@RequiredArgsConstructor
@Tag(name = "Workers", description = "Worker status and heartbeat visibility")
@PreAuthorize("@orgAccess.isMember(#organizationId, authentication)")
public class WorkerController {

    private final WorkerService workerService;

    @GetMapping
    @Operation(summary = "List workers registered against this project, with their latest heartbeat timestamp")
    public PageResponse<WorkerResponse> list(
            @PathVariable Long organizationId, @PathVariable Long projectId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return workerService.list(projectId, PageableUtils.buildDefault(page, size));
    }
}
