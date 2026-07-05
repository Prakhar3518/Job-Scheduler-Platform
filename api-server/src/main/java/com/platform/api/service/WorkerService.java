package com.platform.api.service;

import com.platform.api.dto.PageResponse;
import com.platform.api.dto.WorkerResponse;
import com.platform.api.mapper.WorkerMapper;
import com.platform.api.repository.WorkerHeartbeatRepository;
import com.platform.api.repository.WorkerRepository;
import com.platform.common.entity.Worker;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WorkerService {

    private final WorkerRepository workerRepository;
    private final WorkerHeartbeatRepository heartbeatRepository;
    private final WorkerMapper workerMapper;

    public PageResponse<WorkerResponse> list(Long projectId, Pageable pageable) {
        Page<Worker> page = workerRepository.findByProjectId(projectId, pageable);
        return PageResponse.from(page, this::toResponseWithHeartbeat);
    }

    /**
     * lastHeartbeatAt is deliberately fetched per-worker here rather than
     * joined into the main query — worker lists are small (tens, not
     * thousands, of rows per project) and this keeps the WorkerMapper's
     * MapStruct-generated code simple. This would need revisiting (a single
     * batched query) if worker counts ever grew large enough for N+1 to
     * matter — flagged rather than silently assumed fine at any scale.
     */
    private WorkerResponse toResponseWithHeartbeat(Worker worker) {
        WorkerResponse base = workerMapper.toResponse(worker);
        var lastHeartbeat = heartbeatRepository.findLatestForWorker(worker.getId());
        return new WorkerResponse(
                base.id(), base.workerName(), base.queueId(), base.projectId(), base.status(),
                base.concurrency(), base.startedAt(), base.stoppedAt(),
                lastHeartbeat.map(h -> h.getHeartbeatAt()).orElse(null));
    }
}
