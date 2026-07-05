package com.platform.common.enums;

/** Mirrors `retry_policies.strategy` ENUM. Delay calculation lives in RetryDelayCalculator (worker-service), not here. */
public enum RetryStrategy {
    FIXED,
    LINEAR,
    EXPONENTIAL
}
