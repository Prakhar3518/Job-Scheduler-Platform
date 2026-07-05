package com.platform.api.service;

import com.platform.api.exception.ApiException;
import com.platform.api.repository.JobStateTransitionRepository;
import com.platform.api.websocket.JobEventPublisher;
import com.platform.common.entity.Job;
import com.platform.common.entity.JobStateTransition;
import com.platform.common.entity.Worker;
import com.platform.common.enums.JobStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * No code anywhere in api-server should call job.setStatus(...) directly —
 * every transition goes through here, which validates the transition is
 * legal per JobStatus.canTransitionTo, writes the audit row in the same
 * transaction as the status mutation, and pushes a WebSocket event so the
 * dashboard updates live. All three happen unconditionally on every
 * transition, so no call site can forget any of them.
 *
 * worker-service has its own equivalent of this class, since it's a
 * separate deployable with its own repository beans. Both delegate the
 * legality check to the same JobStatus.canTransitionTo() in the shared
 * common module, so the rules can't drift between the two processes even
 * though the wiring is duplicated.
 */
@Service
@RequiredArgsConstructor
public class JobStateMachine {

    private final JobStateTransitionRepository transitionRepository;
    private final JobEventPublisher eventPublisher;

    @Transactional
    public void transition(Job job, JobStatus target, String reason, Worker worker) {
        JobStatus current = job.getStatus();

        if (!current.canTransitionTo(target)) {
            throw new ApiException(HttpStatus.CONFLICT, "ILLEGAL_TRANSITION",
                    "Cannot transition job " + job.getId() + " from " + current + " to " + target);
        }

        job.setStatus(target);

        transitionRepository.save(JobStateTransition.builder()
                .job(job)
                .fromStatus(current)
                .toStatus(target)
                .reason(reason)
                .worker(worker)
                .build());

        eventPublisher.publishStatusChange(job);
    }

    /** Non-throwing variant for callers (like the reaper) that expect
     *  occasional illegal transitions as a normal race outcome, not an
     *  error worth an exception — e.g. a job the reaper is about to reclaim
     *  might complete normally in the same instant, making the reclaim
     *  attempt now-illegal, which is a benign race to swallow, not a bug. */
    @Transactional
    public boolean tryTransition(Job job, JobStatus target, String reason, Worker worker) {
        if (!job.getStatus().canTransitionTo(target)) {
            return false;
        }
        transition(job, target, reason, worker);
        return true;
    }

    /** For the very first transition on job creation — fromStatus is null,
     *  and there's no current status to validate against since the row
     *  doesn't exist in the database yet at the moment this is called.
     *  Publishes the WebSocket event too, so a newly created job appears
     *  on the dashboard immediately rather than only after its first
     *  status change. */
    @Transactional
    public void recordInitial(Job job, String reason) {
        transitionRepository.save(JobStateTransition.builder()
                .job(job)
                .fromStatus(null)
                .toStatus(job.getStatus())
                .reason(reason)
                .build());

        eventPublisher.publishStatusChange(job);
    }
}
