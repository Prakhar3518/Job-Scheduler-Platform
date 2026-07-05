package com.platform.worker.handler;

import com.platform.common.entity.Job;

/**
 * Implement one of these per job_type and register it as a Spring bean —
 * JobHandlerRegistry auto-discovers all beans of this type at startup and
 * indexes them by jobType(). This is the extension point real users of this
 * platform would implement (e.g. SendEmailJobHandler, ResizeImageJobHandler)
 * — nothing about the polling/claiming/retry machinery needs to know about
 * individual job types, only this interface.
 */
public interface JobHandler {

    /** Must match Job.jobType exactly (case-sensitive). */
    String jobType();

    /** Do the actual work. Throw any exception to signal failure — the
     *  executor catches Throwable broadly (see JobExecutor) since a
     *  handler author's bug should trigger the retry path, not crash the
     *  worker's thread pool. */
    void handle(Job job) throws Exception;
}
