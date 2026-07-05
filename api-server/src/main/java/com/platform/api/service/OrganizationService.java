package com.platform.api.service;

import com.platform.api.dto.*;
import com.platform.api.exception.ApiException;
import com.platform.api.exception.ResourceNotFoundException;
import com.platform.api.mapper.OrganizationMapper;
import com.platform.api.repository.OrganizationMembershipRepository;
import com.platform.api.repository.OrganizationRepository;
import com.platform.api.repository.UserRepository;
import com.platform.common.entity.Organization;
import com.platform.common.entity.OrganizationMembership;
import com.platform.common.entity.User;
import com.platform.common.enums.OrgRole;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationMembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final OrganizationMapper organizationMapper;

    @Transactional
    public OrganizationResponse create(OrganizationCreateRequest request, Long ownerId) {
        if (organizationRepository.existsBySlug(request.slug())) {
            throw new ApiException(HttpStatus.CONFLICT, "SLUG_TAKEN",
                    "Organization slug '" + request.slug() + "' is already in use");
        }

        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("User", ownerId));

        Organization org = Organization.builder()
                .name(request.name())
                .slug(request.slug())
                .owner(owner)
                .build();
        organizationRepository.save(org);

        // Owner is automatically an ORG_ADMIN member of their own org — without
        // this, the owner would pass isMember() checks via ownership alone in
        // some code paths but not others, which is exactly the kind of
        // inconsistency that produces confusing 403s later. One membership
        // row makes ownership and membership the same code path everywhere.
        membershipRepository.save(OrganizationMembership.builder()
                .organization(org)
                .user(owner)
                .orgRole(OrgRole.ORG_ADMIN)
                .build());

        return organizationMapper.toResponse(org);
    }

    public OrganizationResponse getById(Long id) {
        return organizationMapper.toResponse(findOrThrow(id));
    }

    public PageResponse<MembershipResponse> listMembers(Long organizationId, Pageable pageable) {
        Page<OrganizationMembership> page = membershipRepository.findByOrganizationId(organizationId, pageable);
        return PageResponse.from(page, organizationMapper::toMembershipResponse);
    }

    @Transactional
    public MembershipResponse addMember(Long organizationId, AddMemberRequest request) {
        Organization org = findOrThrow(organizationId);
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND",
                        "No user found with email " + request.email()));

        if (membershipRepository.existsByOrganizationIdAndUserId(organizationId, user.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_MEMBER",
                    "User is already a member of this organization");
        }

        OrganizationMembership membership = membershipRepository.save(OrganizationMembership.builder()
                .organization(org)
                .user(user)
                .orgRole(request.orgRole())
                .build());

        return organizationMapper.toMembershipResponse(membership);
    }

    @Transactional
    public void removeMember(Long organizationId, Long userId) {
        OrganizationMembership membership = membershipRepository.findByOrganizationIdAndUserId(organizationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Membership", userId));

        Organization org = membership.getOrganization();
        if (org.getOwner().getId().equals(userId)) {
            throw new ApiException(HttpStatus.CONFLICT, "CANNOT_REMOVE_OWNER",
                    "The organization owner cannot be removed. Transfer ownership first.");
        }

        membershipRepository.delete(membership);
    }

    private Organization findOrThrow(Long id) {
        return organizationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization", id));
    }
}
