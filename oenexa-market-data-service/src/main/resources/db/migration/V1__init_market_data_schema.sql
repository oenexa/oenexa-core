-- OENEXA Market Data Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS market_ticker_snapshots (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    symbol         VARCHAR(32)     NOT NULL,
    price          DECIMAL(36, 12) NOT NULL,
    volume_24h     DECIMAL(36, 8)  NOT NULL DEFAULT 0,
    captured_at    TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_market_symbol_time (symbol, captured_at)
);
