package com.platform.worker.repository;

import com.platform.common.entity.DeadLetterQueueEntry;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeadLetterQueueRepository extends JpaRepository<DeadLetterQueueEntry, Long> {
}
