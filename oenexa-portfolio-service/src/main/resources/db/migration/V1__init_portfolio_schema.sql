-- OENEXA Portfolio Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS portfolio_positions (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id       VARCHAR(128)    NOT NULL,
    asset         VARCHAR(32)     NOT NULL,
    quantity      DECIMAL(36, 12) NOT NULL DEFAULT 0,
    avg_cost_usd  DECIMAL(36, 8)  NOT NULL DEFAULT 0,
    updated_at    TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_portfolio_user_asset (user_id, asset)
);
