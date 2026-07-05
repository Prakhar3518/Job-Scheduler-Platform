package com.platform.common.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "retry_history", uniqueConstraints = @UniqueConstraint(columnNames = {"job_id", "attempt_number"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RetryHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    private Job job;

    @Column(name = "attempt_number", nullable = false)
    private Integer attemptNumber;

    @Column(name = "failure_reason", length = 1000)
    private String failureReason;

    @Column(name = "delay_applied_seconds", nullable = false)
    private Integer delayAppliedSeconds;

    @CreationTimestamp
    @Column(name = "retried_at", nullable = false, updatable = false)
    private LocalDateTime retriedAt;
}
