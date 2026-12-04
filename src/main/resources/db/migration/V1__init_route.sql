CREATE TABLE gateway_route (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(64) NOT NULL,
    path_pattern VARCHAR(255) NOT NULL,
    http_method VARCHAR(10) NOT NULL DEFAULT 'ALL',
    strip_prefix VARCHAR(255) NULL,
    auth_required BOOLEAN NOT NULL DEFAULT FALSE,
    timeout_ms INT NOT NULL DEFAULT 3000,
    retry_count INT NOT NULL DEFAULT 0,
    rate_limit_qps INT NOT NULL DEFAULT 0,
    rate_limit_burst INT NOT NULL DEFAULT 0,
    cb_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    cb_window_size INT NOT NULL DEFAULT 20,
    cb_min_calls INT NOT NULL DEFAULT 10,
    cb_failure_rate INT NOT NULL DEFAULT 50,
    cb_open_ms INT NOT NULL DEFAULT 10000,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_route_path_method (path_pattern, http_method)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE gateway_upstream (
    id BIGINT NOT NULL AUTO_INCREMENT,
    route_id BIGINT NOT NULL,
    url VARCHAR(512) NOT NULL,
    weight INT NOT NULL DEFAULT 1,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_upstream_route (route_id),
    CONSTRAINT fk_upstream_route FOREIGN KEY (route_id)
        REFERENCES gateway_route (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
