package com.shu.gateway.circuitbreaker;

public enum BreakerState {
    CLOSED,
    OPEN,
    HALF_OPEN
}
