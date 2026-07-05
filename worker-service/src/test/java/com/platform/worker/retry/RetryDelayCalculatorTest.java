package com.platform.worker.retry;

import com.platform.common.entity.RetryPolicy;
import com.platform.common.enums.RetryStrategy;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RetryDelayCalculatorTest {

    private final RetryDelayCalculator calculator = new RetryDelayCalculator();

    private RetryPolicy policy(RetryStrategy strategy, int base, int max, String multiplier) {
        return RetryPolicy.builder()
                .strategy(strategy).baseDelaySeconds(base).maxDelaySeconds(max)
                .multiplier(new BigDecimal(multiplier)).maxRetries(10).build();
    }

    @Test
    void fixedStrategyReturnsSameDelayEveryAttempt() {
        RetryPolicy p = policy(RetryStrategy.FIXED, 10, 3600, "2.00");

        assertThat(calculator.calculateDelaySeconds(p, 1)).isEqualTo(10);
        assertThat(calculator.calculateDelaySeconds(p, 5)).isEqualTo(10);
    }

    @Test
    void linearStrategyScalesWithAttemptNumber() {
        RetryPolicy p = policy(RetryStrategy.LINEAR, 10, 3600, "2.00");

        assertThat(calculator.calculateDelaySeconds(p, 1)).isEqualTo(10);
        assertThat(calculator.calculateDelaySeconds(p, 3)).isEqualTo(30);
    }

    @Test
    void exponentialStrategyDoublesEachAttempt() {
        RetryPolicy p = policy(RetryStrategy.EXPONENTIAL, 5, 3600, "2.00");

        assertThat(calculator.calculateDelaySeconds(p, 1)).isEqualTo(5);   // 5 * 2^0
        assertThat(calculator.calculateDelaySeconds(p, 2)).isEqualTo(10);  // 5 * 2^1
        assertThat(calculator.calculateDelaySeconds(p, 3)).isEqualTo(20);  // 5 * 2^2
        assertThat(calculator.calculateDelaySeconds(p, 4)).isEqualTo(40);  // 5 * 2^3
    }

    @Test
    void exponentialStrategyIsCappedAtMaxDelay() {
        RetryPolicy p = policy(RetryStrategy.EXPONENTIAL, 5, 60, "2.00");

        // Uncapped this would be 5 * 2^9 = 2560 — must be capped at 60.
        assertThat(calculator.calculateDelaySeconds(p, 10)).isEqualTo(60);
    }

    @Test
    void linearStrategyIsAlsoCapped() {
        RetryPolicy p = policy(RetryStrategy.LINEAR, 100, 250, "2.00");

        // Uncapped this would be 100 * 5 = 500 — must be capped at 250.
        assertThat(calculator.calculateDelaySeconds(p, 5)).isEqualTo(250);
    }

    @Test
    void rejectsZeroOrNegativeAttemptNumber() {
        RetryPolicy p = policy(RetryStrategy.FIXED, 10, 3600, "2.00");

        assertThatThrownBy(() -> calculator.calculateDelaySeconds(p, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
