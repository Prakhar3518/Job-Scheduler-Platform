package com.platform.api.controller;

import com.platform.api.dto.*;
import com.platform.api.security.UserPrincipal;
import com.platform.api.service.OrganizationService;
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

@RestController
@RequestMapping("/api/v1/organizations")
@RequiredArgsConstructor
@Tag(name = "Organizations", description = "Organization creation and membership management")
public class OrganizationController {

    private final OrganizationService organizationService;

    @PostMapping
    @Operation(summary = "Create a new organization — creator becomes ORG_ADMIN automatically")
    public ResponseEntity<OrganizationResponse> create(
            @Valid @RequestBody OrganizationCreateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(organizationService.create(request, principal.getId()));
    }

    @GetMapping("/{organizationId}")
    @PreAuthorize("@orgAccess.isMember(#organizationId, authentication)")
    @Operation(summary = "Get organization details")
    public ResponseEntity<OrganizationResponse> getById(@PathVariable Long organizationId) {
        return ResponseEntity.ok(organizationService.getById(organizationId));
    }

    @GetMapping("/{organizationId}/members")
    @PreAuthorize("@orgAccess.isMember(#organizationId, authentication)")
    @Operation(summary = "List organization members (paginated)")
    public ResponseEntity<PageResponse<MembershipResponse>> listMembers(
            @PathVariable Long organizationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageableUtils.buildDefault(page, size);
        return ResponseEntity.ok(organizationService.listMembers(organizationId, pageable));
    }

    @PostMapping("/{organizationId}/members")
    // Note: adding members is an ORG_ADMIN action, not just "any member" —
    // isOrgAdmin(), not isMember(), is the correct check here. Getting this
    // wrong (using isMember) would let any regular member add arbitrary
    // people to the org, which is a real privilege-boundary bug, not a
    // stylistic one.
    @PreAuthorize("@orgAccess.isOrgAdmin(#organizationId, authentication)")
    @Operation(summary = "Add a member to the organization (ORG_ADMIN only)")
    public ResponseEntity<MembershipResponse> addMember(
            @PathVariable Long organizationId,
            @Valid @RequestBody AddMemberRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(organizationService.addMember(organizationId, request));
    }

    @DeleteMapping("/{organizationId}/members/{userId}")
    @PreAuthorize("@orgAccess.isOrgAdmin(#organizationId, authentication)")
    @Operation(summary = "Remove a member from the organization (ORG_ADMIN only)")
    public ResponseEntity<Void> removeMember(@PathVariable Long organizationId, @PathVariable Long userId) {
        organizationService.removeMember(organizationId, userId);
        return ResponseEntity.noContent().build();
    }
}
