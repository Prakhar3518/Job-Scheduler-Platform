package com.platform.worker.retry;

import com.platform.common.entity.RetryPolicy;
import org.springframework.stereotype.Component;

/**
 * Pure calculation, no I/O — deliberately a plain component with no
 * repository dependency so it's trivial to unit test exhaustively (see
 * RetryDelayCalculatorTest), which matters because an off-by-one here
 * either hammers a downstream system with immediate retries or leaves jobs
 * sitting far longer than intended.
 */
@Component
public class RetryDelayCalculator {

    /**
     * attemptNumber is 1-indexed (the first retry is attempt 1). Formulas:
     *   FIXED:       baseDelay
     *   LINEAR:      baseDelay * attemptNumber
     *   EXPONENTIAL: baseDelay * multiplier^(attemptNumber - 1)
     * All three are capped at maxDelaySeconds so a runaway exponential
     * curve can never schedule a retry further out than the policy allows.
     */
    public int calculateDelaySeconds(RetryPolicy policy, int attemptNumber) {
        if (attemptNumber < 1) {
            throw new IllegalArgumentException("attemptNumber must be >= 1, was " + attemptNumber);
        }

        double raw = switch (policy.getStrategy()) {
            case FIXED -> policy.getBaseDelaySeconds();
            case LINEAR -> (double) policy.getBaseDelaySeconds() * attemptNumber;
            case EXPONENTIAL -> policy.getBaseDelaySeconds()
                    * Math.pow(policy.getMultiplier().doubleValue(), attemptNumber - 1);
        };

        long capped = Math.min((long) raw, policy.getMaxDelaySeconds());
        return (int) Math.max(capped, 0);
    }
}
