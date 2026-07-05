package com.platform.api.repository;

import com.platform.common.entity.DeadLetterQueueEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DeadLetterQueueRepository extends JpaRepository<DeadLetterQueueEntry, Long> {
    Optional<DeadLetterQueueEntry> findByJobId(Long jobId);
    Page<DeadLetterQueueEntry> findByQueueIdAndResolved(Long queueId, Boolean resolved, Pageable pageable);
}
