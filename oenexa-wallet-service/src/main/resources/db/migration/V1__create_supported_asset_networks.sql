-- Database-backed registry for supported coins, tokens, and blockchain address formats
CREATE TABLE IF NOT EXISTS supported_asset_networks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    currency_code VARCHAR(32) NOT NULL,
    blockchain_code VARCHAR(64) NOT NULL,
    display_name VARCHAR(128) NOT NULL,
    address_format VARCHAR(32) NOT NULL,
    requires_tag BOOLEAN NOT NULL DEFAULT FALSE,
    native_pqc BOOLEAN NOT NULL DEFAULT FALSE,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    min_deposit DECIMAL(36, 18) NOT NULL DEFAULT 0.000100000000000000,
    withdrawal_fee DECIMAL(36, 18) NOT NULL DEFAULT 0.000000000000000000,
    min_withdrawal DECIMAL(36, 18) NOT NULL DEFAULT 0.001000000000000000,
    confirmations INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_asset_currency_blockchain UNIQUE (currency_code, blockchain_code),
    INDEX idx_asset_blockchain_enabled (blockchain_code, enabled),
    INDEX idx_asset_currency_enabled (currency_code, enabled)
);

INSERT IGNORE INTO supported_asset_networks
    (currency_code, blockchain_code, display_name, address_format, requires_tag, native_pqc, enabled, min_deposit, withdrawal_fee, min_withdrawal, confirmations)
VALUES
    ('ONXC', 'OENEXA', 'ONX Chain (ML-DSA-65)', 'OENEXA_PQC', FALSE, TRUE, TRUE, 0.001, 0.00000021, 0.001, 1),
    ('BTC', 'BITCOIN', 'Bitcoin Native SegWit', 'BITCOIN', FALSE, FALSE, TRUE, 0.0001, 0.0002, 0.0008, 2),
    ('ETH', 'ETHEREUM', 'Ethereum (ERC-20)', 'EVM', FALSE, FALSE, TRUE, 0.005, 0.0025, 0.01, 12),
    ('USDT', 'ERC20', 'Tether USD (ERC-20)', 'EVM', FALSE, FALSE, TRUE, 10.00, 12.00, 30.00, 12),
    ('USDT', 'TRC20', 'Tether USD (TRC-20)', 'TRON', TRUE, FALSE, TRUE, 10.00, 1.00, 10.00, 12),
    ('USDT', 'BEP20', 'Tether USD (BEP-20)', 'EVM', FALSE, FALSE, TRUE, 10.00, 0.80, 10.00, 15),
    ('USDT', 'SOLANA', 'Tether USD (Solana SPL)', 'SOLANA', FALSE, FALSE, TRUE, 10.00, 1.00, 10.00, 32),
    ('TRX', 'TRON', 'TRON Native', 'TRON', FALSE, FALSE, TRUE, 10.00, 1.00, 10.00, 12),
    ('SOL', 'SOLANA', 'Solana Native', 'SOLANA', FALSE, FALSE, TRUE, 0.05, 0.008, 0.05, 32),
    ('XRP', 'RIPPLE', 'Ripple (XRP)', 'RIPPLE', TRUE, FALSE, TRUE, 1.00, 0.25, 2.00, 1),
    ('DOGE', 'DOGECOIN', 'Dogecoin', 'DOGECOIN', FALSE, FALSE, TRUE, 10.00, 2.00, 20.00, 6),
    ('ADA', 'CARDANO', 'Cardano', 'CARDANO', FALSE, FALSE, TRUE, 2.00, 1.00, 5.00, 15),
    ('DOT', 'POLKADOT', 'Polkadot', 'POLKADOT', FALSE, FALSE, TRUE, 1.00, 0.10, 1.50, 12),
    ('ATOM', 'COSMOS', 'Cosmos Hub', 'COSMOS', TRUE, FALSE, TRUE, 0.10, 0.01, 0.20, 1),
    ('BNB', 'BSC', 'BNB Smart Chain', 'EVM', FALSE, FALSE, TRUE, 0.01, 0.001, 0.02, 15);
