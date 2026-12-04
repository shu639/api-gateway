CREATE TABLE gateway_access_log (
    id BIGINT NOT NULL AUTO_INCREMENT,
    trace_id VARCHAR(64) NOT NULL,
    route_id BIGINT NULL,
    api_key_id BIGINT NULL,
    method VARCHAR(10) NOT NULL,
    request_path VARCHAR(512) NOT NULL,
    query_string VARCHAR(1024) NULL,
    client_ip VARCHAR(64) NOT NULL,
    http_status INT NOT NULL,
    upstream_http_status INT NULL,
    latency_ms BIGINT NOT NULL,
    upstream_latency_ms BIGINT NULL,
    request_bytes INT NOT NULL DEFAULT 0,
    response_bytes INT NOT NULL DEFAULT 0,
    error_message VARCHAR(256) NULL,
    created_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_access_log_created (created_at),
    KEY idx_access_log_route_created (route_id, created_at),
    KEY idx_access_log_key_created (api_key_id, created_at)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
