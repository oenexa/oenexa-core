CREATE TABLE IF NOT EXISTS portfolio_positions (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    symbol VARCHAR(32) NOT NULL,
    total_quantity DECIMAL(24, 8) NOT NULL DEFAULT 0,
    average_entry_price_usd DECIMAL(24, 8) NOT NULL DEFAULT 0,
    total_cost_basis_usd DECIMAL(24, 8) NOT NULL DEFAULT 0,
    realized_pnl_usd DECIMAL(24, 8) NOT NULL DEFAULT 0,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_pos_user_symbol (user_id, symbol),
    INDEX idx_pos_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS portfolio_lots (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    symbol VARCHAR(32) NOT NULL,
    purchase_price_usd DECIMAL(24, 8) NOT NULL,
    original_quantity DECIMAL(24, 8) NOT NULL,
    remaining_quantity DECIMAL(24, 8) NOT NULL,
    purchased_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_lot_user_symbol (user_id, symbol, purchased_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
