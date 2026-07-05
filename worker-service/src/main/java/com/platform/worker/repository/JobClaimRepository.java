package com.platform.worker.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * THE core concurrency primitive of the whole platform. Native SQL, not
 * JPQL/Criteria — Hibernate has no portable way to express SKIP LOCKED, and
 * this query is deliberately MySQL-8-specific rather than abstracted behind
 * a database-agnostic layer, because pretending otherwise would hide the
 * fact that switching databases later is a real migration, not a config flag.
 *
 * Two-step claim (SELECT ids FOR UPDATE SKIP LOCKED, then UPDATE by id) is
 * used rather than a single UPDATE ... ORDER BY ... LIMIT, because MySQL's
 * UPDATE statement does not support ORDER BY + LIMIT combined with the
 * FOR UPDATE SKIP LOCKED semantics needed to skip rows other workers hold —
 * SKIP LOCKED is only valid on SELECT. Both statements run in the same
 * REQUIRES_NEW transaction so the row lock from the SELECT is held until
 * the UPDATE commits, closing the gap between "I saw this row as available"
 * and "I marked it as mine".
 *
 * Two enforcement rules live in the SELECT's WHERE clause, both bonus
 * features from the assignment:
 *
 * 1. WORKFLOW DEPENDENCIES: a job with depends_on_job_id set is excluded
 *    unless that upstream job has reached COMPLETED. This is a plain
 *    EXISTS/NOT EXISTS subquery, not a separate pre-check — folding it into
 *    the same indexed scan means dependency-blocked jobs are simply invisible
 *    to the claim query rather than claimed-then-rejected.
 *
 * 2. RATE LIMITING: previously a schema/DTO field (rateLimitPerSec) that
 *    existed but was never enforced anywhere — a real gap, not a stylistic
 *    one, since a configured rate limit that does nothing is worse than no
 *    rate limit (it's a false promise to whoever configured it). Enforced
 *    here via a sliding-window count: count jobs claimed_at within the last
 *    1 second for this queue (across ALL workers, since claimed_at is
 *    shared DB state — this makes the limit correct under horizontal worker
 *    scaling, not just within one worker process), and cap the batch size
 *    so the total claimed-per-second across the whole worker fleet never
 *    exceeds the configured limit. This is a real distributed rate limiter
 *    precisely because it reads shared state rather than an in-memory
 *    per-worker counter, which would undercount the true fleet-wide rate.
 */
@Repository
public class JobClaimRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @SuppressWarnings("unchecked")
    public List<Long> claimNextBatch(Long queueId, int requestedBatchSize, Integer rateLimitPerSec, Long workerId) {
        int effectiveBatchSize = requestedBatchSize;

        if (rateLimitPerSec != null) {
            long claimedInLastSecond = ((Number) entityManager.createNativeQuery(
                    "SELECT COUNT(*) FROM jobs WHERE queue_id = :queueId " +
                    "AND claimed_at >= NOW() - INTERVAL 1 SECOND")
                    .setParameter("queueId", queueId)
                    .getSingleResult()).longValue();

            long remainingCapacity = rateLimitPerSec - claimedInLastSecond;
            if (remainingCapacity <= 0) {
                return List.of(); // fleet-wide rate limit already saturated this window
            }
            effectiveBatchSize = (int) Math.min(effectiveBatchSize, remainingCapacity);
        }

        List<Long> claimableIds = entityManager.createNativeQuery(
                "SELECT j.id FROM jobs j " +
                "WHERE j.queue_id = :queueId AND j.status = 'QUEUED' AND j.next_run_at <= NOW() " +
                "AND (j.depends_on_job_id IS NULL OR EXISTS (" +
                "    SELECT 1 FROM jobs dep WHERE dep.id = j.depends_on_job_id AND dep.status = 'COMPLETED'" +
                ")) " +
                "ORDER BY j.priority DESC, j.next_run_at ASC " +
                "LIMIT :batchSize " +
                "FOR UPDATE SKIP LOCKED")
                .setParameter("queueId", queueId)
                .setParameter("batchSize", effectiveBatchSize)
                .getResultList();

        if (claimableIds.isEmpty()) {
            return List.of();
        }

        entityManager.createNativeQuery(
                "UPDATE jobs SET status = 'CLAIMED', claimed_by_worker_id = :workerId, " +
                "claimed_at = NOW(), version = version + 1 " +
                "WHERE id IN :ids")
                .setParameter("workerId", workerId)
                .setParameter("ids", claimableIds)
                .executeUpdate();

        return claimableIds;
    }
}
