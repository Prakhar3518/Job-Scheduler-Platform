package com.platform.api.service;

import com.platform.api.dto.JobCreateRequest;
import com.platform.api.dto.JobResponse;
import com.platform.api.dto.PageResponse;
import com.platform.api.dto.ScheduledJobResponse;
import com.platform.api.exception.ApiException;
import com.platform.api.exception.ResourceNotFoundException;
import com.platform.api.mapper.JobMapper;
import com.platform.api.repository.JobRepository;
import com.platform.api.repository.QueueRepository;
import com.platform.api.repository.RetryPolicyRepository;
import com.platform.api.repository.ScheduledJobRepository;
import com.platform.common.entity.Job;
import com.platform.common.entity.Queue;
import com.platform.common.entity.RetryPolicy;
import com.platform.common.entity.ScheduledJob;
import com.platform.common.enums.JobKind;
import com.platform.common.enums.JobStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class JobService {

    private final JobRepository jobRepository;
    private final QueueRepository queueRepository;
    private final RetryPolicyRepository retryPolicyRepository;
    private final ScheduledJobRepository scheduledJobRepository;
    private final JobMapper jobMapper;
    private final JobStateMachine jobStateMachine;

    /**
     * Returns the existing job unchanged if idempotencyKey already matches
     * one on this queue — this is what makes job submission safe to retry
     * from a flaky client without risking double-execution. The uniqueness
     * is enforced at the DB level too (uq_job_idempotency), so even a race
     * between two concurrent identical submissions is safe: one wins the
     * insert, the other's constraint violation is caught and converted into
     * a "fetch and return the winner" fallback (see catch block below).
     */
    @Transactional
    public Object create(Long organizationId, Long projectId, Long queueId, JobCreateRequest request) {
        Queue queue = queueRepository.findByIdAndProjectId(queueId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Queue", queueId));

        if (!queue.getIsEnabled()) {
            throw new ApiException(HttpStatus.CONFLICT, "QUEUE_DISABLED",
                    "Queue '" + queue.getName() + "' is disabled and not accepting new jobs");
        }

        if (request.idempotencyKey() != null) {
            var existing = jobRepository.findByQueueIdAndIdempotencyKey(queueId, request.idempotencyKey());
            if (existing.isPresent()) {
                return jobMapper.toResponse(existing.get());
            }
        }

        validateKindSpecificFields(request);

        RetryPolicy retryPolicy = resolveRetryPolicy(request.retryPolicyId(), queue);

        return switch (request.jobKind()) {
            case IMMEDIATE, DELAYED, SCHEDULED ->
                    jobMapper.toResponse(createSingleJob(queue, request, retryPolicy, computeNextRunAt(request)));
            case RECURRING -> createRecurringTemplate(queue, request);
            case BATCH -> createBatch(queue, request, retryPolicy);
        };
    }

    public JobResponse getById(Long queueId, Long jobId) {
        return jobMapper.toResponse(findOrThrow(queueId, jobId));
    }

    public PageResponse<JobResponse> search(Long queueId, JobStatus status, String jobType, Pageable pageable) {
        Page<Job> page = jobRepository.search(queueId, status, jobType, pageable);
        return PageResponse.from(page, jobMapper::toResponse);
    }

    /** Cancellation is only legal while a job hasn't started running yet —
     *  enforced by JobStateMachine's legal-transition map (QUEUED/SCHEDULED
     *  -> CANCELLED is allowed, RUNNING -> CANCELLED is not, matching the
     *  reality that we can't safely interrupt code already executing on a
     *  worker without cooperative cancellation support, which is out of
     *  scope for this project). */
    @Transactional
    public JobResponse cancel(Long queueId, Long jobId) {
        Job job = findOrThrow(queueId, jobId);
        jobStateMachine.transition(job, JobStatus.CANCELLED, "Cancelled by user", null);
        return jobMapper.toResponse(job);
    }

    // ---- kind-specific creation -------------------------------------------------

    private Job createSingleJob(Queue queue, JobCreateRequest request, RetryPolicy retryPolicy, LocalDateTime nextRunAt) {
        JobStatus initialStatus = request.jobKind() == JobKind.IMMEDIATE ? JobStatus.QUEUED : JobStatus.SCHEDULED;

        Job dependsOn = null;
        if (request.dependsOnJobId() != null) {
            // Cross-queue dependencies are allowed — a job in queue B can
            // wait on a job in queue A. Nothing about the claim query's
            // dependency check (JobClaimRepository) requires same-queue
            // scoping, so no such restriction is enforced here either.
            dependsOn = jobRepository.findById(request.dependsOnJobId())
                    .orElseThrow(() -> new ResourceNotFoundException("Job (dependency)", request.dependsOnJobId()));
        }

        Job job = Job.builder()
                .queue(queue)
                .jobType(request.jobType())
                .payload(request.payload())
                .metadata(request.metadata())
                .idempotencyKey(request.idempotencyKey())
                .priority(request.priority() != null ? request.priority() : 0)
                .status(initialStatus)
                .jobKind(request.jobKind())
                .nextRunAt(nextRunAt)
                .timeoutSeconds(request.timeoutSeconds() != null ? request.timeoutSeconds() : 300)
                .retryPolicy(retryPolicy)
                .maxRetries(resolveMaxRetries(request, retryPolicy))
                .dependsOn(dependsOn)
                .build();

        try {
            jobRepository.save(job);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            // Lost the idempotency race to a concurrent identical request —
            // the DB's unique constraint (uq_job_idempotency) caught what
            // our earlier findByQueueIdAndIdempotencyKey check couldn't
            // (a classic TOCTOU gap between check and insert). Recovering
            // here means the client still gets a clean 2xx with the winning
            // job, instead of an opaque 500 for what is actually success.
            if (request.idempotencyKey() != null) {
                return jobRepository.findByQueueIdAndIdempotencyKey(queue.getId(), request.idempotencyKey())
                        .orElseThrow(() -> e);
            }
            throw e;
        }

        jobStateMachine.recordInitial(job, "Job created (" + request.jobKind() + ")");
        return job;
    }

    private Object createRecurringTemplate(Queue queue, JobCreateRequest request) {
        if (!CronExpression.isValidExpression(request.cronExpression())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CRON",
                    "'" + request.cronExpression() + "' is not a valid cron expression");
        }
        CronExpression cron = CronExpression.parse(request.cronExpression());
        LocalDateTime base = request.scheduledAt() != null ? request.scheduledAt() : LocalDateTime.now();
        LocalDateTime firstFire = cron.next(base);
        if (firstFire == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CRON",
                    "Cron expression has no future fire time");
        }

        ScheduledJob scheduledJob = ScheduledJob.builder()
                .queue(queue)
                .jobType(request.jobType())
                .payloadTemplate(request.payload())
                .cronExpression(request.cronExpression())
                .nextFireAt(firstFire)
                .isRecurring(true)
                .build();
        scheduledJobRepository.save(scheduledJob);

        return new ScheduledJobResponse(
                scheduledJob.getId(), queue.getId(), scheduledJob.getJobType(),
                scheduledJob.getPayloadTemplate(), scheduledJob.getCronExpression(),
                scheduledJob.getNextFireAt(), scheduledJob.getIsEnabled(), scheduledJob.getCreatedAt());
    }

    private Object createBatch(Queue queue, JobCreateRequest request, RetryPolicy retryPolicy) {
        List<Map<String, Object>> allPayloads = new ArrayList<>();
        allPayloads.add(request.payload());
        if (request.additionalBatchPayloads() != null) {
            allPayloads.addAll(request.additionalBatchPayloads());
        }

        // batchId is the id of the FIRST job in the batch, established after
        // that job is persisted (needs an assigned id first), then applied
        // to itself and all siblings — this avoids introducing a separate
        // "batches" table purely to hand out an id, reusing jobs.id as the
        // natural batch identifier instead.
        List<Job> created = new ArrayList<>();
        Long batchId = null;
        for (Map<String, Object> payload : allPayloads) {
            JobCreateRequest perJobRequest = new JobCreateRequest(
                    request.jobType(), payload, request.metadata(), JobKind.IMMEDIATE,
                    null, null, null, null, null, null,
                    request.priority(), request.timeoutSeconds(), request.retryPolicyId(), request.maxRetries());
            Job job = createSingleJob(queue, perJobRequest, retryPolicy, LocalDateTime.now());
            if (batchId == null) {
                batchId = job.getId();
            }
            job.setBatchId(batchId);
            created.add(job);
        }

        return created.stream().map(jobMapper::toResponse).toList();
    }

    // ---- helpers -----------------------------------------------------------------

    private LocalDateTime computeNextRunAt(JobCreateRequest request) {
        return switch (request.jobKind()) {
            case IMMEDIATE -> LocalDateTime.now();
            case DELAYED -> LocalDateTime.now().plusSeconds(request.delaySeconds());
            case SCHEDULED -> request.scheduledAt();
            default -> throw new IllegalStateException("computeNextRunAt called for kind " + request.jobKind());
        };
    }

    private void validateKindSpecificFields(JobCreateRequest request) {
        switch (request.jobKind()) {
            case DELAYED -> requireField(request.delaySeconds() != null, "delaySeconds is required for DELAYED jobs");
            case SCHEDULED -> requireField(request.scheduledAt() != null, "scheduledAt is required for SCHEDULED jobs");
            case RECURRING -> requireField(request.cronExpression() != null, "cronExpression is required for RECURRING jobs");
            case BATCH -> { /* additionalBatchPayloads is optional — a batch of 1 is still valid */ }
            case IMMEDIATE -> { /* no extra fields required */ }
        }
    }

    private void requireField(boolean condition, String message) {
        if (!condition) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MISSING_FIELD", message);
        }
    }

    private RetryPolicy resolveRetryPolicy(Long requestedPolicyId, Queue queue) {
        if (requestedPolicyId != null) {
            return retryPolicyRepository.findById(requestedPolicyId)
                    .orElseThrow(() -> new ResourceNotFoundException("RetryPolicy", requestedPolicyId));
        }
        return queue.getDefaultRetryPolicy(); // may be null — Job.maxRetries falls back to its own default
    }

    private Integer resolveMaxRetries(JobCreateRequest request, RetryPolicy policy) {
        if (request.maxRetries() != null) return request.maxRetries();
        if (policy != null) return policy.getMaxRetries();
        return 3;
    }

    private Job findOrThrow(Long queueId, Long jobId) {
        return jobRepository.findByIdAndQueueId(jobId, queueId)
                .orElseThrow(() -> new ResourceNotFoundException("Job", jobId));
    }
}
