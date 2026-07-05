package com.platform.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * API server / control plane entry point.
 *
 * @EntityScan / @EnableJpaRepositories point explicitly at com.platform.common
 * because entities live in a separate module (common) from this application
 * class's own package — Spring Boot's default component/entity scanning only
 * looks under the package of the @SpringBootApplication class, so without
 * this it would silently find zero entities and fail at startup with a
 * confusing "not a managed type" error.
 *
 * @EnableScheduling powers the abandoned-job reaper (see config/ReaperConfig).
 */
@SpringBootApplication(scanBasePackages = "com.platform.api")
@EntityScan(basePackages = "com.platform.common.entity")
@EnableJpaRepositories(basePackages = {"com.platform.api.repository"})
@EnableScheduling
public class ApiServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(ApiServerApplication.class, args);
    }
}
