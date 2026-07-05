package com.platform.common.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Represents a recurring (cron) or one-off future job "template" that the
 * ScheduledJobDispatatcher materializes into real `jobs` rows when due.
 * Keeping this as a separate table — rather than jamming cron logic into
 * `jobs` itself — means the hot claim-query path (idx_jobs_claim) never has
 * to reason about "is this job kind due yet via cron computation", only
 * "is next_run_at <= now", which is a much cheaper index scan.
 */
@Entity
@Table(name = "scheduled_jobs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScheduledJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "queue_id", nullable = false)
    private Queue queue;

    @Column(name = "job_type", nullable = false, length = 150)
    private String jobType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload_template", nullable = false)
    private Map<String, Object> payloadTemplate;

    @Column(name = "cron_expression", length = 100)
    private String cronExpression; // null for one-off delayed/scheduled entries

    @Column(name = "next_fire_at", nullable = false)
    private LocalDateTime nextFireAt;

    @Column(name = "is_recurring", nullable = false)
    @Builder.Default
    private Boolean isRecurring = false;

    @Column(name = "is_enabled", nullable = false)
    @Builder.Default
    private Boolean isEnabled = true;

    @Column(name = "last_fired_at")
    private LocalDateTime lastFiredAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
