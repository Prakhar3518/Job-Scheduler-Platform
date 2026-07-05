package com.platform.api.service;

import com.platform.api.exception.ApiException;
import com.platform.api.repository.JobStateTransitionRepository;
import com.platform.api.websocket.JobEventPublisher;
import com.platform.common.entity.Job;
import com.platform.common.enums.JobStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class JobStateMachineTest {

    @Mock private JobStateTransitionRepository transitionRepository;
    @Mock private JobEventPublisher eventPublisher;
    @InjectMocks private JobStateMachine stateMachine;

    @Test
    void legalTransitionMutatesStatusAndWritesAuditRow() {
        Job job = Job.builder().id(1L).status(JobStatus.QUEUED).build();

        stateMachine.transition(job, JobStatus.CLAIMED, "claimed by worker", null);

        assertThat(job.getStatus()).isEqualTo(JobStatus.CLAIMED);
        verify(transitionRepository).save(any());
    }

    @Test
    void illegalTransitionThrowsAndDoesNotMutateStatus() {
        // COMPLETED is terminal — nothing can transition out of it. This is
        // the single most important invariant this class exists to protect:
        // a completed job must never silently flip back to RUNNING or QUEUED,
        // which would risk double-execution.
        Job job = Job.builder().id(1L).status(JobStatus.COMPLETED).build();

        assertThatThrownBy(() -> stateMachine.transition(job, JobStatus.RUNNING, "bad", null))
                .isInstanceOf(ApiException.class);

        assertThat(job.getStatus()).isEqualTo(JobStatus.COMPLETED);
    }

    @Test
    void cannotSkipClaimedToGoDirectlyFromQueuedToRunning() {
        // Enforces that a job must be CLAIMED before it can be RUNNING —
        // this is what makes "claim" a distinct, auditable step rather than
        // workers being able to jump straight to execution.
        Job job = Job.builder().id(1L).status(JobStatus.QUEUED).build();

        assertThatThrownBy(() -> stateMachine.transition(job, JobStatus.RUNNING, "skip", null))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void deadLetterIsReachableOnlyThroughFailed() {
        Job job = Job.builder().id(1L).status(JobStatus.QUEUED).build();

        assertThatThrownBy(() -> stateMachine.transition(job, JobStatus.DEAD_LETTER, "skip", null))
                .isInstanceOf(ApiException.class);
    }
}
