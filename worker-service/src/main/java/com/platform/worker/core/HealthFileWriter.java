package com.platform.worker.core;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * worker-service has no spring-boot-starter-web dependency — it's a pure
 * polling process with no HTTP port for a traditional Spring Actuator
 * healthcheck. Rather than add a web server to expose one endpoint,
 * liveness is expressed as a file mtime, checked by Docker's HEALTHCHECK
 * via a `find -mmin` shell test (see the Dockerfile in this module).
 */
@Component
@Slf4j
public class HealthFileWriter {

    private static final Path HEALTH_FILE = Path.of("/tmp/worker-alive");

    @Scheduled(fixedDelayString = "${worker.poll-interval-ms:1000}")
    public void touch() {
        try {
            Files.writeString(HEALTH_FILE, Long.toString(System.currentTimeMillis()));
        } catch (IOException e) {
            log.warn("Failed to write liveness file — this only affects the Docker healthcheck, not job processing", e);
        }
    }
}
