package com.platform.api.concurrency;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Named-lock based mutex used by scheduled tasks that must run on exactly
 * one api-server instance at a time (ScheduledJobDispatcher,
 * MetricsAggregationService), so their work doesn't double-fire under
 * horizontal scaling.
 *
 * Uses MySQL's GET_LOCK()/RELEASE_LOCK(), which requires no schema changes
 * and releases automatically if the holding connection drops — a custom
 * locks table would need its own cleanup path for that case.
 *
 * GET_LOCK and RELEASE_LOCK are scoped to a physical database connection,
 * not a logical Spring transaction. If acquire and release were separate
 * @Transactional(REQUIRES_NEW) methods, connection pooling could hand each
 * one a different pooled connection, and RELEASE_LOCK would silently no-op
 * on a connection that never held the lock. runIfLocked wraps acquire,
 * task, and release in a single transaction to guarantee they share one
 * connection. There's no separate tryLock()/unlock() pair exposed, so
 * callers can't split them apart by mistake.
 */
@Component
@Slf4j
public class DistributedLock {

    @PersistenceContext
    private EntityManager entityManager;

    /**
     * Runs the given task only if the named lock is acquired with zero wait
     * (GET_LOCK's timeout=0) — if another instance already holds it, this
     * returns immediately without running the task, which is exactly the
     * semantic a scheduled task needs: "if someone else is already doing
     * this tick's work, skip this tick entirely, don't queue up behind them."
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void runIfLocked(String lockName, Runnable task) {
        Object lockResult = entityManager.createNativeQuery("SELECT GET_LOCK(:name, 0)")
                .setParameter("name", lockName)
                .getSingleResult();
        boolean acquired = ((Number) lockResult).intValue() == 1;

        if (!acquired) {
            log.debug("Distributed lock '{}' held by another instance — skipping this tick", lockName);
            return;
        }

        try {
            task.run();
        } finally {
            entityManager.createNativeQuery("SELECT RELEASE_LOCK(:name)")
                    .setParameter("name", lockName)
                    .getSingleResult();
        }
    }
}
