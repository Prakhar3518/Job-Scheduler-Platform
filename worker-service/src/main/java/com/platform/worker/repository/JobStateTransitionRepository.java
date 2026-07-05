package com.platform.worker.repository;

import com.platform.common.entity.JobStateTransition;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobStateTransitionRepository extends JpaRepository<JobStateTransition, Long> {
}
