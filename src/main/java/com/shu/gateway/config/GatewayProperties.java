package com.shu.gateway.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "gateway")
public class GatewayProperties {

    private int port = 8080;
    private String bindAddress = "0.0.0.0";

    private Admin admin = new Admin();
    private Auth auth = new Auth();
    private RateLimit rateLimit = new RateLimit();
    private Proxy proxy = new Proxy();
    private LoggingSettings logging = new LoggingSettings();
    private RouteRefresh routeRefresh = new RouteRefresh();
    private MetricsSettings metrics = new MetricsSettings();

    @Data
    public static class Admin {
        private String token = "admin-secret";
    }

    @Data
    public static class Auth {
        private String header = "X-API-Key";
        private long redisCacheTtlSeconds = 300;
        private long localCacheTtlSeconds = 60;
    }

    @Data
    public static class RateLimit {
        private boolean failOpen = true;
    }

    @Data
    public static class Proxy {
        private int connectTimeoutMs = 1000;
        private int defaultTimeoutMs = 3000;
        private int maxRequestBytes = 2 * 1024 * 1024;
        private int maxResponseBytes = 10 * 1024 * 1024;
        private int maxInFlight = 1000;
        private int idleTimeoutSeconds = 60;
        private boolean retryEnabled = false;
        private boolean trustForwardedHeaders = false;
    }

    @Data
    public static class LoggingSettings {
        private int queueCapacity = 16384;
        private int batchSize = 200;
        private long flushIntervalMs = 500;
    }

    @Data
    public static class RouteRefresh {
        private long intervalMs = 30000;
    }

    @Data
    public static class MetricsSettings {
        private int logRetentionDays = 7;
        private int metricsRetentionDays = 30;
    }
}
