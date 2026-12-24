-- OENEXA OMS Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS oms_orders (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_uuid    VARCHAR(64)     NOT NULL UNIQUE,
    user_id       VARCHAR(128)    NOT NULL,
    symbol        VARCHAR(32)     NOT NULL,
    side          VARCHAR(16)     NOT NULL,
    order_type    VARCHAR(16)     NOT NULL,
    quantity      DECIMAL(36, 12) NOT NULL,
    limit_price   DECIMAL(36, 12),
    status        VARCHAR(32)     NOT NULL,
    created_at    TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_oms_user (user_id)
);
