-- ═════════════════════════════════════════════════════════════════════
-- V3: Create Global Coin Registry, Networks, Contracts & Supply Tables
-- ═════════════════════════════════════════════════════════════════════

ALTER TABLE assets ADD COLUMN slug VARCHAR(100);
ALTER TABLE assets ADD COLUMN category VARCHAR(50) DEFAULT 'Layer 1';
ALTER TABLE assets ADD COLUMN whitepaper_url VARCHAR(512);
ALTER TABLE assets ADD COLUMN explorer_url VARCHAR(512);
ALTER TABLE assets ADD COLUMN project_status VARCHAR(30) DEFAULT 'ACTIVE';
ALTER TABLE assets ADD COLUMN coinmarketcap_id VARCHAR(50);

CREATE TABLE IF NOT EXISTS blockchain_networks (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    network_id          VARCHAR(50) NOT NULL UNIQUE,
    network_name        VARCHAR(100) NOT NULL,
    blockchain_type     VARCHAR(30) NOT NULL,
    native_asset        VARCHAR(20) NOT NULL,
    rpc_endpoint        VARCHAR(512),
    explorer_url        VARCHAR(512),
    chain_id            BIGINT,
    confirmation_count  INT NOT NULL DEFAULT 12,
    is_active           BOOLEAN NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_network_id (network_id),
    INDEX idx_network_type (blockchain_type)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS asset_contracts (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    asset_id            BIGINT,
    symbol              VARCHAR(20) NOT NULL,
    network_id          VARCHAR(50) NOT NULL,
    contract_address    VARCHAR(255) NOT NULL,
    token_standard      VARCHAR(30) NOT NULL,
    decimals            INT NOT NULL DEFAULT 18,
    is_verified         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_asset_contract_symbol (symbol),
    INDEX idx_asset_contract_address (contract_address),
    INDEX idx_asset_contract_network (network_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS asset_supply (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    asset_id            BIGINT,
    symbol              VARCHAR(20) NOT NULL UNIQUE,
    total_supply        DECIMAL(36,4),
    circulating_supply  DECIMAL(36,4),
    max_supply          DECIMAL(36,4),
    burned_supply       DECIMAL(36,4),
    locked_supply       DECIMAL(36,4),
    treasury_supply     DECIMAL(36,4),
    last_synced_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_asset_supply_symbol (symbol)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS asset_market_stats (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    asset_id            BIGINT,
    symbol              VARCHAR(20) NOT NULL UNIQUE,
    price               DECIMAL(24,8),
    volume_24h          DECIMAL(36,4),
    market_cap          DECIMAL(36,4),
    fdv                 DECIMAL(36,4),
    market_cap_rank     INT,
    liquidity_score     DECIMAL(8,4),
    change_24h          DECIMAL(12,4),
    change_7d           DECIMAL(12,4),
    change_30d          DECIMAL(12,4),
    high_24h            DECIMAL(24,8),
    low_24h             DECIMAL(24,8),
    last_updated_at     TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_market_stats_symbol (symbol),
    INDEX idx_market_stats_rank (market_cap_rank)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS asset_exchange_listings (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    asset_id            BIGINT,
    symbol              VARCHAR(20) NOT NULL,
    exchange_name       VARCHAR(50) NOT NULL,
    trading_pair        VARCHAR(30) NOT NULL,
    listing_date        VARCHAR(30),
    liquidity_score     DECIMAL(8,2),
    volume_score        DECIMAL(8,2),
    status              VARCHAR(20) DEFAULT 'ACTIVE',
    updated_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_listing_symbol (symbol),
    INDEX idx_listing_exchange (exchange_name)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS asset_wallet_support (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    asset_id            BIGINT,
    symbol              VARCHAR(20) NOT NULL,
    network_id          VARCHAR(50) NOT NULL,
    deposit_enabled     BOOLEAN NOT NULL DEFAULT TRUE,
    withdrawal_enabled  BOOLEAN NOT NULL DEFAULT TRUE,
    trading_enabled     BOOLEAN NOT NULL DEFAULT TRUE,
    memo_required       BOOLEAN NOT NULL DEFAULT FALSE,
    min_confirmations   INT NOT NULL DEFAULT 12,
    withdrawal_fee      DECIMAL(36,18) DEFAULT 0,
    INDEX idx_wallet_support_symbol (symbol),
    INDEX idx_wallet_support_network (network_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS asset_categories (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    name                VARCHAR(100) NOT NULL,
    slug                VARCHAR(100) NOT NULL UNIQUE,
    description         TEXT,
    icon_url            VARCHAR(512),
    INDEX idx_category_slug (slug)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS asset_project_details (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    asset_id            BIGINT,
    symbol              VARCHAR(20) NOT NULL UNIQUE,
    whitepaper_url      VARCHAR(512),
    explorer_url        VARCHAR(512),
    github_url          VARCHAR(512),
    consensus_mechanism VARCHAR(50),
    hashing_algorithm   VARCHAR(50),
    INDEX idx_project_details_symbol (symbol)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS asset_social_links (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    asset_id            BIGINT,
    symbol              VARCHAR(20) NOT NULL,
    platform            VARCHAR(50) NOT NULL,
    url                 VARCHAR(512) NOT NULL,
    INDEX idx_social_symbol (symbol),
    INDEX idx_social_platform (platform)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS asset_tags (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    asset_id            BIGINT,
    symbol              VARCHAR(20) NOT NULL,
    tag_name            VARCHAR(50) NOT NULL,
    category            VARCHAR(50),
    INDEX idx_tag_symbol (symbol),
    INDEX idx_tag_name (tag_name)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS asset_rankings (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    asset_id            BIGINT,
    symbol              VARCHAR(20) NOT NULL,
    rank_type           VARCHAR(50) NOT NULL,
    rank_position       INT NOT NULL,
    score               DECIMAL(18,4),
    updated_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_ranking_symbol (symbol),
    INDEX idx_ranking_type_pos (rank_type, rank_position)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS asset_history (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    asset_id            BIGINT,
    symbol              VARCHAR(20) NOT NULL,
    action              VARCHAR(50) NOT NULL,
    details             TEXT,
    performed_by        VARCHAR(100) DEFAULT 'SYSTEM_SYNC',
    timestamp           TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_history_symbol (symbol),
    INDEX idx_history_action (action)
) ENGINE=InnoDB;

-- ═════════════════════════════════════════════════════════════════════
-- PRE-SEED TIER-1 BLOCKCHAIN NETWORKS
-- ═════════════════════════════════════════════════════════════════════
INSERT INTO blockchain_networks (network_id, network_name, blockchain_type, native_asset, rpc_endpoint, explorer_url, chain_id, confirmation_count) VALUES
('BITCOIN', 'Bitcoin Mainnet', 'UTXO', 'BTC', 'https://rpc.ankr.com/btc', 'https://mempool.space', 0, 2),
('ETHEREUM', 'Ethereum Mainnet', 'EVM', 'ETH', 'https://eth.llamarpc.com', 'https://etherscan.io', 1, 12),
('SOLANA', 'Solana Mainnet-Beta', 'SVM', 'SOL', 'https://api.mainnet-beta.solana.com', 'https://solscan.io', 101, 32),
('BSC', 'BNB Smart Chain', 'EVM', 'BNB', 'https://bsc-dataseed.binance.org', 'https://bscscan.com', 56, 15),
('TRON', 'TRON Mainnet', 'TVM', 'TRX', 'https://api.trongrid.io', 'https://tronscan.org', 728126428, 12),
('POLYGON', 'Polygon PoS', 'EVM', 'POL', 'https://polygon-rpc.com', 'https://polygonscan.com', 137, 64),
('AVALANCHE', 'Avalanche C-Chain', 'EVM', 'AVAX', 'https://api.avax.network/ext/bc/C/rpc', 'https://snowtrace.io', 43114, 12),
('ARBITRUM', 'Arbitrum One', 'EVM', 'ETH', 'https://arb1.arbitrum.io/rpc', 'https://arbiscan.io', 42161, 20),
('OPTIMISM', 'OP Mainnet', 'EVM', 'ETH', 'https://mainnet.optimism.io', 'https://optimistic.etherscan.io', 10, 20),
('BASE', 'Base Mainnet', 'EVM', 'ETH', 'https://mainnet.base.org', 'https://basescan.org', 8453, 15),
('OENEXA', 'Oenexa L1 Mainnet', 'PQC_L1', 'ONXC', 'http://127.0.0.1:8545', 'https://explorer.oenexa.io', 982, 1);
