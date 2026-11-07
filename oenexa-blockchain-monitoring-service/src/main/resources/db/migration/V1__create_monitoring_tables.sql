CREATE TABLE monitored_chains (
    id                      BIGINT PRIMARY KEY AUTO_INCREMENT,
    blockchain              VARCHAR(50) NOT NULL UNIQUE,
    chain_type              VARCHAR(30) NOT NULL,
    network_name            VARCHAR(100) NOT NULL,
    rpc_url                 VARCHAR(255),
    last_scanned_block      BIGINT NOT NULL DEFAULT 0,
    confirmation_threshold  INT NOT NULL DEFAULT 12,
    is_active               BOOLEAN NOT NULL DEFAULT TRUE,
    scan_interval_ms        BIGINT NOT NULL DEFAULT 5000,
    created_at              TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_chain_active (is_active)
) ENGINE=InnoDB;

CREATE TABLE monitored_addresses (
    id                      BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id                 BIGINT NOT NULL,
    wallet_id               BIGINT,
    blockchain              VARCHAR(50) NOT NULL,
    currency                VARCHAR(20) NOT NULL,
    address                 VARCHAR(255) NOT NULL,
    memo_tag                VARCHAR(50),
    is_active               BOOLEAN NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_chain_address (blockchain, address),
    INDEX idx_user_addresses (user_id),
    INDEX idx_lookup_addr (blockchain, address)
) ENGINE=InnoDB;

CREATE TABLE blockchain_deposits (
    id                      BIGINT PRIMARY KEY AUTO_INCREMENT,
    deposit_id              VARCHAR(64) NOT NULL UNIQUE,
    tx_hash                 VARCHAR(128) NOT NULL,
    blockchain              VARCHAR(50) NOT NULL,
    currency                VARCHAR(20) NOT NULL,
    amount                  DECIMAL(36, 18) NOT NULL,
    sender_address          VARCHAR(255),
    destination_address     VARCHAR(255) NOT NULL,
    memo_tag                VARCHAR(50),
    user_id                 BIGINT NOT NULL,
    wallet_id               BIGINT,
    block_number            BIGINT NOT NULL,
    block_hash              VARCHAR(128),
    confirmation_count      INT NOT NULL DEFAULT 1,
    required_confirmations  INT NOT NULL DEFAULT 12,
    status                  VARCHAR(30) NOT NULL,
    failure_reason          VARCHAR(255),
    ledger_reference_id     VARCHAR(64),
    detected_at             TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    confirmed_at            TIMESTAMP NULL,
    credited_at             TIMESTAMP NULL,
    updated_at              TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_deposit_tx_chain (tx_hash, blockchain, destination_address),
    INDEX idx_deposit_user (user_id),
    INDEX idx_deposit_status (status),
    INDEX idx_deposit_tx (tx_hash)
) ENGINE=InnoDB;

-- ═════════════════════════════════════════════════════════════════════
-- PRE-SEED SUPPORTED BLOCKCHAIN NODES WITH CONFIRMATION THRESHOLDS
-- ═════════════════════════════════════════════════════════════════════

INSERT INTO monitored_chains (blockchain, chain_type, network_name, rpc_url, last_scanned_block, confirmation_threshold, is_active, scan_interval_ms)
VALUES 
    ('BITCOIN', 'UTXO', 'Bitcoin Mainnet', 'https://rpc.ankr.com/btc', 840000, 2, TRUE, 10000),
    ('ETHEREUM', 'EVM', 'Ethereum Mainnet', 'https://rpc.ankr.com/eth', 20000000, 12, TRUE, 4000),
    ('BSC', 'EVM', 'BNB Smart Chain', 'https://rpc.ankr.com/bsc', 39000000, 15, TRUE, 3000),
    ('TRON', 'TRON', 'TRON Mainnet', 'https://api.trongrid.io', 62000000, 12, TRUE, 3000),
    ('SOLANA', 'SOLANA', 'Solana Mainnet', 'https://api.mainnet-beta.solana.com', 270000000, 32, TRUE, 1000),
    ('POLYGON', 'EVM', 'Polygon PoS', 'https://rpc.ankr.com/polygon', 58000000, 128, TRUE, 2000),
    ('ARBITRUM', 'EVM', 'Arbitrum One', 'https://rpc.ankr.com/arbitrum', 220000000, 20, TRUE, 2000),
    ('OPTIMISM', 'EVM', 'Optimism Mainnet', 'https://rpc.ankr.com/optimism', 121000000, 20, TRUE, 2000),
    ('RIPPLE', 'XRP_LEDGER', 'XRP Ledger', 'https://s1.ripple.com:51234', 88000000, 1, TRUE, 2000),
    ('CARDANO', 'UTXO', 'Cardano Mainnet', 'https://cardano-mainnet.blockfrost.io/api/v0', 10400000, 15, TRUE, 5000),
    ('AVALANCHE', 'EVM', 'Avalanche C-Chain', 'https://rpc.ankr.com/avalanche', 46000000, 12, TRUE, 2000),
    ('POLKADOT', 'SUBSTRATE', 'Polkadot Relay Chain', 'https://rpc.polkadot.io', 21000000, 2, TRUE, 6000),
    ('COSMOS', 'COSMOS', 'Cosmos Hub', 'https://cosmos-rpc.polkachu.com', 20800000, 1, TRUE, 3000);
