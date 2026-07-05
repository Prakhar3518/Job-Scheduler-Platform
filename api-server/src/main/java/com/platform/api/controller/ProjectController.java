package com.platform.api.controller;

import com.platform.api.dto.*;
import com.platform.api.security.UserPrincipal;
import com.platform.api.service.ProjectService;
import com.platform.api.util.PageableUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

/**
 * Every endpoint here is scoped under /organizations/{organizationId}/projects
 * — there is deliberately no bare /projects/{id} route anywhere in this API.
 * That's a tenant-isolation decision, not just a URL style choice: it means
 * "which organization does this project belong to" is always present in the
 * request itself for the @PreAuthorize check, rather than requiring an extra
 * lookup to discover it (and risking that lookup being forgotten on some
 * future endpoint).
 */
@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/projects")
@RequiredArgsConstructor
@Tag(name = "Projects", description = "Project management, scoped to an organization")
@PreAuthorize("@orgAccess.isMember(#organizationId, authentication)")
public class ProjectController {

    private static final Set<String> SORTABLE_FIELDS = Set.of("name", "createdAt", "updatedAt");

    private final ProjectService projectService;

    @PostMapping
    @Operation(summary = "Create a project in this organization")
    public ResponseEntity<ProjectResponse> create(
            @PathVariable Long organizationId,
            @Valid @RequestBody ProjectCreateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(projectService.create(organizationId, request, principal.getId()));
    }

    @GetMapping("/{projectId}")
    @Operation(summary = "Get a project by id")
    public ResponseEntity<ProjectResponse> getById(
            @PathVariable Long organizationId, @PathVariable Long projectId) {
        return ResponseEntity.ok(projectService.getById(organizationId, projectId));
    }

    @GetMapping
    @Operation(summary = "List projects in this organization (paginated, searchable, sortable)")
    public ResponseEntity<PageResponse<ProjectResponse>> list(
            @PathVariable Long organizationId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        Pageable pageable = PageableUtils.build(page, size, sortBy, direction, SORTABLE_FIELDS, "createdAt");
        return ResponseEntity.ok(projectService.list(organizationId, search, pageable));
    }

    @PatchMapping("/{projectId}")
    @Operation(summary = "Update a project's name/description (slug is immutable)")
    public ResponseEntity<ProjectResponse> update(
            @PathVariable Long organizationId, @PathVariable Long projectId,
            @Valid @RequestBody ProjectUpdateRequest request) {
        return ResponseEntity.ok(projectService.update(organizationId, projectId, request));
    }

    @DeleteMapping("/{projectId}")
    // IMPORTANT: Spring Security's method-level @PreAuthorize REPLACES the
    // class-level one here, it does not AND with it — a method-level
    // annotation always takes full precedence over the class-level default.
    // So this expression explicitly re-states isMember() alongside
    // isOrgAdmin(); omitting isMember() would still be correct today (every
    // org admin is necessarily a member) but is left in for defense-in-depth
    // and so this line stays correct even if that invariant ever changes.
    @PreAuthorize("@orgAccess.isMember(#organizationId, authentication) " +
                  "and @orgAccess.isOrgAdmin(#organizationId, authentication)")
    @Operation(summary = "Delete a project and everything under it — irreversible (ORG_ADMIN only)")
    public ResponseEntity<Void> delete(@PathVariable Long organizationId, @PathVariable Long projectId) {
        projectService.delete(organizationId, projectId);
        return ResponseEntity.noContent().build();
    }
}
