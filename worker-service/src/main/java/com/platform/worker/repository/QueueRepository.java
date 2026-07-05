package com.platform.worker.repository;

import com.platform.common.entity.Queue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface QueueRepository extends JpaRepository<Queue, Long> {

    /** The poller's "what should I even be polling" query — active, enabled,
     *  unpaused queues in this worker's target project, ordered so
     *  higher-priority queues get served first when a worker polls multiple. */
    @Query("SELECT q FROM Queue q WHERE q.project.id = :projectId " +
           "AND q.isEnabled = true AND q.isPaused = false ORDER BY q.priority DESC")
    List<Queue> findActiveQueuesForProject(Long projectId);
}
