-- OENEXA Settlement Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS settlement_batches (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    batch_uuid    VARCHAR(64)     NOT NULL UNIQUE,
    currency      VARCHAR(32)     NOT NULL,
    net_amount    DECIMAL(36, 12) NOT NULL,
    status        VARCHAR(32)     NOT NULL DEFAULT 'PENDING',
    settled_at    TIMESTAMP       NULL,
    created_at    TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);
