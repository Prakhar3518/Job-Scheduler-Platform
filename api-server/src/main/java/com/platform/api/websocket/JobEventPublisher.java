package com.platform.api.websocket;

import com.platform.common.entity.Job;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Called from JobStateMachine.transition() so every status change
 * automatically pushes an update — no controller/service anywhere needs to
 * remember to call this separately, which is what "live updates" actually
 * requires: if publishing were opt-in per call site, it's guaranteed some
 * code path eventually forgets it.
 *
 * Topic is scoped per-project (/topic/projects/{id}/jobs), not global —
 * a dashboard client only subscribes to the project it's currently viewing,
 * so this avoids broadcasting every tenant's job activity to every
 * connected client regardless of what they're looking at.
 */
@Component
@RequiredArgsConstructor
public class JobEventPublisher {

    private final SimpMessagingTemplate messagingTemplate;

    public void publishStatusChange(Job job) {
        Long projectId = job.getQueue().getProject().getId();
        messagingTemplate.convertAndSend(
                "/topic/projects/" + projectId + "/jobs",
                Map.of(
                        "jobId", job.getId(),
                        "queueId", job.getQueue().getId(),
                        "status", job.getStatus().name(),
                        "updatedAt", job.getUpdatedAt() != null ? job.getUpdatedAt().toString() : ""
                ));
    }
}
