package com.platform.worker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Worker service entry point — the data plane. The job execution thread
 * pool (see config/WorkerExecutorConfig) is a plain ThreadPoolExecutor
 * invoked directly via submit(), not Spring's @Async, so no @EnableAsync
 * is needed here. @EnableScheduling drives the polling loop and heartbeat
 * publisher.
 */
@SpringBootApplication(scanBasePackages = "com.platform.worker")
@EntityScan(basePackages = "com.platform.common.entity")
@EnableJpaRepositories(basePackages = {"com.platform.worker"})
@EnableScheduling
public class WorkerServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(WorkerServiceApplication.class, args);
    }
}
