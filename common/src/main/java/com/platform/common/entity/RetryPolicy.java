package com.platform.common.entity;

import com.platform.common.enums.RetryStrategy;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "retry_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RetryPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private RetryStrategy strategy = RetryStrategy.EXPONENTIAL;

    @Column(name = "base_delay_seconds", nullable = false)
    @Builder.Default
    private Integer baseDelaySeconds = 5;

    @Column(name = "max_delay_seconds", nullable = false)
    @Builder.Default
    private Integer maxDelaySeconds = 3600;

    @Column(nullable = false, precision = 4, scale = 2)
    @Builder.Default
    private BigDecimal multiplier = new BigDecimal("2.00");

    @Column(name = "max_retries", nullable = false)
    @Builder.Default
    private Integer maxRetries = 3;
}
