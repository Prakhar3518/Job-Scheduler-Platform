package com.platform.api.mapper;

import com.platform.api.dto.JobResponse;
import com.platform.api.dto.JobStateTransitionResponse;
import com.platform.common.entity.Job;
import com.platform.common.entity.JobStateTransition;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface JobMapper {

    @Mapping(target = "queueId", source = "queue.id")
    @Mapping(target = "retryPolicyId", source = "retryPolicy.id")
    @Mapping(target = "dependsOnJobId", source = "dependsOn.id")
    @Mapping(target = "claimedByWorkerId", source = "claimedByWorker.id")
    JobResponse toResponse(Job job);

    @Mapping(target = "workerId", source = "worker.id")
    JobStateTransitionResponse toTransitionResponse(JobStateTransition transition);
}
