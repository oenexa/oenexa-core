-- OENEXA Asset Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS digital_assets (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    symbol             VARCHAR(32)    NOT NULL UNIQUE,
    name               VARCHAR(128)   NOT NULL,
    decimals           INT            NOT NULL DEFAULT 8,
    circulating_supply DECIMAL(36, 8) NOT NULL DEFAULT 0,
    active             BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP
);
