package com.platform.common.enums;

/** Mirrors `workers.status` ENUM. DRAINING = shutting down gracefully, finishing in-flight jobs, claiming none new. */
public enum WorkerStatus {
    IDLE,
    BUSY,
    DRAINING,
    OFFLINE
}
