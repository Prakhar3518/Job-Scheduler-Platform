package com.platform.api.service;

import com.platform.api.dto.PageResponse;
import com.platform.api.dto.ProjectCreateRequest;
import com.platform.api.dto.ProjectResponse;
import com.platform.api.dto.ProjectUpdateRequest;
import com.platform.api.exception.ApiException;
import com.platform.api.exception.ResourceNotFoundException;
import com.platform.api.mapper.ProjectMapper;
import com.platform.api.repository.OrganizationRepository;
import com.platform.api.repository.ProjectRepository;
import com.platform.api.repository.UserRepository;
import com.platform.common.entity.Organization;
import com.platform.common.entity.Project;
import com.platform.common.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final ProjectMapper projectMapper;

    @Transactional
    public ProjectResponse create(Long organizationId, ProjectCreateRequest request, Long creatorId) {
        Organization org = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization", organizationId));

        if (projectRepository.existsByOrganizationIdAndSlug(organizationId, request.slug())) {
            throw new ApiException(HttpStatus.CONFLICT, "SLUG_TAKEN",
                    "A project with slug '" + request.slug() + "' already exists in this organization");
        }

        User creator = userRepository.findById(creatorId)
                .orElseThrow(() -> new ResourceNotFoundException("User", creatorId));

        Project project = Project.builder()
                .organization(org)
                .name(request.name())
                .slug(request.slug())
                .description(request.description())
                .createdBy(creator)
                .build();

        return projectMapper.toResponse(projectRepository.save(project));
    }

    public ProjectResponse getById(Long organizationId, Long projectId) {
        return projectMapper.toResponse(findOrThrow(organizationId, projectId));
    }

    public PageResponse<ProjectResponse> list(Long organizationId, String search, Pageable pageable) {
        Page<Project> page = projectRepository.searchByOrganization(organizationId, search, pageable);
        return PageResponse.from(page, projectMapper::toResponse);
    }

    @Transactional
    public ProjectResponse update(Long organizationId, Long projectId, ProjectUpdateRequest request) {
        Project project = findOrThrow(organizationId, projectId);

        if (request.name() != null) {
            project.setName(request.name());
        }
        if (request.description() != null) {
            project.setDescription(request.description());
        }
        // No explicit save() call needed — this method runs inside an open
        // @Transactional context and `project` is a managed entity, so
        // Hibernate's dirty-checking flushes these field changes at commit.
        // Calling save() here would be redundant, not wrong, but leaving it
        // out is the idiomatic JPA pattern for update-in-place.
        return projectMapper.toResponse(project);
    }

    @Transactional
    public void delete(Long organizationId, Long projectId) {
        Project project = findOrThrow(organizationId, projectId);
        // Cascades to queues -> jobs -> everything downstream per schema.sql's
        // ON DELETE CASCADE chain. This is a deliberately destructive
        // operation with no soft-delete — flagged in the controller's
        // Swagger doc as irreversible so the frontend can gate it behind a
        // confirmation dialog.
        projectRepository.delete(project);
    }

    private Project findOrThrow(Long organizationId, Long projectId) {
        return projectRepository.findByIdAndOrganizationId(projectId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));
    }
}
