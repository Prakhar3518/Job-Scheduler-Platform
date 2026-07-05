package com.platform.common.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "queues")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Queue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "max_concurrency", nullable = false)
    @Builder.Default
    private Integer maxConcurrency = 5;

    @Column(name = "rate_limit_per_sec")
    private Integer rateLimitPerSec;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "default_retry_policy_id")
    private RetryPolicy defaultRetryPolicy;

    @Column(nullable = false)
    @Builder.Default
    private Short priority = 0;

    @Column(name = "is_paused", nullable = false)
    @Builder.Default
    private Boolean isPaused = false;

    @Column(name = "is_enabled", nullable = false)
    @Builder.Default
    private Boolean isEnabled = true;

    /** Optimistic lock — queue config edits (pause/resume, concurrency changes)
     *  come from dashboard admins, low contention, so optimistic locking here
     *  (unlike job claiming) is the right tool, not overkill. */
    @Version
    @Column(nullable = false)
    private Integer version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
