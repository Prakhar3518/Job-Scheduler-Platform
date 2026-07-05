package com.platform.worker.core;

import com.platform.common.entity.Worker;
import com.platform.common.enums.WorkerStatus;
import com.platform.worker.repository.ProjectRepository;
import com.platform.worker.repository.QueueRepository;
import com.platform.worker.repository.WorkerRepository;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * One Worker DB row per worker-service process instance, created at startup
 * and updated (not deleted) at shutdown — its final state (OFFLINE,
 * stopped_at set) stays visible in the dashboard's Worker Status page as
 * history, rather than vanishing the moment a worker stops, which would
 * make "which worker crashed and when" impossible to answer after the fact.
 *
 * Uses getReferenceById(), not a builder-constructed entity, to attach the
 * project/queue associations — getReferenceById returns a lazy Hibernate
 * proxy that only carries the id, which is exactly what's needed to set a
 * foreign key without an unnecessary SELECT. Constructing a "fake" Project
 * via Project.builder().id(x).build() instead would make Hibernate treat it
 * as a transient (unsaved) entity and throw TransientPropertyValueException
 * on save — a mistake worth documenting since it's an easy one to make.
 */
@Component
@Slf4j
public class WorkerIdentity {

    private final WorkerRepository workerRepository;
    private final ProjectRepository projectRepository;
    private final QueueRepository queueRepository;
    private final Long projectId;
    private final Long queueId; // null = polls all queues in the project
    private final String workerName;
    private final int concurrency;

    @Getter
    private Long workerId;

    public WorkerIdentity(
            WorkerRepository workerRepository,
            ProjectRepository projectRepository,
            QueueRepository queueRepository,
            @Value("${worker.instance-name}") String workerName,
            @Value("${worker.target-project-id}") Long projectId,
            @Value("${worker.target-queue-id:#{null}}") Long queueId,
            @Value("${worker.execution-pool.max-size:8}") int concurrency) {
        this.workerRepository = workerRepository;
        this.projectRepository = projectRepository;
        this.queueRepository = queueRepository;
        this.workerName = workerName;
        this.projectId = projectId;
        this.queueId = queueId;
        this.concurrency = concurrency;
    }

    @PostConstruct
    @Transactional
    public void register() {
        Worker worker = Worker.builder()
                .workerName(workerName)
                .project(projectRepository.getReferenceById(projectId))
                .status(WorkerStatus.IDLE)
                .concurrency(concurrency)
                .startedAt(LocalDateTime.now())
                .build();
        if (queueId != null) {
            worker.setQueue(queueRepository.getReferenceById(queueId));
        }
        workerRepository.save(worker);
        this.workerId = worker.getId();
        log.info("Worker '{}' registered with id={}, targeting project={}, queue={}",
                workerName, workerId, projectId, queueId == null ? "ALL" : queueId);
    }

    @PreDestroy
    @Transactional
    public void deregister() {
        if (workerId == null) return;
        workerRepository.findById(workerId).ifPresent(w -> {
            w.setStatus(WorkerStatus.OFFLINE);
            w.setStoppedAt(LocalDateTime.now());
            workerRepository.save(w);
        });
        log.info("Worker '{}' (id={}) deregistered", workerName, workerId);
    }
}
