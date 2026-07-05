package com.platform.worker.core;

import com.platform.common.entity.Job;
import com.platform.common.entity.JobStateTransition;
import com.platform.common.entity.Worker;
import com.platform.common.enums.JobStatus;
import com.platform.worker.repository.JobStateTransitionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Mirrors api-server's JobStateMachine. Both delegate the actual legality
 * check to JobStatus.canTransitionTo() in the shared common module, so the
 * RULES cannot drift between the two processes even though this plumbing
 * is duplicated — see the equivalent class in api-server for the full
 * rationale.
 */
@Component
@RequiredArgsConstructor
public class WorkerJobStateMachine {

    private final JobStateTransitionRepository transitionRepository;

    @Transactional
    public boolean tryTransition(Job job, JobStatus target, String reason, Worker worker) {
        if (!job.getStatus().canTransitionTo(target)) {
            return false; // worker-service logs and moves on rather than throwing —
                           // an illegal transition here means another process
                           // already changed this job's state (e.g. reaper beat
                           // us to it), which is a race to expect, not an error
                           // to crash the poll loop over.
        }
        JobStatus previous = job.getStatus();
        job.setStatus(target);
        transitionRepository.save(JobStateTransition.builder()
                .job(job).fromStatus(previous).toStatus(target).reason(reason).worker(worker).build());
        return true;
    }
}
