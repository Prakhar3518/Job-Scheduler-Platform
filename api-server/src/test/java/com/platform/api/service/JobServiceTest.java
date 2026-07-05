package com.platform.api.service;

import com.platform.api.dto.JobCreateRequest;
import com.platform.api.dto.JobResponse;
import com.platform.api.exception.ApiException;
import com.platform.api.mapper.JobMapper;
import com.platform.api.repository.JobRepository;
import com.platform.api.repository.QueueRepository;
import com.platform.api.repository.RetryPolicyRepository;
import com.platform.api.repository.ScheduledJobRepository;
import com.platform.common.entity.Job;
import com.platform.common.entity.Queue;
import com.platform.common.enums.JobKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobServiceTest {

    @Mock private JobRepository jobRepository;
    @Mock private QueueRepository queueRepository;
    @Mock private RetryPolicyRepository retryPolicyRepository;
    @Mock private ScheduledJobRepository scheduledJobRepository;
    @Mock private JobMapper jobMapper;
    @Mock private JobStateMachine jobStateMachine;

    @InjectMocks
    private JobService jobService;

    private Queue enabledQueue() {
        return Queue.builder().id(1L).name("emails").isEnabled(true).build();
    }

    @Test
    void submittingWithExistingIdempotencyKey_returnsExistingJob_doesNotCreateNew() {
        Queue queue = enabledQueue();
        Job existingJob = Job.builder().id(99L).build();
        JobResponse existingResponse = mock(JobResponse.class);

        when(queueRepository.findByIdAndProjectId(1L, 10L)).thenReturn(Optional.of(queue));
        when(jobRepository.findByQueueIdAndIdempotencyKey(1L, "order-123")).thenReturn(Optional.of(existingJob));
        when(jobMapper.toResponse(existingJob)).thenReturn(existingResponse);

        JobCreateRequest request = new JobCreateRequest(
                "send_email", Map.of("to", "a@test.com"), null, JobKind.IMMEDIATE,
                null, null, null, null, null, "order-123", null, null, null, null);

        Object result = jobService.create(1L, 10L, 1L, request);

        assertThat(result).isEqualTo(existingResponse);
        verify(jobRepository, never()).save(any());
    }

    @Test
    void rejectsSubmissionToDisabledQueue() {
        Queue disabledQueue = Queue.builder().id(1L).name("emails").isEnabled(false).build();
        when(queueRepository.findByIdAndProjectId(1L, 10L)).thenReturn(Optional.of(disabledQueue));

        JobCreateRequest request = new JobCreateRequest(
                "send_email", Map.of(), null, JobKind.IMMEDIATE,
                null, null, null, null, null, null, null, null, null, null);

        assertThatThrownBy(() -> jobService.create(1L, 10L, 1L, request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("disabled");
    }

    @Test
    void delayedJobWithoutDelaySeconds_throwsValidationError() {
        Queue queue = enabledQueue();
        when(queueRepository.findByIdAndProjectId(1L, 10L)).thenReturn(Optional.of(queue));

        JobCreateRequest request = new JobCreateRequest(
                "send_email", Map.of(), null, JobKind.DELAYED,
                null /* missing delaySeconds */, null, null, null, null, null, null, null, null, null);

        assertThatThrownBy(() -> jobService.create(1L, 10L, 1L, request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("delaySeconds");
    }

    @Test
    void recurringJobWithInvalidCron_throwsValidationError() {
        Queue queue = enabledQueue();
        when(queueRepository.findByIdAndProjectId(1L, 10L)).thenReturn(Optional.of(queue));

        JobCreateRequest request = new JobCreateRequest(
                "send_email", Map.of(), null, JobKind.RECURRING,
                null, null, "not a valid cron", null, null, null, null, null, null, null);

        assertThatThrownBy(() -> jobService.create(1L, 10L, 1L, request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("cron");
    }

    @Test
    void scheduledJobWithoutTimestamp_throwsValidationError() {
        Queue queue = enabledQueue();
        when(queueRepository.findByIdAndProjectId(1L, 10L)).thenReturn(Optional.of(queue));

        JobCreateRequest request = new JobCreateRequest(
                "send_email", Map.of(), null, JobKind.SCHEDULED,
                null, null /* missing scheduledAt */, null, null, null, null, null, null, null, null);

        assertThatThrownBy(() -> jobService.create(1L, 10L, 1L, request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("scheduledAt");
    }
}
