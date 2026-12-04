CREATE TABLE gateway_metrics_minute (
    id BIGINT NOT NULL AUTO_INCREMENT,
    route_id BIGINT NOT NULL,
    minute_start DATETIME(3) NOT NULL,
    request_count BIGINT NOT NULL,
    error_count BIGINT NOT NULL,
    qps DECIMAL(12, 3) NOT NULL,
    avg_latency_ms BIGINT NOT NULL,
    p50_ms BIGINT NOT NULL,
    p95_ms BIGINT NOT NULL,
    p99_ms BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_metrics_route_minute (route_id, minute_start)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
