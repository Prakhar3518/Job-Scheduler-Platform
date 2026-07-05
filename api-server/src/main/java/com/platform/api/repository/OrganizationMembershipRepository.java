package com.platform.api.repository;

import com.platform.common.entity.OrganizationMembership;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrganizationMembershipRepository extends JpaRepository<OrganizationMembership, Long> {

    Optional<OrganizationMembership> findByOrganizationIdAndUserId(Long organizationId, Long userId);

    boolean existsByOrganizationIdAndUserId(Long organizationId, Long userId);

    Page<OrganizationMembership> findByOrganizationId(Long organizationId, Pageable pageable);

    Page<OrganizationMembership> findByUserId(Long userId, Pageable pageable);
}
