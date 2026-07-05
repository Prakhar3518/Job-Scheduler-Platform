package com.platform.api.service;

import com.platform.api.dto.QueueConfigUpdateRequest;
import com.platform.api.exception.StaleUpdateException;
import com.platform.api.mapper.QueueMapper;
import com.platform.api.repository.JobRepository;
import com.platform.api.repository.ProjectRepository;
import com.platform.api.repository.QueueRepository;
import com.platform.api.repository.RetryPolicyRepository;
import com.platform.common.entity.Project;
import com.platform.common.entity.Queue;
import com.platform.common.enums.JobStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QueueServiceTest {

    @Mock private QueueRepository queueRepository;
    @Mock private ProjectRepository projectRepository;
    @Mock private RetryPolicyRepository retryPolicyRepository;
    @Mock private JobRepository jobRepository;
    @Mock private QueueMapper queueMapper;

    @InjectMocks
    private QueueService queueService;

    @Test
    void updateConfigWithStaleVersion_isRejectedBeforeAnyMutation() {
        Queue existing = Queue.builder().id(1L).version(3).maxConcurrency(5).build();
        when(queueRepository.findByIdAndProjectId(1L, 100L)).thenReturn(Optional.of(existing));

        QueueConfigUpdateRequest staleRequest = new QueueConfigUpdateRequest(10, null, null, (short) 0, 2 /* stale */);

        assertThatThrownBy(() -> queueService.updateConfig(100L, 1L, staleRequest))
                .isInstanceOf(StaleUpdateException.class);

        // The critical assertion: maxConcurrency must NOT have been mutated
        // on the entity before the version check threw. If someone reorders
        // the service method to mutate-then-check, this catches it even
        // though the exception type alone wouldn't.
        assertThat(existing.getMaxConcurrency()).isEqualTo(5);
    }

    @Test
    void updateConfigWithMatchingVersion_succeeds() {
        Queue existing = Queue.builder().id(1L).version(3).maxConcurrency(5).priority((short) 0).build();
        when(queueRepository.findByIdAndProjectId(1L, 100L)).thenReturn(Optional.of(existing));
        when(queueMapper.toResponse(any())).thenAnswer(inv -> inv.getArgument(0));

        QueueConfigUpdateRequest matchingRequest = new QueueConfigUpdateRequest(20, 50, null, (short) 5, 3);

        queueService.updateConfig(100L, 1L, matchingRequest);

        assertThat(existing.getMaxConcurrency()).isEqualTo(20);
        assertThat(existing.getRateLimitPerSec()).isEqualTo(50);
        assertThat(existing.getPriority()).isEqualTo((short) 5);
    }

    @Test
    void pauseUsesThePessimisticLockRepositoryMethod_notTheOptimisticOne() {
        Queue existing = Queue.builder().id(1L).isPaused(false).build();
        when(queueRepository.findByIdAndProjectIdForUpdate(1L, 100L)).thenReturn(Optional.of(existing));
        when(queueMapper.toResponse(any())).thenAnswer(inv -> inv.getArgument(0));

        queueService.setPaused(100L, 1L, true);

        assertThat(existing.getIsPaused()).isTrue();
        // Verifying we used the FOR-UPDATE method and never touched the
        // plain findByIdAndProjectId for this operation — mixing the two
        // lock strategies for the same field would defeat the point of
        // choosing pessimistic locking for pause/resume in the first place.
        verify(queueRepository, never()).findByIdAndProjectId(any(), any());
    }

    @Test
    void statsAggregatesEnumBucketsCorrectly() {
        Queue queue = Queue.builder().id(1L).build();
        Project project = Project.builder().id(100L).build();
        // Not wiring findOrThrow's project scoping fully here; testing the
        // aggregation math in isolation is the point of this test.
        when(queueRepository.findByIdAndProjectId(1L, 100L)).thenReturn(Optional.of(queue));
        when(jobRepository.countByStatusForQueue(1L)).thenReturn(List.of(
                statusCount(JobStatus.QUEUED, 5),
                statusCount(JobStatus.SCHEDULED, 2),
                statusCount(JobStatus.RUNNING, 3),
                statusCount(JobStatus.FAILED, 1),
                statusCount(JobStatus.RETRY, 4),
                statusCount(JobStatus.COMPLETED, 100),
                statusCount(JobStatus.DEAD_LETTER, 7)
        ));

        var stats = queueService.getStats(100L, 1L);

        assertThat(stats.pending()).isEqualTo(7);   // QUEUED + SCHEDULED
        assertThat(stats.running()).isEqualTo(3);   // CLAIMED(0) + RUNNING
        assertThat(stats.failed()).isEqualTo(5);    // FAILED + RETRY
        assertThat(stats.completed()).isEqualTo(100);
        assertThat(stats.deadLettered()).isEqualTo(7);
        assertThat(stats.total()).isEqualTo(7 + 3 + 5 + 100 + 7);
    }

    private JobRepository.StatusCount statusCount(JobStatus status, long count) {
        return new JobRepository.StatusCount() {
            public JobStatus getStatus() { return status; }
            public long getCount() { return count; }
        };
    }
}
