package com.platform.api.mapper;

import com.platform.api.dto.WorkerResponse;
import com.platform.common.entity.Worker;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface WorkerMapper {

    @Mapping(target = "queueId", source = "queue.id")
    @Mapping(target = "projectId", source = "project.id")
    @Mapping(target = "lastHeartbeatAt", ignore = true) // populated separately — see WorkerService
    WorkerResponse toResponse(Worker worker);
}
