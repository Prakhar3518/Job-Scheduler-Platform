package com.platform.api.mapper;

import com.platform.api.dto.ProjectResponse;
import com.platform.common.entity.Project;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface ProjectMapper {

    @Mapping(target = "organizationId", source = "organization.id")
    @Mapping(target = "createdById", source = "createdBy.id")
    ProjectResponse toResponse(Project project);
}
