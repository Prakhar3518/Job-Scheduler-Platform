package com.platform.common.entity;

import com.platform.common.enums.JobKind;
import com.platform.common.enums.JobStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Core job entity — maps to the `jobs` table.
 *
 * Concurrency note: {@code @Version} backs an optimistic-lock safety net used
 * for post-claim mutations (heartbeat-driven updates, manual admin edits).
 * It is NOT how jobs are claimed — claiming uses a native
 * {@code SELECT ... FOR UPDATE SKIP LOCKED} query (see JobClaimRepository in
 * worker-service) specifically because optimistic retry storms under high
 * worker contention would hurt throughput far more than pessimistic row locks
 * held for the few milliseconds a claim UPDATE takes.
 *
 * payload/metadata are mapped as native JSON via Hibernate 6's JdbcTypeCode —
 * NOT as a serialized String — so the column stays genuinely queryable
 * (JSON_EXTRACT etc.) from raw SQL/admin tooling, not just from JPA.
 */
@Entity
@Table(name = "jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Job {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "queue_id", nullable = false)
    private Queue queue;

    @Column(name = "job_type", nullable = false, length = 150)
    private String jobType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", nullable = false)
    private Map<String, Object> payload;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata")
    private Map<String, Object> metadata;

    @Column(name = "idempotency_key")
    private String idempotencyKey;

    @Column(name = "priority", nullable = false)
    @Builder.Default
    private Short priority = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private JobStatus status = JobStatus.QUEUED;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_kind", nullable = false, length = 20)
    @Builder.Default
    private JobKind jobKind = JobKind.IMMEDIATE;

    @Column(name = "next_run_at", nullable = false)
    private LocalDateTime nextRunAt;

    @Column(name = "timeout_seconds", nullable = false)
    @Builder.Default
    private Integer timeoutSeconds = 300;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "retry_policy_id")
    private RetryPolicy retryPolicy;

    @Column(name = "max_retries", nullable = false)
    @Builder.Default
    private Integer maxRetries = 3;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "batch_id")
    private Long batchId;

    /** Workflow dependency — this job is not claimable until the
     *  referenced job reaches COMPLETED. See JobClaimRepository for
     *  enforcement; this field is otherwise inert data. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "depends_on_job_id")
    private Job dependsOn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "claimed_by_worker_id")
    private Worker claimedByWorker;

    @Column(name = "claimed_at")
    private LocalDateTime claimedAt;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /** Optimistic lock — see class-level javadoc for why this is a secondary
     *  safety net and not the primary claim mechanism. */
    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
