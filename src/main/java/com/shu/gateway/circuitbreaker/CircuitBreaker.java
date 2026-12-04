package com.shu.gateway.circuitbreaker;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.LongSupplier;

public class CircuitBreaker {

    private final CircuitBreakerConfig config;
    private final LongSupplier clock;
    private final Deque<Boolean> window = new ArrayDeque<>();

    private BreakerState state = BreakerState.CLOSED;
    private long openedAtMillis;
    private int halfOpenInFlight;

    public CircuitBreaker(CircuitBreakerConfig config, LongSupplier clock) {
        this.config = config;
        this.clock = clock;
    }

    public synchronized AcquireResult tryAcquire() {
        long now = clock.getAsLong();

        if (state == BreakerState.OPEN) {
            long elapsed = now - openedAtMillis;
            if (elapsed < config.openMs()) {
                return AcquireResult.deny(config.openMs() - elapsed);
            }
            state = BreakerState.HALF_OPEN;
            halfOpenInFlight = 0;
        }

        if (state == BreakerState.HALF_OPEN) {
            if (halfOpenInFlight >= 1) {
                return AcquireResult.deny(1_000);
            }
            halfOpenInFlight = 1;
        }
        return AcquireResult.allow();
    }

    public synchronized void onSuccess() {
        if (state == BreakerState.HALF_OPEN) {
            state = BreakerState.CLOSED;
            window.clear();
            halfOpenInFlight = 0;
            return;
        }
        if (state == BreakerState.CLOSED) {
            record(true);
        }
    }

    public synchronized void onFailure() {
        if (state == BreakerState.HALF_OPEN) {
            state = BreakerState.OPEN;
            openedAtMillis = clock.getAsLong();
            halfOpenInFlight = 0;
            window.clear();
            return;
        }
        if (state == BreakerState.CLOSED) {
            record(false);
            evaluate();
        }
    }

    public synchronized void reset() {
        state = BreakerState.CLOSED;
        openedAtMillis = 0;
        halfOpenInFlight = 0;
        window.clear();
    }

    public synchronized Snapshot snapshot() {
        int failures = (int) window.stream().filter(success -> !success).count();
        int total = window.size();
        long retryAfterMs = 0;
        if (state == BreakerState.OPEN) {
            retryAfterMs = Math.max(0, config.openMs() - (clock.getAsLong() - openedAtMillis));
        }
        return new Snapshot(state, config, total, failures, retryAfterMs);
    }

    private void record(boolean success) {
        window.addLast(success);
        while (window.size() > config.windowSize()) {
            window.removeFirst();
        }
    }

    private void evaluate() {
        if (window.size() < config.minCalls()) {
            return;
        }
        long failures = window.stream().filter(success -> !success).count();
        int failureRate = (int) (failures * 100 / window.size());
        if (failureRate >= config.failureRate()) {
            state = BreakerState.OPEN;
            openedAtMillis = clock.getAsLong();
        }
    }

    public record AcquireResult(boolean allowed, long retryAfterMs) {

        static AcquireResult allow() {
            return new AcquireResult(true, 0);
        }

        static AcquireResult deny(long retryAfterMs) {
            return new AcquireResult(false, retryAfterMs);
        }
    }

    public record Snapshot(
            BreakerState state,
            CircuitBreakerConfig config,
            int totalCalls,
            int failures,
            long retryAfterMs) {
    }
}
