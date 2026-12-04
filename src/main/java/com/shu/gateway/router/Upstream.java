package com.shu.gateway.router;

public record Upstream(String url, int weight, boolean enabled) {

    public Upstream {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("Upstream URL must not be blank");
        }
        if (weight < 1 || weight > 100) {
            throw new IllegalArgumentException("Upstream weight must be between 1 and 100");
        }
    }

    public static Upstream of(String url, int weight) {
        return new Upstream(url, weight, true);
    }
}
