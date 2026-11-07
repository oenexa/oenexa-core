-- ═══════════════════════════════════════════════════
-- OENEXA™ — Database Initialization Script
-- Creates all per-service databases on first run
-- ═══════════════════════════════════════════════════

CREATE DATABASE IF NOT EXISTS identity_db   CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS user_db       CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS kyc_db        CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS asset_db      CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS ledger_db     CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS wallet_db     CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS trading_db    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS payment_db    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS security_db   CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS notification_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS audit_db      CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS banking_db    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS compliance_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS oenexa_monitoring CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS oenexa_exchange_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS oenexa_oms_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS oenexa_settlement_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS oenexa_portfolio_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS oenexa_withdrawal_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Grant permissions to application user
CREATE USER IF NOT EXISTS 'oenexa'@'%' IDENTIFIED BY 'oenexa_password';

GRANT ALL PRIVILEGES ON identity_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON user_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON kyc_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON asset_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON ledger_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON oenexa_monitoring.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON oenexa_exchange_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON oenexa_oms_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON oenexa_settlement_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON oenexa_portfolio_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON oenexa_withdrawal_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON wallet_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON trading_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON payment_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON security_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON notification_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON audit_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON banking_db.* TO 'oenexa'@'%';
GRANT ALL PRIVILEGES ON compliance_db.* TO 'oenexa'@'%';

FLUSH PRIVILEGES;
