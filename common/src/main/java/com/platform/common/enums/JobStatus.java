package com.platform.common.enums;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Job lifecycle states. Values must stay in sync with the `status` ENUM
 * column in the `jobs` table (see schema.sql) — Hibernate maps this with
 * {@code @Enumerated(EnumType.STRING)}, never ORDINAL, so column values are
 * human-readable and reordering this enum can never corrupt data.
 *
 * The legal-transition map is the single source of truth for what state
 * changes are allowed. {@code JobStateMachine} (api-server / worker-service)
 * consults this before writing any status change — no code path is allowed
 * to call {@code job.setStatus(...)} directly outside that class.
 */
public enum JobStatus {
    QUEUED,
    SCHEDULED,
    CLAIMED,
    RUNNING,
    COMPLETED,
    FAILED,
    RETRY,
    DEAD_LETTER,
    CANCELLED;

    private static final Map<JobStatus, Set<JobStatus>> LEGAL_TRANSITIONS = Map.of(
            SCHEDULED,   EnumSet.of(QUEUED, CANCELLED),
            QUEUED,      EnumSet.of(CLAIMED, CANCELLED),
            CLAIMED,     EnumSet.of(RUNNING, QUEUED),           // QUEUED = claim lost to reaper/timeout
            RUNNING,     EnumSet.of(COMPLETED, FAILED),
            FAILED,      EnumSet.of(RETRY, DEAD_LETTER),
            RETRY,       EnumSet.of(QUEUED),
            COMPLETED,   EnumSet.noneOf(JobStatus.class),        // terminal
            DEAD_LETTER, EnumSet.noneOf(JobStatus.class),        // terminal (until manually retried -> QUEUED, handled explicitly in DLQ service)
            CANCELLED,   EnumSet.noneOf(JobStatus.class)         // terminal
    );

    public boolean canTransitionTo(JobStatus target) {
        return LEGAL_TRANSITIONS.getOrDefault(this, Set.of()).contains(target);
    }

    public boolean isTerminal() {
        return LEGAL_TRANSITIONS.get(this).isEmpty();
    }
}
