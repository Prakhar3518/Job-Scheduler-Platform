package com.platform.api.service;

import com.platform.api.ai.FailureSummaryService;
import com.platform.api.dto.DeadLetterEntryResponse;
import com.platform.api.dto.PageResponse;
import com.platform.api.exception.ApiException;
import com.platform.api.exception.ResourceNotFoundException;
import com.platform.api.mapper.DeadLetterMapper;
import com.platform.api.repository.DeadLetterQueueRepository;
import com.platform.api.repository.ExecutionLogRepository;
import com.platform.api.repository.JobRepository;
import com.platform.common.entity.DeadLetterQueueEntry;
import com.platform.common.entity.Job;
import com.platform.common.enums.JobStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class DeadLetterQueueService {

    private final DeadLetterQueueRepository dlqRepository;
    private final JobRepository jobRepository;
    private final ExecutionLogRepository executionLogRepository;
    private final FailureSummaryService failureSummaryService;
    private final DeadLetterMapper dlqMapper;
    private final JobStateMachine jobStateMachine;

    /** List intentionally does NOT compute the AI failure summary per row —
     *  that would mean one extra execution-log lookup + summarization call
     *  per entry on every page load, an N+1 cost for a field most users
     *  won't read until they open an entry's detail view. summary is only
     *  computed in inspect() below, where the cost is paid once per click. */
    public PageResponse<DeadLetterEntryResponse> list(Long queueId, Pageable pageable) {
        Page<DeadLetterQueueEntry> page = dlqRepository.findByQueueIdAndResolved(queueId, false, pageable);
        return PageResponse.from(page, dlqMapper::toResponse);
    }

    public DeadLetterEntryResponse inspect(Long entryId) {
        DeadLetterQueueEntry entry = findOrThrow(entryId);
        DeadLetterEntryResponse base = dlqMapper.toResponse(entry);

        String summary = executionLogRepository
                .findByJobIdOrderByStartedAtDesc(entry.getJob().getId(), PageRequest.of(0, 1))
                .stream().findFirst()
                .map(failureSummaryService::summarize)
                .orElse("No execution log available to summarize.");

        return new DeadLetterEntryResponse(
                base.id(), base.jobId(), base.jobType(), base.queueId(), base.finalError(),
                base.totalAttempts(), base.movedAt(), base.resolved(), base.resolvedAction(),
                base.resolvedAt(), summary);
    }

    /**
     * Requeues the underlying job — DEAD_LETTER is a terminal state per
     * JobStatus's transition map (nothing transitions OUT of it through the
     * normal state machine), so this is a deliberate, explicit exception
     * point: manual DLQ retry is the one place a "terminal" job gets a new
     * life, and it happens here via direct field mutation plus a manually
     * recorded transition row, NOT by adding DEAD_LETTER -> QUEUED to the
     * general legal-transition map (which would let workers/reaper logic
     * silently resurrect dead-lettered jobs too — a very different and
     * much riskier thing to allow implicitly).
     */
    @Transactional
    public void retry(Long entryId) {
        DeadLetterQueueEntry entry = findOrThrow(entryId);
        Job job = entry.getJob();

        if (job.getStatus() != JobStatus.DEAD_LETTER) {
            throw new ApiException(HttpStatus.CONFLICT, "NOT_DEAD_LETTERED",
                    "Job " + job.getId() + " is not currently in DEAD_LETTER status");
        }

        job.setStatus(JobStatus.QUEUED);
        job.setRetryCount(0);
        job.setClaimedByWorker(null);
        job.setClaimedAt(null);
        job.setNextRunAt(LocalDateTime.now());
        jobRepository.save(job);

        jobStateMachine.recordInitial(job, "Manually requeued from Dead Letter Queue (entry " + entryId + ")");

        entry.setResolved(true);
        entry.setResolvedAction(DeadLetterQueueEntry.ResolvedAction.RETRIED);
        entry.setResolvedAt(LocalDateTime.now());
        dlqRepository.save(entry);
    }

    @Transactional
    public void delete(Long entryId) {
        DeadLetterQueueEntry entry = findOrThrow(entryId);
        entry.setResolved(true);
        entry.setResolvedAction(DeadLetterQueueEntry.ResolvedAction.DELETED);
        entry.setResolvedAt(LocalDateTime.now());
        dlqRepository.save(entry);
        // The underlying Job row and its full audit trail (transitions,
        // execution logs, retry history) are intentionally NOT deleted —
        // "delete" here means "acknowledge and stop showing in the active
        // DLQ view", not "erase the record that this ever happened". Actual
        // row deletion would destroy the audit trail this whole platform is
        // built around preserving.
    }

    /** CSV export — kept intentionally simple (no external library) since
     *  this is a bounded, admin-triggered download, not a high-throughput
     *  path that would justify streaming or a dedicated CSV library. */
    public String exportAsCsv(Long queueId) {
        StringBuilder csv = new StringBuilder("id,jobId,jobType,finalError,totalAttempts,movedAt\n");
        dlqRepository.findByQueueIdAndResolved(queueId, false, org.springframework.data.domain.Pageable.unpaged())
                .forEach(entry -> csv.append(entry.getId()).append(',')
                        .append(entry.getJob().getId()).append(',')
                        .append(csvEscape(entry.getJob().getJobType())).append(',')
                        .append(csvEscape(entry.getFinalError())).append(',')
                        .append(entry.getTotalAttempts()).append(',')
                        .append(entry.getMovedAt()).append('\n'));
        return csv.toString();
    }

    private String csvEscape(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped.replace("\n", " ") + "\"";
    }

    private DeadLetterQueueEntry findOrThrow(Long entryId) {
        return dlqRepository.findById(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("DeadLetterQueueEntry", entryId));
    }
}
