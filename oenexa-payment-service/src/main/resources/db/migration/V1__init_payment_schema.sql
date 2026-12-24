-- OENEXA Payment Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS payments (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    uuid               VARCHAR(64)    NOT NULL UNIQUE,
    user_id            BIGINT         NOT NULL,
    payment_type       VARCHAR(32)    NOT NULL,
    direction          VARCHAR(32)    NOT NULL,
    amount             DECIMAL(19, 4) NOT NULL,
    currency           VARCHAR(16)    NOT NULL,
    status             VARCHAR(32)    NOT NULL,
    provider_reference VARCHAR(128)   UNIQUE,
    created_at         TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_payments_user (user_id)
);
