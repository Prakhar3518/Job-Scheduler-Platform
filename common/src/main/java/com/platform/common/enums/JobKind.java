package com.platform.common.enums;

/** Mirrors `jobs.job_kind` ENUM. Determines how next_run_at is computed at creation time. */
public enum JobKind {
    IMMEDIATE,
    DELAYED,
    SCHEDULED,
    RECURRING,
    BATCH
}
