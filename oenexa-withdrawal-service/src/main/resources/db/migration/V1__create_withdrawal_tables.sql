CREATE TABLE IF NOT EXISTS withdrawals (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    asset VARCHAR(16) NOT NULL,
    network VARCHAR(32) NOT NULL,
    destination_address VARCHAR(128) NOT NULL,
    amount DECIMAL(24, 8) NOT NULL,
    fee DECIMAL(24, 8) NOT NULL,
    net_amount DECIMAL(24, 8) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'REQUESTED',
    risk_score INT NOT NULL DEFAULT 0,
    requires_admin_approval BOOLEAN NOT NULL DEFAULT FALSE,
    admin_approved_by VARCHAR(64),
    rejection_reason VARCHAR(255),
    tx_hash VARCHAR(128),
    confirmations INT NOT NULL DEFAULT 0,
    required_confirmations INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_with_user (user_id),
    INDEX idx_with_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS withdrawal_whitelists (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    asset VARCHAR(16) NOT NULL,
    network VARCHAR(32) NOT NULL,
    address VARCHAR(128) NOT NULL,
    label VARCHAR(64),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_asset_addr (user_id, asset, address)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
