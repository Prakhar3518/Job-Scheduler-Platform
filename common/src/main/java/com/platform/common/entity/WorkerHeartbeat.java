package com.platform.common.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "worker_heartbeats")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkerHeartbeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "worker_id", nullable = false)
    private Worker worker;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id")
    private Job job;

    @CreationTimestamp
    @Column(name = "heartbeat_at", nullable = false, updatable = false)
    private LocalDateTime heartbeatAt;

    @Column(name = "cpu_load", precision = 5, scale = 2)
    private BigDecimal cpuLoad;

    @Column(name = "memory_mb")
    private Integer memoryMb;
}
