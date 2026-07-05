package com.platform.api.repository;

import com.platform.common.entity.Queue;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface QueueRepository extends JpaRepository<Queue, Long> {

    Optional<Queue> findByIdAndProjectId(Long id, Long projectId);

    boolean existsByProjectIdAndName(Long projectId, String name);

    Page<Queue> findByProjectId(Long projectId, Pageable pageable);

    /**
     * Pessimistic read lock used specifically by pause/resume/enable/disable
     * operations — NOT by the optimistic @Version path used for general
     * config edits (concurrency/rate-limit changes go through the normal
     * @Version-checked save). Pause/resume is a boolean flip that admins
     * might click twice in quick succession (double-click on a dashboard
     * button); PESSIMISTIC_WRITE here means the second request blocks
     * briefly and reads the already-updated value, rather than racing and
     * potentially undoing the first click's effect via a stale in-memory copy.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT q FROM Queue q WHERE q.id = :id AND q.project.id = :projectId")
    Optional<Queue> findByIdAndProjectIdForUpdate(@Param("id") Long id, @Param("projectId") Long projectId);
}
