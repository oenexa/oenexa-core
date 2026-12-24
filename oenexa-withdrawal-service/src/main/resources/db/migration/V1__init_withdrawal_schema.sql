-- OENEXA Withdrawal Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS withdrawals (
    id                     VARCHAR(64)     PRIMARY KEY,
    user_id                VARCHAR(128)    NOT NULL,
    asset                  VARCHAR(32)     NOT NULL,
    network                VARCHAR(32)     NOT NULL,
    destination_address    VARCHAR(256)    NOT NULL,
    amount                 DECIMAL(36, 12) NOT NULL,
    fee                    DECIMAL(36, 12) NOT NULL,
    net_amount             DECIMAL(36, 12) NOT NULL,
    status                 VARCHAR(32)     NOT NULL,
    requires_admin_approval BOOLEAN        NOT NULL DEFAULT FALSE,
    created_at             TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_withdrawals_user (user_id)
);
