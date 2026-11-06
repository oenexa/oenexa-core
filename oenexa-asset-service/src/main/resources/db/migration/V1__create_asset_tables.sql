CREATE TABLE assets (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    symbol              VARCHAR(20) NOT NULL UNIQUE,
    name                VARCHAR(100) NOT NULL,
    decimals            INT NOT NULL DEFAULT 18,
    icon_url            VARCHAR(512),
    deposit_status      VARCHAR(20) NOT NULL DEFAULT 'ENABLED',
    withdrawal_status   VARCHAR(20) NOT NULL DEFAULT 'ENABLED',
    trading_status      VARCHAR(20) NOT NULL DEFAULT 'ENABLED',
    min_deposit         DECIMAL(36,18) NOT NULL DEFAULT 0,
    min_withdrawal      DECIMAL(36,18) NOT NULL DEFAULT 0,
    max_withdrawal_24h  DECIMAL(36,18),
    is_base_quote       BOOLEAN NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_asset_symbol (symbol),
    INDEX idx_asset_trading_status (trading_status)
) ENGINE=InnoDB;

CREATE TABLE asset_networks (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    asset_id            BIGINT NOT NULL,
    blockchain          VARCHAR(50) NOT NULL,
    network_name        VARCHAR(100) NOT NULL,
    contract_address    VARCHAR(255),
    decimals            INT NOT NULL DEFAULT 18,
    deposit_status      VARCHAR(20) NOT NULL DEFAULT 'ENABLED',
    withdrawal_status   VARCHAR(20) NOT NULL DEFAULT 'ENABLED',
    min_deposit         DECIMAL(36,18) NOT NULL DEFAULT 0,
    min_withdrawal      DECIMAL(36,18) NOT NULL DEFAULT 0,
    withdrawal_fee      DECIMAL(36,18) NOT NULL DEFAULT 0,
    confirmation_count  INT NOT NULL DEFAULT 12,
    memo_required       BOOLEAN NOT NULL DEFAULT FALSE,
    gas_limit           BIGINT DEFAULT 21000,
    created_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (asset_id) REFERENCES assets(id) ON DELETE CASCADE,
    UNIQUE KEY uk_asset_network_chain (asset_id, blockchain),
    INDEX idx_network_blockchain (blockchain)
) ENGINE=InnoDB;

CREATE TABLE fee_schedules (
    id                          BIGINT PRIMARY KEY AUTO_INCREMENT,
    asset_id                    BIGINT NOT NULL,
    network_id                  BIGINT,
    tier                        VARCHAR(30) NOT NULL DEFAULT 'STANDARD',
    maker_fee_percent           DECIMAL(8,4) NOT NULL DEFAULT 0.0000,
    taker_fee_percent           DECIMAL(8,4) NOT NULL DEFAULT 0.0500,
    fixed_withdrawal_fee        DECIMAL(36,18) NOT NULL DEFAULT 0,
    percentage_withdrawal_fee   DECIMAL(8,4) NOT NULL DEFAULT 0.0000,
    updated_at                  TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (asset_id) REFERENCES assets(id) ON DELETE CASCADE,
    INDEX idx_fee_asset_tier (asset_id, tier)
) ENGINE=InnoDB;

-- ═════════════════════════════════════════════════════════════════════
-- PRE-SEED ALL 15 PREMIER ASSETS (PHASE 3 MASTER SPECIFICATION)
-- ═════════════════════════════════════════════════════════════════════

-- 1. BTC (Bitcoin)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (1, 'BTC', 'Bitcoin', 8, 'https://coin-images.coingecko.com/coins/images/1/large/bitcoin.png', 'ENABLED', 'ENABLED', 'ENABLED', 0.0001, 0.0008, 50.0, FALSE);

-- 2. ETH (Ethereum)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (2, 'ETH', 'Ethereum', 18, 'https://coin-images.coingecko.com/coins/images/279/large/ethereum.png', 'ENABLED', 'ENABLED', 'ENABLED', 0.005, 0.010, 500.0, FALSE);

-- 3. USDT (Tether USD)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (3, 'USDT', 'Tether USD', 6, 'https://coin-images.coingecko.com/coins/images/325/large/Tether.png', 'ENABLED', 'ENABLED', 'ENABLED', 10.0, 10.0, 1000000.0, TRUE);

-- 4. USDC (USD Coin)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (4, 'USDC', 'USD Coin', 6, 'https://coin-images.coingecko.com/coins/images/6319/large/usdc.png', 'ENABLED', 'ENABLED', 'ENABLED', 10.0, 10.0, 1000000.0, TRUE);

-- 5. BNB (BNB Chain)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (5, 'BNB', 'BNB', 18, 'https://coin-images.coingecko.com/coins/images/825/large/bnb-icon2_2x.png', 'ENABLED', 'ENABLED', 'ENABLED', 0.01, 0.02, 1000.0, FALSE);

-- 6. SOL (Solana)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (6, 'SOL', 'Solana', 9, 'https://coin-images.coingecko.com/coins/images/4128/large/solana.png', 'ENABLED', 'ENABLED', 'ENABLED', 0.05, 0.05, 5000.0, FALSE);

-- 7. TRX (Tron)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (7, 'TRX', 'TRON', 6, 'https://coin-images.coingecko.com/coins/images/1094/large/tron-logo.png', 'ENABLED', 'ENABLED', 'ENABLED', 10.0, 20.0, 5000000.0, FALSE);

-- 8. XRP (Ripple)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (8, 'XRP', 'XRP', 6, 'https://coin-images.coingecko.com/coins/images/44/large/xrp-symbol-white-128.png', 'ENABLED', 'ENABLED', 'ENABLED', 10.0, 20.0, 1000000.0, FALSE);

-- 9. MATIC (Polygon)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (9, 'MATIC', 'Polygon', 18, 'https://coin-images.coingecko.com/coins/images/4713/large/polygon.png', 'ENABLED', 'ENABLED', 'ENABLED', 1.0, 2.0, 500000.0, FALSE);

-- 10. DOGE (Dogecoin)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (10, 'DOGE', 'Dogecoin', 8, 'https://coin-images.coingecko.com/coins/images/5/large/dogecoin.png', 'ENABLED', 'ENABLED', 'ENABLED', 10.0, 20.0, 2000000.0, FALSE);

-- 11. ADA (Cardano)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (11, 'ADA', 'Cardano', 6, 'https://coin-images.coingecko.com/coins/images/975/large/cardano.png', 'ENABLED', 'ENABLED', 'ENABLED', 5.0, 10.0, 1000000.0, FALSE);

-- 12. AVAX (Avalanche)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (12, 'AVAX', 'Avalanche', 18, 'https://coin-images.coingecko.com/coins/images/12559/large/Avalanche_Circle_RedWhite_Trans.png', 'ENABLED', 'ENABLED', 'ENABLED', 0.1, 0.2, 10000.0, FALSE);

-- 13. DOT (Polkadot)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (13, 'DOT', 'Polkadot', 10, 'https://coin-images.coingecko.com/coins/images/12171/large/polkadot.png', 'ENABLED', 'ENABLED', 'ENABLED', 1.0, 2.0, 50000.0, FALSE);

-- 14. LINK (Chainlink)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (14, 'LINK', 'Chainlink', 18, 'https://coin-images.coingecko.com/coins/images/877/large/chainlink-new-logo.png', 'ENABLED', 'ENABLED', 'ENABLED', 0.5, 1.0, 20000.0, FALSE);

-- 15. ATOM (Cosmos Hub)
INSERT INTO assets (id, symbol, name, decimals, icon_url, deposit_status, withdrawal_status, trading_status, min_deposit, min_withdrawal, max_withdrawal_24h, is_base_quote)
VALUES (15, 'ATOM', 'Cosmos Hub', 6, 'https://coin-images.coingecko.com/coins/images/1481/large/cosmos_hub.png', 'ENABLED', 'ENABLED', 'ENABLED', 0.5, 1.0, 20000.0, FALSE);

-- ═════════════════════════════════════════════════════════════════════
-- PRE-SEED MULTI-CHAIN NETWORKS FOR ALL 15 ASSETS
-- ═════════════════════════════════════════════════════════════════════

-- BTC Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (1, 'BITCOIN', 'Bitcoin Native SegWit (Bech32)', NULL, 8, 0.0001, 0.0008, 0.0002, 2, FALSE),
       (1, 'BITCOIN_LEGACY', 'Bitcoin Legacy (P2SH)', NULL, 8, 0.0001, 0.0008, 0.00025, 2, FALSE);

-- ETH Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (2, 'ETHEREUM', 'Ethereum Mainnet (ERC-20)', NULL, 18, 0.005, 0.010, 0.0025, 12, FALSE),
       (2, 'ARBITRUM', 'Arbitrum One', NULL, 18, 0.002, 0.003, 0.00025, 20, FALSE),
       (2, 'OPTIMISM', 'Optimism (OP Mainnet)', NULL, 18, 0.002, 0.003, 0.00025, 20, FALSE),
       (2, 'BASE', 'Base', NULL, 18, 0.002, 0.003, 0.00025, 20, FALSE);

-- USDT Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (3, 'TRON', 'TRON (TRC-20)', 'TR7NHqjeKQxGTCi8q8ZY4pL8otSzgjLj6t', 6, 10.0, 10.0, 1.0, 12, FALSE),
       (3, 'ETHEREUM', 'Ethereum (ERC-20)', '0xdAC17F958D2ee523a2206206994597C13D831ec7', 6, 20.0, 30.0, 12.0, 12, FALSE),
       (3, 'BSC', 'BNB Smart Chain (BEP-20)', '0x55d398326f99059fF775485246999027B3197955', 18, 10.0, 10.0, 0.8, 15, FALSE),
       (3, 'SOLANA', 'Solana (SPL)', 'Es9vMFrzaCERmJfrF4H2FYD4KCoNkY11McCe8BenwN', 6, 10.0, 10.0, 1.0, 32, FALSE),
       (3, 'POLYGON', 'Polygon', '0xc2132D05D31c914a87C6611C10748AEb04B58e8F', 6, 10.0, 10.0, 1.0, 128, FALSE);

-- USDC Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (4, 'ETHEREUM', 'Ethereum (ERC-20)', '0xA0b86991c6218b36c1d19D4a2e9Eb0cE3606eB48', 6, 10.0, 20.0, 8.0, 12, FALSE),
       (4, 'SOLANA', 'Solana (SPL)', 'EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt', 6, 10.0, 10.0, 1.0, 32, FALSE),
       (4, 'POLYGON', 'Polygon', '0x3c499c542cEF5E3811e1192ce70d8cC03d5c3359', 6, 10.0, 10.0, 0.8, 128, FALSE),
       (4, 'ARBITRUM', 'Arbitrum One', '0xaf88d065e77c8cC2239327C5EDb3A432268e5831', 6, 10.0, 10.0, 0.5, 20, FALSE);

-- BNB Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (5, 'BSC', 'BNB Smart Chain (BEP-20)', NULL, 18, 0.01, 0.02, 0.001, 15, FALSE);

-- SOL Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (6, 'SOLANA', 'Solana Native', NULL, 9, 0.05, 0.05, 0.008, 32, FALSE);

-- TRX Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (7, 'TRON', 'TRON Native', NULL, 6, 10.0, 20.0, 1.0, 12, FALSE);

-- XRP Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (8, 'RIPPLE', 'XRP Ledger', NULL, 6, 10.0, 20.0, 0.15, 1, TRUE);

-- MATIC Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (9, 'POLYGON', 'Polygon PoS Native', NULL, 18, 1.0, 2.0, 0.1, 128, FALSE);

-- DOGE Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (10, 'DOGECOIN', 'Dogecoin Native', NULL, 8, 10.0, 20.0, 2.0, 6, FALSE);

-- ADA Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (11, 'CARDANO', 'Cardano Shelley Native', NULL, 6, 5.0, 10.0, 0.5, 15, FALSE);

-- AVAX Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (12, 'AVALANCHE', 'Avalanche C-Chain (EVM)', NULL, 18, 0.1, 0.2, 0.01, 12, FALSE);

-- DOT Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (13, 'POLKADOT', 'Polkadot Substrate Native', NULL, 10, 1.0, 2.0, 0.1, 2, FALSE);

-- LINK Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (14, 'ETHEREUM', 'Ethereum (ERC-20)', '0x514910771AF9Ca656af840dff83E8264EcF986CA', 18, 0.5, 1.0, 0.25, 12, FALSE),
       (14, 'ARBITRUM', 'Arbitrum One', '0xf97f4df75117a78c1A5a0DBb814Af92458539FB4', 18, 0.5, 1.0, 0.05, 20, FALSE);

-- ATOM Networks
INSERT INTO asset_networks (asset_id, blockchain, network_name, contract_address, decimals, min_deposit, min_withdrawal, withdrawal_fee, confirmation_count, memo_required)
VALUES (15, 'COSMOS', 'Cosmos Hub Native', NULL, 6, 0.5, 1.0, 0.01, 1, TRUE);

-- ═════════════════════════════════════════════════════════════════════
-- PRE-SEED FEE SCHEDULES FOR ALL ASSETS (STANDARD & INSTITUTIONAL)
-- ═════════════════════════════════════════════════════════════════════
INSERT INTO fee_schedules (asset_id, tier, maker_fee_percent, taker_fee_percent, fixed_withdrawal_fee, percentage_withdrawal_fee)
SELECT id, 'STANDARD', 0.0000, 0.0500, min_withdrawal * 0.1, 0.0000 FROM assets;

INSERT INTO fee_schedules (asset_id, tier, maker_fee_percent, taker_fee_percent, fixed_withdrawal_fee, percentage_withdrawal_fee)
SELECT id, 'INSTITUTIONAL', 0.0000, 0.0200, 0.0000, 0.0000 FROM assets;
