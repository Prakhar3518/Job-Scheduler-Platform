package com.platform.api.repository;

import com.platform.common.entity.JobStateTransition;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobStateTransitionRepository extends JpaRepository<JobStateTransition, Long> {
    Page<JobStateTransition> findByJobIdOrderByTransitionedAtDesc(Long jobId, Pageable pageable);
}
