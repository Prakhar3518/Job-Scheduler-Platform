package com.platform.common.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/** Named *Entry to avoid colliding with the conceptual "dead letter queue"
 *  term used throughout the codebase/docs — this class maps to one row per
 *  dead-lettered job in the `dead_letter_queue` table. */
@Entity
@Table(name = "dead_letter_queue")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeadLetterQueueEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false, unique = true)
    private Job job;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "queue_id", nullable = false)
    private Queue queue;

    @Column(name = "final_error", length = 2000)
    private String finalError;

    @Column(name = "total_attempts", nullable = false)
    private Integer totalAttempts;

    @CreationTimestamp
    @Column(name = "moved_at", nullable = false, updatable = false)
    private LocalDateTime movedAt;

    @Column(nullable = false)
    @Builder.Default
    private Boolean resolved = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolved_action", length = 20)
    private ResolvedAction resolvedAction;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    public enum ResolvedAction { RETRIED, DELETED }
}
