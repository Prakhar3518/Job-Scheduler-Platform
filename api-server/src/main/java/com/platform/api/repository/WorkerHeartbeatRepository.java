package com.platform.api.repository;

import com.platform.common.entity.WorkerHeartbeat;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface WorkerHeartbeatRepository extends JpaRepository<WorkerHeartbeat, Long> {

    @Query("SELECT h FROM WorkerHeartbeat h WHERE h.worker.id = :workerId ORDER BY h.heartbeatAt DESC LIMIT 1")
    Optional<WorkerHeartbeat> findLatestForWorker(@Param("workerId") Long workerId);
}
