# `oenexa-wallet-service` — Developer Notes

Multi-currency wallet provisioning, balances, internal transfers, fund locking/unlocking, deposits/withdrawals, hot/cold custody sweeps & rebalancing, and ML-DSA-65 Post-Quantum Cryptography (PQC) wallet address bindings.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8100}` (`docker-compose.prod.yml` overrides `SERVER_PORT=8084`) |
| **Base Package** | `org.oenexa.wallet` |
| **Database** | MySQL (`wallet_db` via `${MYSQL_HOST}:${MYSQL_PORT}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: ${SPRING_JPA_HIBERNATE_DDL_AUTO:validate}` |
| **Cache / Bus** | Redis (`${REDIS_HOST}:${REDIS_PORT}`), Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`) |
| **Docker Compose** | `Dockerfile.wallet` (`docker-compose.prod.yml` service `wallet-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-wallet-service.md) • [Development Plan](../docs/module-plans/oenexa-wallet-service-plan.md) |

---

## Key Components

- **Controllers:**
  - `WalletController` (`/api/v1/wallets`) — wallet creation, queries, status, lock/unlock, internal transfer, deposit/withdrawal, portfolio summary, deposit addresses.
  - `PqcWalletBindingController` (`/api/v1/wallets/pqc`) — PQC challenge (`POST /challenge`), verification (`POST /verify`), bindings (`GET /bindings`).
  - `AdminCustodyController` (`/api/v1/admin/custody`) — custody vaults, sweep, rebalance (`ROLE_ADMIN`).
  - `AuthController` (`/api/v1/auth`) — local auth endpoints (`register`, `login`).
- **Services:** `WalletService`, `WalletTransferAndLockService`, `WalletDepositAndWithdrawalService`, `UserWalletProvisioningService`, `AssetNetworkRegistryService`, `HotColdCustodyService`, `PqcWalletBindingService`, `JpaPqcChallengeStore`, `PqcBindingApproval`, `WalletSettlementPolicy`, `WalletAssetPolicyHelper`, `AuthService`.
- **Utilities & Resources:** `AddressFormatCatalog`, `CryptoAddressGenerator`, `src/main/resources/address-formats.json`.
- **Entities & Migrations:** `WalletEntity`, `WalletBalanceEntity`, `WalletTransactionEntity`, `WalletAddressEntity`, `SupportedAssetNetworkEntity`, `CustodyVaultEntity`, `CustodySweepEntity`, `PqcWalletBindingEntity`, `PqcWalletChallengeEntity`, `User`, `Role`; Flyway `V1__create_supported_asset_networks.sql`, `V2__create_pqc_wallet_bindings.sql`, `V3__create_pqc_wallet_challenges.sql`.

---

## Kafka Integrations

- **Publishes:** `WalletEventPublisherImpl` -> `EventTopics.TOPIC_WALLET_EVENTS` (`wallet-events`), plus `CUSTODY_*` and `WALLET_*` events.
- **Consumes:**
  - `KycApprovedEventConsumer` -> `{EventTopics.TOPIC_KYC_EVENTS, EventTopics.KYC_APPROVED}` (group `${oenexa.kafka.wallet.kyc-provision-group:oenexa-wallet-kyc-provision-group}`)
  - `TradingEventConsumer` -> `${oenexa.kafka.topics.trading-order-matched:trading.order.matched}` (group `${spring.kafka.consumer.group-id:oenexa-wallet-service-group}`)

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_USER`, `MYSQL_PASSWORD`, `FLYWAY_ENABLED`, `SPRING_JPA_HIBERNATE_DDL_AUTO`, `KAFKA_BOOTSTRAP_SERVERS`, `REDIS_HOST`, `REDIS_PORT`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `GATEWAY_TRUST_SECRET`.
- **Security Note:** `/api/v1/admin/**` requires `ROLE_ADMIN`; `/health` and `SecurityConstants.PUBLIC_URLS` are permitted.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-wallet-service:test :oenexa-wallet-service:jacocoTestReport :oenexa-wallet-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-wallet-service:bootRun
```
