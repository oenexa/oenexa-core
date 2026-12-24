-- OENEXA Exchange Integration Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS exchange_orders (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    client_order_id   VARCHAR(128)    NOT NULL UNIQUE,
    exchange_order_id VARCHAR(128),
    exchange_id       VARCHAR(32)     NOT NULL,
    symbol            VARCHAR(32)     NOT NULL,
    side              VARCHAR(16)     NOT NULL,
    order_type        VARCHAR(16)     NOT NULL,
    quantity          DECIMAL(36, 12) NOT NULL,
    price             DECIMAL(36, 12),
    status            VARCHAR(32)     NOT NULL,
    created_at        TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);
