package com.platform.worker.handler;

import com.platform.common.entity.Job;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Reference/example handler so the platform is runnable out of the box
 * without requiring a real integration to be wired first. Matches jobType
 * "log_message" — a real deployment would remove this and add its own
 * handlers (send_email, resize_image, generate_report, etc.), each as its
 * own @Component implementing JobHandler.
 */
@Component
@Slf4j
public class LoggingJobHandler implements JobHandler {

    @Override
    public String jobType() {
        return "log_message";
    }

    @Override
    public void handle(Job job) {
        log.info("Executing job {} (type={}): payload={}", job.getId(), job.getJobType(), job.getPayload());
    }
}
