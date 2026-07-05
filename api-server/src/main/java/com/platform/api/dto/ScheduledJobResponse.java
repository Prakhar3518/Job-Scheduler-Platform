package com.platform.api.dto;

import java.time.LocalDateTime;
import java.util.Map;

/** Returned when creating a RECURRING job — there is no single Job row to
 *  return at creation time, only the cron template that will materialize
 *  Job rows on each tick (see ScheduledJobDispatcher). Kept as a distinct
 *  type from JobResponse rather than force-fitting a null-heavy JobResponse,
 *  since the two genuinely represent different things: one is a job
 *  instance, the other is a job factory. */
public record ScheduledJobResponse(
        Long id,
        Long queueId,
        String jobType,
        Map<String, Object> payloadTemplate,
        String cronExpression,
        LocalDateTime nextFireAt,
        Boolean isEnabled,
        LocalDateTime createdAt
) {}
