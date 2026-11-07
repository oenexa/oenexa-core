CREATE TABLE IF NOT EXISTS oms_orders (
    id VARCHAR(36) PRIMARY KEY,
    client_order_id VARCHAR(128) NOT NULL UNIQUE,
    user_id VARCHAR(64) NOT NULL,
    symbol VARCHAR(32) NOT NULL,
    side VARCHAR(16) NOT NULL,
    order_type VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    price DECIMAL(24, 8),
    stop_price DECIMAL(24, 8),
    quantity DECIMAL(24, 8) NOT NULL,
    executed_quantity DECIMAL(24, 8) NOT NULL DEFAULT 0,
    remaining_quantity DECIMAL(24, 8) NOT NULL,
    executed_vwap DECIMAL(24, 8),
    total_fees DECIMAL(24, 8) NOT NULL DEFAULT 0,
    locked_amount DECIMAL(24, 8) NOT NULL DEFAULT 0,
    locked_currency VARCHAR(16) NOT NULL,
    iceberg_visible_qty DECIMAL(24, 8),
    oco_linked_order_id VARCHAR(36),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_oms_user (user_id),
    INDEX idx_oms_status (status),
    INDEX idx_oms_symbol (symbol)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS oms_child_orders (
    id VARCHAR(36) PRIMARY KEY,
    parent_order_id VARCHAR(36) NOT NULL,
    exchange_id VARCHAR(32) NOT NULL,
    external_order_id VARCHAR(128),
    allocated_quantity DECIMAL(24, 8) NOT NULL,
    executed_quantity DECIMAL(24, 8) NOT NULL DEFAULT 0,
    price DECIMAL(24, 8) NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_oms_child_parent (parent_order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS oms_order_executions (
    id VARCHAR(36) PRIMARY KEY,
    parent_order_id VARCHAR(36) NOT NULL,
    child_order_id VARCHAR(36),
    exchange_id VARCHAR(32) NOT NULL,
    trade_id VARCHAR(128) NOT NULL,
    price DECIMAL(24, 8) NOT NULL,
    quantity DECIMAL(24, 8) NOT NULL,
    fee DECIMAL(24, 8) NOT NULL,
    fee_currency VARCHAR(16) NOT NULL,
    executed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_oms_exec_parent (parent_order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
