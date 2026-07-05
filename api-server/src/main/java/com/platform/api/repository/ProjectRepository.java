package com.platform.api.repository;

import com.platform.common.entity.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    Optional<Project> findByIdAndOrganizationId(Long id, Long organizationId);

    boolean existsByOrganizationIdAndSlug(Long organizationId, String slug);

    Page<Project> findByOrganizationId(Long organizationId, Pageable pageable);

    // Supports the search box on the dashboard's Projects page — case-insensitive
    // partial match on name, still scoped to org so it can never leak cross-tenant
    // results regardless of what the caller passes as `search`.
    @Query("SELECT p FROM Project p WHERE p.organization.id = :orgId " +
           "AND (:search IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<Project> searchByOrganization(@Param("orgId") Long orgId, @Param("search") String search, Pageable pageable);
}
