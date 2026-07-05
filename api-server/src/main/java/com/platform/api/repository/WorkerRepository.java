package com.platform.api.repository;

import com.platform.common.entity.Worker;
import com.platform.common.enums.WorkerStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WorkerRepository extends JpaRepository<Worker, Long> {
    Page<Worker> findByProjectId(Long projectId, Pageable pageable);
    List<Worker> findByProjectIdAndStatus(Long projectId, WorkerStatus status);
    long countByProjectIdAndStatus(Long projectId, WorkerStatus status);
}
