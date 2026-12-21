# OENEXA Core — Database Design & Kafka Event Architecture

> Part of the [OENEXA Core Development Process Guides](./README.md).

## 1. Database-per-Service Registry (`MySQL InnoDB` + `Flyway`)

All schemas enforce `spring.jpa.hibernate.ddl-auto=validate` and independent `V{version}__{description}.sql` migrations:

| Service | Database | Tables | Key Tables & Access Pattern |
| :--- | :--- | :---: | :--- |
| Identity | `identity_db` | 7 | `users`, `roles`, `permissions`, `user_roles`, `user_sessions`, `login_audit`, `devices` (read-heavy) |
| User | `user_db` | 1 | `user_profiles` (read-heavy) |
| KYC | `kyc_db` | 3 | `kyc_profiles`, `documents`, `verification_history` (write-moderate) |
| Wallet | `wallet_db` | 4 | `wallets`, `wallet_balances`, `wallet_transactions`, `wallet_addresses` (write-heavy, optimistic locking) |
| Trading | `trading_db` | 5 | `trading_pairs`, `markets`, `orders`, `trades`, `positions` (high read/write) |
| Payment | `payment_db` | 2 | `payments`, `payment_methods` (write-moderate) |
| Security | `security_db` | 4 | `security_events`, `fraud_events`, `risk_scores`, `investigations` (write-heavy) |
| Notification | `notification_db` | 3 | `notifications`, `email_logs`, `sms_logs` (write-heavy) |
| Audit | `audit_db` | 2 | `audit_logs`, `activity_logs` (append-only) |
| Banking | `banking_db` | 4 | `bank_accounts`, `beneficiaries`, `transfers`, `ledger_entries` (double-entry ledger) |

- **Column Standards:** `DECIMAL(36,18)` crypto, `DECIMAL(20,8)` fiat, `VARCHAR(36)` UUIDs, `@Version` optimistic locks on `wallet_balances`, generated `total = available + locked`, encrypted `*_enc` sensitive fields.

## 2. Unified Kafka Topic Registry

Events inherit `BaseEvent` (`eventId`, `eventType`, `timestamp`, `source`) and `DomainEvent` (`entityId`, `entityType`):

| Topic | Producer | Consumers | Key Payload | Partitions | Retention | Codec |
| :--- | :--- | :--- | :--- | :---: | :---: | :--- |
| `user.registered` | Identity | Notification, Audit | `userId`, `email`, `phone` | 6 | 30d | snappy |
| `user.login` | Identity | Security, Audit, Analytics | `userId`, `ip`, `device`, `riskScore` | 12 | 7d | snappy |
| `kyc.submitted` | KYC | Notification, Audit | `userId`, `kycLevel` | 6 | 30d | snappy |
| `kyc.approved` | KYC | Wallet, Notification, Audit | `userId`, `kycLevel`, `tier` | 6 | 30d | snappy |
| `wallet.deposit` | Wallet | Notification, Audit, Analytics | `userId`, `walletId`, `amount`, `currency` | 12 | 90d | snappy |
| `wallet.withdrawal` | Wallet | Notification, Audit, Risk, Analytics | `userId`, `walletId`, `amount` | 12 | 90d | snappy |
| `transfer.initiated` | Wallet | Security, Risk, Audit | `senderId`, `receiverId`, `amount` | 12 | 90d | snappy |
| `transfer.completed` | Wallet | Notification, Audit, Analytics | `transferId`, `status` | 12 | 90d | snappy |
| `order.created` | Trading | Matching Engine, Audit | `orderId`, `pair`, `type`, `side`, `price`, `qty` | 24 | 30d | lz4 |
| `order.filled` | Trading | Notification, Audit, Analytics | `orderId`, `fillPrice`, `fillQty` | 24 | 30d | lz4 |
| `trade.executed` | Matching | Wallet, Market Data, Notification, Audit | `tradeId`, `buyerOrderId`, `sellerOrderId` | 24 | 90d | lz4 |
| `payment.processed` | Payment | Wallet, Notification, Audit | `paymentId`, `amount`, `status` | 12 | 90d | snappy |
| `security.alert` | Security | Notification, Audit, Risk | `userId`, `alertType`, `severity` | 6 | 365d | snappy |
| `fraud.detected` | Security | Notification, Audit, Admin | `userId`, `eventType`, `riskScore` | 6 | 365d | snappy |
