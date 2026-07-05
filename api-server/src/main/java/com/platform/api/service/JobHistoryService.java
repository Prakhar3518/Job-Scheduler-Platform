package com.platform.api.service;

import com.platform.api.dto.ExecutionLogResponse;
import com.platform.api.dto.JobStateTransitionResponse;
import com.platform.api.dto.PageResponse;
import com.platform.api.dto.RetryHistoryResponse;
import com.platform.api.mapper.DeadLetterMapper;
import com.platform.api.mapper.JobMapper;
import com.platform.api.repository.ExecutionLogRepository;
import com.platform.api.repository.JobStateTransitionRepository;
import com.platform.api.repository.RetryHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

/** Read-only aggregation over the three audit trails (state transitions,
 *  retry history, execution logs) that back the dashboard's Retry History
 *  and Execution Logs pages, plus a job's own detail/timeline view. */
@Service
@RequiredArgsConstructor
public class JobHistoryService {

    private final JobStateTransitionRepository transitionRepository;
    private final RetryHistoryRepository retryHistoryRepository;
    private final ExecutionLogRepository executionLogRepository;
    private final JobMapper jobMapper;
    private final DeadLetterMapper dlqMapper;

    public PageResponse<JobStateTransitionResponse> getTransitions(Long jobId, Pageable pageable) {
        return PageResponse.from(
                transitionRepository.findByJobIdOrderByTransitionedAtDesc(jobId, pageable),
                jobMapper::toTransitionResponse);
    }

    public PageResponse<RetryHistoryResponse> getRetryHistory(Long jobId, Pageable pageable) {
        return PageResponse.from(
                retryHistoryRepository.findByJobIdOrderByAttemptNumberDesc(jobId, pageable),
                dlqMapper::toResponse);
    }

    public PageResponse<ExecutionLogResponse> getExecutionLogs(Long jobId, Pageable pageable) {
        return PageResponse.from(
                executionLogRepository.findByJobIdOrderByStartedAtDesc(jobId, pageable),
                dlqMapper::toResponse);
    }
}
