package com.platform.api.mapper;

import com.platform.api.dto.QueueResponse;
import com.platform.common.entity.Queue;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface QueueMapper {

    @Mapping(target = "projectId", source = "project.id")
    @Mapping(target = "defaultRetryPolicyId", source = "defaultRetryPolicy.id")
    QueueResponse toResponse(Queue queue);
}
