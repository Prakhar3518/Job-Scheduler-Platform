package com.platform.api.mapper;

import com.platform.api.dto.DeadLetterEntryResponse;
import com.platform.api.dto.ExecutionLogResponse;
import com.platform.api.dto.RetryHistoryResponse;
import com.platform.common.entity.DeadLetterQueueEntry;
import com.platform.common.entity.ExecutionLog;
import com.platform.common.entity.RetryHistory;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface DeadLetterMapper {

    @Mapping(target = "jobId", source = "job.id")
    @Mapping(target = "jobType", source = "job.jobType")
    @Mapping(target = "queueId", source = "queue.id")
    @Mapping(target = "aiFailureSummary", ignore = true) // populated by DeadLetterQueueService, not from the entity
    DeadLetterEntryResponse toResponse(DeadLetterQueueEntry entry);

    RetryHistoryResponse toResponse(RetryHistory history);

    @Mapping(target = "workerId", source = "worker.id")
    ExecutionLogResponse toResponse(ExecutionLog log);
}
