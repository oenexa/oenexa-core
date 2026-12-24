# `oenexa-blockchain-monitoring-service` — Developer Notes

Multi-chain node RPC scanner and deposit monitoring service tracking monitored chains, watched deposit addresses, block confirmations, and emitting deposit lifecycle events.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8106}` (`docker-compose.prod.yml` overrides `SERVER_PORT=8088`) |
| **Base Package** | `org.oenexa.monitoring` |
| **Database** | MySQL (`${SPRING_DATASOURCE_URL}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: validate` |
| **Event Bus** | Apache Kafka (`${SPRING_KAFKA_BOOTSTRAP_SERVERS}`) |
| **Docker Compose** | `Dockerfile.monitoring` (`docker-compose.prod.yml` service `blockchain-monitoring-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-blockchain-monitoring-service.md) • [Development Plan](../docs/module-plans/oenexa-blockchain-monitoring-service-plan.md) |

---

## Key Components

- **Controllers:**
  - `MonitoringController` (`/api/v1/monitoring`) — `GET /chains`, `GET /chains/{blockchain}`, `POST /chains/{blockchain}/scan/{blockNumber}`, `POST /scan-all`, `POST /check-confirmations`, `POST /addresses`, `GET /addresses/user/{userId}`.
  - `DepositController` (`/api/v1/deposits`) — `GET /`, `GET /tx/{txHash}`, `GET /{depositId}`, `POST /simulate`, `POST /tx/{txHash}/confirm`.
- **Scanners (`org.oenexa.monitoring.scanner`)**: `BlockchainScannerRegistry`, `BlockchainNodeScanner`, `OenexaNodeScanner`, `BitcoinNodeScanner`, `EvmNodeScanner`, `SolanaNodeScanner`, `TronNodeScanner`, `RpcClientProvider`, `DefaultRpcClientProvider`.
- **Services:** `BlockchainMonitoringService` / `Impl` (per-chain RPC URLs configurable via `oenexa.blockchain.rpc.*`), `DepositProcessingService` / `Impl`, `CustodyWatchAddressService`.
- **Entities & Migrations:** `MonitoredChainEntity`, `MonitoredAddressEntity`, `BlockchainDepositEntity`, `ChainType`, `DepositStatus` and `V1__init_monitoring_schema.sql` (`monitored_chains`).

---

## Kafka Integrations

- **Publishes (`KafkaDepositEventPublisher`):** `DEPOSIT_DETECTED`, `DEPOSIT_PENDING`, `DEPOSIT_CONFIRMED`, `WALLET_DEPOSIT_COMPLETED`, `BALANCE_UPDATED`, `DEPOSIT_FAILED`.
- **Consumes (`WalletAddressEventConsumer`, `@Profile("!test")`):** `EventTopics.WALLET_ADDRESS_GENERATED` / `wallet.address.generated` / `wallet.assigned` with group `${oenexa.kafka.monitoring.address-watcher-group:oenexa-monitoring-address-watcher-group}`.

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `FLYWAY_ENABLED`, `SPRING_KAFKA_BOOTSTRAP_SERVERS`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`, plus `oenexa.blockchain.rpc.*` overrides for production RPC endpoints.
- **Security:** `GET /api/v1/monitoring/chains/**` and `/actuator/health/**` are public; admin scan/simulation endpoints require `ROLE_ADMIN`; `/api/v1/deposits/**` requires authentication.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-blockchain-monitoring-service:test :oenexa-blockchain-monitoring-service:jacocoTestReport :oenexa-blockchain-monitoring-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-blockchain-monitoring-service:bootRun
```
