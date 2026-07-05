package com.platform.worker.handler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
@Slf4j
public class JobHandlerRegistry {

    private final Map<String, JobHandler> handlersByType;

    public JobHandlerRegistry(List<JobHandler> handlers) {
        this.handlersByType = handlers.stream()
                .collect(Collectors.toMap(JobHandler::jobType, h -> h));
        log.info("Registered {} job handler(s): {}", handlersByType.size(), handlersByType.keySet());
    }

    public Optional<JobHandler> find(String jobType) {
        return Optional.ofNullable(handlersByType.get(jobType));
    }
}
