CREATE TABLE ledger_accounts (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    account_uuid        VARCHAR(36) NOT NULL UNIQUE,
    user_id             BIGINT NULL,
    account_type        VARCHAR(30) NOT NULL,
    currency            VARCHAR(20) NOT NULL,
    balance             DECIMAL(36,18) NOT NULL DEFAULT 0,
    status              VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_ledger_user_curr (user_id, currency),
    INDEX idx_ledger_acct_type (account_type),
    INDEX idx_ledger_status (status)
) ENGINE=InnoDB;

CREATE TABLE ledger_journals (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    journal_uuid        VARCHAR(36) NOT NULL UNIQUE,
    transaction_type    VARCHAR(50) NOT NULL,
    reference_id        VARCHAR(255),
    reference_type      VARCHAR(50),
    currency            VARCHAR(20) NOT NULL,
    total_debit         DECIMAL(36,18) NOT NULL,
    total_credit        DECIMAL(36,18) NOT NULL,
    status              VARCHAR(20) NOT NULL DEFAULT 'POSTED',
    description         VARCHAR(500),
    posted_at           TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_journal_type (transaction_type),
    INDEX idx_journal_ref (reference_id, reference_type),
    INDEX idx_journal_currency (currency),
    INDEX idx_journal_posted (posted_at)
) ENGINE=InnoDB;

CREATE TABLE ledger_entries (
    id                  BIGINT PRIMARY KEY AUTO_INCREMENT,
    entry_uuid          VARCHAR(36) NOT NULL UNIQUE,
    journal_id          BIGINT NOT NULL,
    account_id          BIGINT NOT NULL,
    direction           VARCHAR(10) NOT NULL,
    amount              DECIMAL(36,18) NOT NULL,
    balance_before      DECIMAL(36,18) NOT NULL,
    balance_after       DECIMAL(36,18) NOT NULL,
    created_at          TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (journal_id) REFERENCES ledger_journals(id) ON DELETE CASCADE,
    FOREIGN KEY (account_id) REFERENCES ledger_accounts(id),
    INDEX idx_entry_account (account_id),
    INDEX idx_entry_direction (direction),
    INDEX idx_entry_created (created_at)
) ENGINE=InnoDB;

-- Pre-seed System Master Accounts across all 15 premier crypto assets
INSERT INTO ledger_accounts (account_uuid, user_id, account_type, currency, balance, status)
VALUES
-- System Reserves
(UUID(), NULL, 'SYSTEM_RESERVE', 'BTC',   1000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'ETH',  10000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'USDT', 10000000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'USDC', 10000000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'BNB',  100000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'SOL',  100000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'TRX', 10000000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'XRP', 10000000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'MATIC', 1000000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'DOGE', 10000000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'ADA', 10000000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'AVAX', 100000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'DOT',  1000000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'LINK', 1000000.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_RESERVE', 'ATOM', 1000000.000000000000000000, 'ACTIVE'),

-- System Fee Accounts (Accumulators)
(UUID(), NULL, 'SYSTEM_FEE', 'BTC',   0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'ETH',   0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'USDT',  0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'USDC',  0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'BNB',   0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'SOL',   0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'TRX',   0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'XRP',   0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'MATIC', 0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'DOGE',  0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'ADA',   0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'AVAX',  0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'DOT',   0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'LINK',  0.000000000000000000, 'ACTIVE'),
(UUID(), NULL, 'SYSTEM_FEE', 'ATOM',  0.000000000000000000, 'ACTIVE');
