CREATE TABLE IF NOT EXISTS trade_settlements (
    id VARCHAR(36) PRIMARY KEY,
    trade_id VARCHAR(128) NOT NULL UNIQUE,
    order_id VARCHAR(128) NOT NULL,
    buyer_user_id VARCHAR(64) NOT NULL,
    seller_user_id VARCHAR(64) NOT NULL,
    symbol VARCHAR(32) NOT NULL,
    base_currency VARCHAR(16) NOT NULL,
    quote_currency VARCHAR(16) NOT NULL,
    price DECIMAL(24, 8) NOT NULL,
    quantity DECIMAL(24, 8) NOT NULL,
    quote_amount DECIMAL(24, 8) NOT NULL,
    buyer_fee DECIMAL(24, 8) NOT NULL,
    buyer_fee_currency VARCHAR(16) NOT NULL,
    seller_fee DECIMAL(24, 8) NOT NULL,
    seller_fee_currency VARCHAR(16) NOT NULL,
    is_external_exchange BOOLEAN NOT NULL DEFAULT FALSE,
    exchange_id VARCHAR(32),
    status VARCHAR(32) NOT NULL DEFAULT 'SETTLED',
    settled_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_settle_buyer (buyer_user_id),
    INDEX idx_settle_seller (seller_user_id),
    INDEX idx_settle_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS exchange_settlement_obligations (
    id VARCHAR(36) PRIMARY KEY,
    exchange_id VARCHAR(32) NOT NULL,
    currency VARCHAR(16) NOT NULL,
    net_obligation_amount DECIMAL(24, 8) NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_exchange_currency (exchange_id, currency)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
