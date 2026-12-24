-- OENEXA Blockchain Monitoring Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS monitored_chains (
    id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
    blockchain             VARCHAR(64)  NOT NULL UNIQUE,
    chain_type             VARCHAR(32)  NOT NULL,
    network_name           VARCHAR(128) NOT NULL,
    rpc_url                VARCHAR(512) NOT NULL,
    confirmation_threshold INT          NOT NULL DEFAULT 12,
    last_scanned_block     BIGINT       NOT NULL DEFAULT 0,
    is_active              BOOLEAN      NOT NULL DEFAULT TRUE,
    updated_at             TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
