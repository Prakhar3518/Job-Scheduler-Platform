package com.platform.common.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** One row per (queue, 1-minute bucket). Pre-aggregated rather than
 *  computed on-the-fly from execution_logs at read time — the dashboard's
 *  Metrics page needs to render trend charts over potentially weeks of
 *  history, and re-scanning raw execution_logs for every chart render
 *  would get slower as the system accumulates more history, which is
 *  exactly backwards for a metrics page that gets viewed more often as
 *  the system matures. */
@Entity
@Table(name = "metrics", uniqueConstraints = @UniqueConstraint(columnNames = {"queue_id", "bucket_start"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Metric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "queue_id", nullable = false)
    private Queue queue;

    @Column(name = "bucket_start", nullable = false)
    private LocalDateTime bucketStart;

    @Column(name = "jobs_completed", nullable = false)
    @Builder.Default
    private Integer jobsCompleted = 0;

    @Column(name = "jobs_failed", nullable = false)
    @Builder.Default
    private Integer jobsFailed = 0;

    @Column(name = "jobs_retried", nullable = false)
    @Builder.Default
    private Integer jobsRetried = 0;

    @Column(name = "avg_duration_ms")
    private Integer avgDurationMs;

    @Column(name = "avg_queue_latency_ms")
    private Integer avgQueueLatencyMs;
}
