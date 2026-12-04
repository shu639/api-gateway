CREATE DATABASE IF NOT EXISTS api_gateway_test
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

GRANT ALL PRIVILEGES ON api_gateway_test.* TO 'gateway'@'%';
FLUSH PRIVILEGES;
