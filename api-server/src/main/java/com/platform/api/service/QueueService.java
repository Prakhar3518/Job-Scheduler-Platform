package com.platform.api.service;

import com.platform.api.dto.*;
import com.platform.api.exception.ApiException;
import com.platform.api.exception.ResourceNotFoundException;
import com.platform.api.exception.StaleUpdateException;
import com.platform.api.mapper.QueueMapper;
import com.platform.api.repository.*;
import com.platform.common.entity.Project;
import com.platform.common.entity.Queue;
import com.platform.common.entity.RetryPolicy;
import com.platform.common.enums.JobStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class QueueService {

    private final QueueRepository queueRepository;
    private final ProjectRepository projectRepository;
    private final RetryPolicyRepository retryPolicyRepository;
    private final JobRepository jobRepository;
    private final QueueMapper queueMapper;

    @Transactional
    public QueueResponse create(Long organizationId, Long projectId, QueueCreateRequest request) {
        Project project = projectRepository.findByIdAndOrganizationId(projectId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));

        if (queueRepository.existsByProjectIdAndName(projectId, request.name())) {
            throw new ApiException(HttpStatus.CONFLICT, "QUEUE_NAME_TAKEN",
                    "A queue named '" + request.name() + "' already exists in this project");
        }

        RetryPolicy defaultPolicy = null;
        if (request.defaultRetryPolicyId() != null) {
            defaultPolicy = retryPolicyRepository.findById(request.defaultRetryPolicyId())
                    .orElseThrow(() -> new ResourceNotFoundException("RetryPolicy", request.defaultRetryPolicyId()));
        }

        Queue queue = Queue.builder()
                .project(project)
                .name(request.name())
                .description(request.description())
                .maxConcurrency(request.maxConcurrency() != null ? request.maxConcurrency() : 5)
                .rateLimitPerSec(request.rateLimitPerSec())
                .defaultRetryPolicy(defaultPolicy)
                .priority(request.priority() != null ? request.priority() : 0)
                .build();

        return queueMapper.toResponse(queueRepository.save(queue));
    }

    public QueueResponse getById(Long projectId, Long queueId) {
        return queueMapper.toResponse(findOrThrow(projectId, queueId));
    }

    public PageResponse<QueueResponse> list(Long projectId, Pageable pageable) {
        Page<Queue> page = queueRepository.findByProjectId(projectId, pageable);
        return PageResponse.from(page, queueMapper::toResponse);
    }

    /**
     * Config updates (concurrency, rate limit, priority, retry policy) use
     * the explicit optimistic-lock pattern: check the client-submitted
     * version against the loaded entity's current version BEFORE mutating,
     * and throw a clear StaleUpdateException if they differ. This produces
     * a better error message than waiting for Hibernate's flush-time
     * ObjectOptimisticLockingFailureException (which GlobalExceptionHandler
     * also catches as a safety net, but by the time that fires we've lost
     * the chance to say anything more specific).
     */
    @Transactional
    public QueueResponse updateConfig(Long projectId, Long queueId, QueueConfigUpdateRequest request) {
        Queue queue = findOrThrow(projectId, queueId);

        if (!queue.getVersion().equals(request.version())) {
            throw new StaleUpdateException("Queue");
        }

        queue.setMaxConcurrency(request.maxConcurrency());
        queue.setRateLimitPerSec(request.rateLimitPerSec());
        queue.setPriority(request.priority() != null ? request.priority() : queue.getPriority());

        if (request.defaultRetryPolicyId() != null) {
            RetryPolicy policy = retryPolicyRepository.findById(request.defaultRetryPolicyId())
                    .orElseThrow(() -> new ResourceNotFoundException("RetryPolicy", request.defaultRetryPolicyId()));
            queue.setDefaultRetryPolicy(policy);
        }

        return queueMapper.toResponse(queue);
    }

    /**
     * Pause/resume/enable/disable go through the pessimistic-lock repository
     * method (see QueueRepository.findByIdAndProjectIdForUpdate), not the
     * optimistic path above. Rationale: these are simple boolean flips
     * frequently triggered by a human clicking a dashboard button, where a
     * double-click race is a realistic scenario worth closing off directly
     * rather than surfacing a 409 the UI then has to gracefully recover from.
     */
    @Transactional
    public QueueResponse setPaused(Long projectId, Long queueId, boolean paused) {
        Queue queue = queueRepository.findByIdAndProjectIdForUpdate(queueId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Queue", queueId));
        queue.setIsPaused(paused);
        return queueMapper.toResponse(queue);
    }

    @Transactional
    public QueueResponse setEnabled(Long projectId, Long queueId, boolean enabled) {
        Queue queue = queueRepository.findByIdAndProjectIdForUpdate(queueId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Queue", queueId));
        queue.setIsEnabled(enabled);
        return queueMapper.toResponse(queue);
    }

    @Transactional
    public void delete(Long projectId, Long queueId) {
        Queue queue = findOrThrow(projectId, queueId);
        // Cascades to jobs -> job_state_transitions/retry_history/execution_logs
        // per schema.sql. Same irreversibility note as ProjectService.delete.
        queueRepository.delete(queue);
    }

    public QueueStatsResponse getStats(Long projectId, Long queueId) {
        Queue queue = findOrThrow(projectId, queueId);

        Map<JobStatus, Long> counts = new EnumMap<>(JobStatus.class);
        for (JobRepository.StatusCount sc : jobRepository.countByStatusForQueue(queue.getId())) {
            counts.put(sc.getStatus(), sc.getCount());
        }

        long pending = counts.getOrDefault(JobStatus.QUEUED, 0L) + counts.getOrDefault(JobStatus.SCHEDULED, 0L);
        long running = counts.getOrDefault(JobStatus.CLAIMED, 0L) + counts.getOrDefault(JobStatus.RUNNING, 0L);
        long failed = counts.getOrDefault(JobStatus.FAILED, 0L) + counts.getOrDefault(JobStatus.RETRY, 0L);
        long completed = counts.getOrDefault(JobStatus.COMPLETED, 0L);
        long deadLettered = counts.getOrDefault(JobStatus.DEAD_LETTER, 0L);
        long cancelled = counts.getOrDefault(JobStatus.CANCELLED, 0L);
        long total = pending + running + failed + completed + deadLettered + cancelled;

        return new QueueStatsResponse(queue.getId(), pending, running, failed, completed, deadLettered, cancelled, total);
    }

    private Queue findOrThrow(Long projectId, Long queueId) {
        return queueRepository.findByIdAndProjectId(queueId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Queue", queueId));
    }
}
