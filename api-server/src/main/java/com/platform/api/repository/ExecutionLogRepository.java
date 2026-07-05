package com.platform.api.repository;

import com.platform.common.entity.ExecutionLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExecutionLogRepository extends JpaRepository<ExecutionLog, Long> {
    Page<ExecutionLog> findByJobIdOrderByStartedAtDesc(Long jobId, Pageable pageable);
}
