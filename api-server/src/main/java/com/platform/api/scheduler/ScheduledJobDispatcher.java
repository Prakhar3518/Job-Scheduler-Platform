package com.platform.api.scheduler;

import com.platform.api.concurrency.DistributedLock;
import com.platform.api.repository.ScheduledJobRepository;
import com.platform.api.service.JobStateMachine;
import com.platform.common.entity.Job;
import com.platform.common.entity.ScheduledJob;
import com.platform.common.enums.JobKind;
import com.platform.common.enums.JobStatus;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Runs on the api-server. Without the distributed lock below, multiple
 * horizontally scaled replicas would each dispatch the same due jobs on
 * every tick, double-firing recurring jobs. Only the instance that acquires
 * the named lock for a given tick actually dispatches; every other
 * replica's tick in the same window is a no-op.
 *
 * Each tick: find due ScheduledJob rows, materialize one Job per row, then
 * either advance next_fire_at (recurring) or disable the row (one-off
 * templates — see materialize()).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ScheduledJobDispatcher {

    private static final String LOCK_NAME = "scheduled-job-dispatcher";

    private final ScheduledJobRepository scheduledJobRepository;
    private final JobStateMachine jobStateMachine;
    private final EntityManager entityManager;
    private final DistributedLock distributedLock;

    @Scheduled(fixedDelayString = "${app.scheduler.dispatch-interval-ms:5000}")
    public void dispatchDueJobs() {
        distributedLock.runIfLocked(LOCK_NAME, this::dispatchDueJobsLocked);
    }

    /** No @Transactional here — this is invoked via a method reference from
     *  within runIfLocked's task, not through this bean's Spring proxy, so
     *  the annotation would be silently ignored (see the same pattern in
     *  worker-service's JobExecutionTransactionalOps). It participates in
     *  the transaction runIfLocked already opened, which covers lock
     *  acquisition, dispatch, and release together. */
    private void dispatchDueJobsLocked() {
        LocalDateTime now = LocalDateTime.now();
        List<ScheduledJob> due = scheduledJobRepository.findDue(now);

        for (ScheduledJob template : due) {
            try {
                materialize(template, now);
            } catch (Exception e) {
                // One bad cron template (e.g. a queue that got deleted out
                // from under it) must not stop the rest of the batch from
                // firing — log and continue rather than let one exception
                // abort the whole scheduled tick.
                log.error("Failed to materialize scheduled job {}: {}", template.getId(), e.getMessage(), e);
            }
        }
    }

    private void materialize(ScheduledJob template, LocalDateTime now) {
        Job job = Job.builder()
                .queue(template.getQueue())
                .jobType(template.getJobType())
                .payload(template.getPayloadTemplate())
                .status(JobStatus.QUEUED)
                .jobKind(JobKind.RECURRING)
                .nextRunAt(now)
                .timeoutSeconds(300)
                .maxRetries(3)
                .build();
        entityManager.persist(job);
        jobStateMachine.recordInitial(job, "Materialized from recurring schedule " + template.getId());

        template.setLastFiredAt(now);

        if (template.getIsRecurring() && template.getCronExpression() != null) {
            CronExpression cron = CronExpression.parse(template.getCronExpression());
            LocalDateTime next = cron.next(now);
            if (next == null) {
                // Cron expression has no future occurrences (rare, but
                // possible with certain malformed or backward-looking
                // expressions) — disable rather than leave next_fire_at
                // stuck in the past, which would cause this row to be
                // re-selected and error on every dispatcher tick forever.
                template.setIsEnabled(false);
                log.warn("Scheduled job {} has no future cron occurrences; disabling.", template.getId());
            } else {
                template.setNextFireAt(next);
            }
        } else {
            template.setIsEnabled(false); // one-off: fire once, then done
        }
    }
}
