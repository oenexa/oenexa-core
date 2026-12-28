-- OENEXA Exchange Integration Service — Flyway Migration V2
-- Adds persistent tables for 24/7 self-hosted Bitget Spot Grid Bots, levels, fills, and fail-closed engine state.

CREATE TABLE IF NOT EXISTS exchange_accounts (
    id                  VARCHAR(36)    PRIMARY KEY,
    exchange_id         VARCHAR(32)    NOT NULL UNIQUE,
    exchange_name       VARCHAR(64)    NOT NULL,
    account_tier        VARCHAR(32)    NOT NULL,
    maker_fee_rate      DECIMAL(10, 6) NOT NULL,
    taker_fee_rate      DECIMAL(10, 6) NOT NULL,
    last_latency_ms     INT            NOT NULL,
    status              VARCHAR(32)    NOT NULL,
    websocket_connected BOOLEAN        NOT NULL,
    supported_symbols   TEXT           NOT NULL,
    updated_at          TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS exchange_credentials (
    id                    VARCHAR(36)  PRIMARY KEY,
    exchange_id           VARCHAR(32)  NOT NULL,
    account_label         VARCHAR(64)  NOT NULL,
    api_key_encrypted     VARCHAR(512) NOT NULL,
    api_secret_encrypted  VARCHAR(512) NOT NULL,
    passphrase_encrypted  VARCHAR(512),
    is_testnet            BOOLEAN      NOT NULL DEFAULT FALSE,
    status                VARCHAR(32)  NOT NULL,
    trading_enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS grid_bots (
    id                        VARCHAR(64)    PRIMARY KEY,
    name                      VARCHAR(128)   NOT NULL,
    exchange_id               VARCHAR(32)    NOT NULL,
    symbol                    VARCHAR(32)    NOT NULL,
    mode                      VARCHAR(16)    NOT NULL,
    status                    VARCHAR(32)    NOT NULL,
    lower_price               DECIMAL(24, 8) NOT NULL,
    upper_price               DECIMAL(24, 8) NOT NULL,
    grid_count                INT            NOT NULL,
    grid_step                 DECIMAL(24, 8) NOT NULL,
    total_investment_usdt     DECIMAL(24, 8) NOT NULL,
    stop_loss_price           DECIMAL(24, 8),
    take_profit_price         DECIMAL(24, 8),
    max_daily_loss_usdt       DECIMAL(24, 8),
    last_price                DECIMAL(24, 8),
    base_held                 DECIMAL(24, 8) NOT NULL DEFAULT 0,
    cost_basis_usdt           DECIMAL(24, 8) NOT NULL DEFAULT 0,
    quote_available           DECIMAL(24, 8) NOT NULL DEFAULT 0,
    realized_pnl_usdt         DECIMAL(24, 8) NOT NULL DEFAULT 0,
    daily_realized_pnl_usdt   DECIMAL(24, 8) NOT NULL DEFAULT 0,
    daily_pnl_date            VARCHAR(16)    NOT NULL,
    total_fills               INT            NOT NULL DEFAULT 0,
    last_tick_at              TIMESTAMP      NULL,
    last_error                VARCHAR(512),
    consecutive_tick_failures INT            NOT NULL DEFAULT 0,
    created_at                TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_grid_bots_status ON grid_bots (status);
CREATE INDEX idx_grid_bots_exchange_symbol ON grid_bots (exchange_id, symbol);

CREATE TABLE IF NOT EXISTS grid_bot_levels (
    id               VARCHAR(80)    PRIMARY KEY,
    bot_id           VARCHAR(64)    NOT NULL,
    level_index      INT            NOT NULL,
    price            DECIMAL(24, 8) NOT NULL,
    side             VARCHAR(16)    NOT NULL,
    quantity         DECIMAL(24, 8) NOT NULL,
    filled             BOOLEAN        NOT NULL DEFAULT FALSE,
    pending_order_id   VARCHAR(128),
    pending_order_side VARCHAR(16),
    last_order_id      VARCHAR(128),
    last_filled_at   TIMESTAMP      NULL,
    CONSTRAINT fk_grid_bot_levels_bot FOREIGN KEY (bot_id) REFERENCES grid_bots (id) ON DELETE CASCADE
);

CREATE INDEX idx_grid_bot_levels_bot_idx ON grid_bot_levels (bot_id, level_index);

CREATE TABLE IF NOT EXISTS grid_bot_fills (
    id                   VARCHAR(64)    PRIMARY KEY,
    bot_id               VARCHAR(64)    NOT NULL,
    grid_index           INT            NOT NULL,
    side                 VARCHAR(16)    NOT NULL,
    price                DECIMAL(24, 8) NOT NULL,
    quantity             DECIMAL(24, 8) NOT NULL,
    quote_value_usdt     DECIMAL(24, 8) NOT NULL,
    realized_profit_usdt DECIMAL(24, 8) NOT NULL DEFAULT 0,
    exchange_order_id    VARCHAR(128),
    executed_at          TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_grid_bot_fills_bot FOREIGN KEY (bot_id) REFERENCES grid_bots (id) ON DELETE CASCADE
);

CREATE INDEX idx_grid_bot_fills_bot_exec ON grid_bot_fills (bot_id, executed_at DESC);

CREATE TABLE IF NOT EXISTS bot_engine_state (
    engine_key         VARCHAR(64)  PRIMARY KEY,
    kill_switch_active BOOLEAN      NOT NULL DEFAULT FALSE,
    kill_switch_actor  VARCHAR(128),
    kill_switch_reason VARCHAR(512),
    updated_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
