package com.shu.gateway.circuitbreaker;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

class CircuitBreakerTest {

    private final AtomicLong now = new AtomicLong(1_000);
    private final CircuitBreaker breaker = new CircuitBreaker(
            new CircuitBreakerConfig(4, 2, 50, 1_000), now::get);

    @Test
    void opensWhenFailureRateReachesThreshold() {
        assertThat(breaker.tryAcquire().allowed()).isTrue();
        breaker.onFailure();
        assertThat(breaker.tryAcquire().allowed()).isTrue();
        breaker.onFailure();

        CircuitBreaker.AcquireResult denied = breaker.tryAcquire();
        assertThat(denied.allowed()).isFalse();
        assertThat(denied.retryAfterMs()).isBetween(0L, 1_000L);
        assertThat(breaker.snapshot().state()).isEqualTo(BreakerState.OPEN);
    }

    @Test
    void halfOpenAllowsOneProbeAndClosesOnSuccess() {
        trip();

        now.addAndGet(1_001);
        assertThat(breaker.tryAcquire().allowed()).isTrue();
        assertThat(breaker.tryAcquire().allowed()).isFalse();

        breaker.onSuccess();
        assertThat(breaker.snapshot().state()).isEqualTo(BreakerState.CLOSED);
        assertThat(breaker.tryAcquire().allowed()).isTrue();
    }

    @Test
    void halfOpenFailureReopensBreaker() {
        trip();

        now.addAndGet(1_001);
        assertThat(breaker.tryAcquire().allowed()).isTrue();
        breaker.onFailure();

        assertThat(breaker.snapshot().state()).isEqualTo(BreakerState.OPEN);
        assertThat(breaker.tryAcquire().allowed()).isFalse();
    }

    @Test
    void resetClosesBreakerAndClearsWindow() {
        trip();
        assertThat(breaker.snapshot().state()).isEqualTo(BreakerState.OPEN);

        breaker.reset();

        assertThat(breaker.snapshot().state()).isEqualTo(BreakerState.CLOSED);
        assertThat(breaker.snapshot().totalCalls()).isZero();
        assertThat(breaker.tryAcquire().allowed()).isTrue();
    }

    private void trip() {
        breaker.tryAcquire();
        breaker.onFailure();
        breaker.tryAcquire();
        breaker.onFailure();
        assertThat(breaker.snapshot().state()).isEqualTo(BreakerState.OPEN);
    }
}
