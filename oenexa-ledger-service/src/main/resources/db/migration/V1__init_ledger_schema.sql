-- OENEXA Ledger Service — Flyway Baseline Migration V1 (Double-Entry Immutable Ledger)
CREATE TABLE IF NOT EXISTS ledger_accounts (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_code    VARCHAR(128) NOT NULL UNIQUE,
    user_id         VARCHAR(128),
    currency        VARCHAR(32)  NOT NULL,
    account_type    VARCHAR(32)  NOT NULL,
    balance         DECIMAL(36, 18) NOT NULL DEFAULT 0,
    version         BIGINT       NOT NULL DEFAULT 0,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_ledger_accounts_user_curr (user_id, currency)
);

CREATE TABLE IF NOT EXISTS ledger_journals (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    journal_uuid    VARCHAR(64)  NOT NULL UNIQUE,
    reference_id    VARCHAR(128) NOT NULL UNIQUE,
    description     VARCHAR(255),
    status          VARCHAR(32)  NOT NULL DEFAULT 'POSTED',
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ledger_entries (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    journal_id      BIGINT       NOT NULL,
    account_id      BIGINT       NOT NULL,
    entry_type      VARCHAR(16)  NOT NULL,
    currency        VARCHAR(32)  NOT NULL,
    amount          DECIMAL(36, 18) NOT NULL,
    entry_hash      VARCHAR(64),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_ledger_entries_journal (journal_id),
    INDEX idx_ledger_entries_account (account_id)
);
