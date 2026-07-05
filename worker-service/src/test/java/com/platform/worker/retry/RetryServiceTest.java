package com.platform.worker.retry;

import com.platform.common.entity.Job;
import com.platform.common.entity.RetryPolicy;
import com.platform.common.enums.JobStatus;
import com.platform.common.enums.RetryStrategy;
import com.platform.worker.core.WorkerJobStateMachine;
import com.platform.worker.repository.DeadLetterQueueRepository;
import com.platform.worker.repository.RetryHistoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RetryServiceTest {

    @Mock private RetryHistoryRepository retryHistoryRepository;
    @Mock private DeadLetterQueueRepository deadLetterQueueRepository;
    @Mock private RetryDelayCalculator delayCalculator;
    @Mock private WorkerJobStateMachine stateMachine;

    @InjectMocks
    private RetryService retryService;

    private RetryPolicy fastPolicy() {
        return RetryPolicy.builder()
                .strategy(RetryStrategy.FIXED).baseDelaySeconds(5).maxDelaySeconds(60)
                .multiplier(new BigDecimal("2.00")).maxRetries(3).build();
    }

    @Test
    void underMaxRetries_routesThroughFailedRetryQueued_andSchedulesNextAttempt() {
        Job job = Job.builder().id(1L).status(JobStatus.RUNNING).retryCount(0).maxRetries(3)
                .retryPolicy(fastPolicy()).build();

        // Stub tryTransition to actually mutate status, mimicking the real
        // implementation, so we can assert the FINAL status without needing
        // to verify each individual hop's argument in isolation.
        when(stateMachine.tryTransition(eq(job), any(JobStatus.class), any(), any()))
                .thenAnswer(inv -> {
                    job.setStatus(inv.getArgument(1));
                    return true;
                });
        when(delayCalculator.calculateDelaySeconds(any(), eq(1))).thenReturn(5);

        retryService.handleFailure(job, "connection refused");

        assertThat(job.getRetryCount()).isEqualTo(1);
        assertThat(job.getStatus()).isEqualTo(JobStatus.QUEUED); // ends requeued, not stuck on RETRY
        assertThat(job.getClaimedByWorker()).isNull();
        verify(retryHistoryRepository).save(any());
        verify(deadLetterQueueRepository, never()).save(any());

        // Verify the actual sequence of statuses requested, in order —
        // this is what guards against a regression that skips straight
        // from RUNNING to RETRY, bypassing the required FAILED hop.
        var statusCaptor = org.mockito.ArgumentCaptor.forClass(JobStatus.class);
        verify(stateMachine, times(3)).tryTransition(eq(job), statusCaptor.capture(), any(), any());
        assertThat(statusCaptor.getAllValues()).containsExactly(
                JobStatus.FAILED, JobStatus.RETRY, JobStatus.QUEUED);
    }

    @Test
    void exceedingMaxRetries_movesToDeadLetterQueue_doesNotScheduleRetry() {
        Job job = Job.builder().id(1L).status(JobStatus.RUNNING).retryCount(3).maxRetries(3)
                .retryPolicy(fastPolicy()).queue(com.platform.common.entity.Queue.builder().id(1L).build())
                .build();

        when(stateMachine.tryTransition(eq(job), any(JobStatus.class), any(), any()))
                .thenAnswer(inv -> {
                    job.setStatus(inv.getArgument(1));
                    return true;
                });

        retryService.handleFailure(job, "still failing");

        assertThat(job.getStatus()).isEqualTo(JobStatus.DEAD_LETTER);
        verify(deadLetterQueueRepository).save(any());
        verify(retryHistoryRepository, never()).save(any());

        var statusCaptor = org.mockito.ArgumentCaptor.forClass(JobStatus.class);
        verify(stateMachine, times(2)).tryTransition(eq(job), statusCaptor.capture(), any(), any());
        assertThat(statusCaptor.getAllValues()).containsExactly(JobStatus.FAILED, JobStatus.DEAD_LETTER);
    }

    @Test
    void illegalInitialTransition_abortsWithoutIncrementingRetryCount() {
        // Job already completed by another process before this failure
        // handling ran — the FAILED transition from COMPLETED is illegal.
        Job job = Job.builder().id(1L).status(JobStatus.COMPLETED).retryCount(0).maxRetries(3).build();
        when(stateMachine.tryTransition(eq(job), eq(JobStatus.FAILED), any(), any())).thenReturn(false);

        retryService.handleFailure(job, "late failure signal");

        assertThat(job.getRetryCount()).isEqualTo(0);
        verify(retryHistoryRepository, never()).save(any());
        verify(deadLetterQueueRepository, never()).save(any());
    }
}
