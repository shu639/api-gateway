package com.shu.gateway.common;

public enum ErrorCode {

    BAD_REQUEST(400, "Bad request"),
    AUTH_MISSING(401, "Missing API key"),
    AUTH_INVALID(401, "Invalid API key"),
    AUTH_EXPIRED(403, "API key expired or disabled"),
    ROUTE_NOT_FOUND(404, "No route matched"),
    METHOD_NOT_ALLOWED(405, "Method not allowed"),
    REQUEST_TOO_LARGE(413, "Request body too large"),
    RATE_LIMITED(429, "Rate limit exceeded"),
    INTERNAL_ERROR(500, "Internal gateway error"),
    UPSTREAM_ERROR(502, "Upstream request failed"),
    CIRCUIT_OPEN(503, "Circuit breaker is open"),
    GATEWAY_NOT_READY(503, "Gateway is not ready"),
    GATEWAY_OVERLOADED(503, "Gateway overloaded"),
    UPSTREAM_TIMEOUT(504, "Upstream request timed out");

    private final int status;
    private final String message;

    ErrorCode(int status, String message) {
        this.status = status;
        this.message = message;
    }

    public int getStatus() {
        return status;
    }

    public String getMessage() {
        return message;
    }
}
