# `oenexa-ledger-service` — Developer Notes

Double-entry internal ledger accounting service implementing immutable journals, hash-chain verification, balance locking/unlocking, transfers, and administrative audit reconciliation.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8103}` (`docker-compose.prod.yml` overrides `SERVER_PORT=8087`) |
| **Base Package** | `org.oenexa.ledger` |
| **Database** | MySQL (`ledger_db` via `${MYSQL_HOST}:${MYSQL_PORT}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: ${SPRING_JPA_HIBERNATE_DDL_AUTO:validate}` |
| **Event Bus** | Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`, group `ledger-service`) |
| **Docker Compose** | `Dockerfile.ledger` (`docker-compose.prod.yml` service `ledger-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-ledger-service.md) • [Development Plan](../docs/module-plans/oenexa-ledger-service-plan.md) |

---

## Key Components

- **Controllers:**
  - `LedgerController` (`/api/v1/ledger`) — `GET /balances/{userId}`, `POST /credit`, `POST /debit`, `POST /transfer`, `POST /lock`, `POST /unlock`, `GET /journals`.
  - `AdminLedgerController` (`/api/v1/admin/ledger`) — `GET /audit` (`ROLE_ADMIN`).
- **Services:** `LedgerService` / `LedgerServiceImpl`, `LedgerPostingService`, `LedgerAccountService`, `LedgerQueryAndReconciliationService`, `LedgerHashChainVerifier`.
- **Entities & Migrations:** `LedgerAccountEntity`, `LedgerJournalEntity`, `LedgerEntryEntity` and `V1__init_ledger_schema.sql` (`ledger_accounts`, `ledger_journals`, `ledger_entries`).

---

## Kafka Integrations

- **Publishes:** `KafkaLedgerEventPublisher` -> `EventTopics.TOPIC_LEDGER_EVENTS` (`ledger-events`).
- **Consumes (`LedgerEventConsumer`):**
  - Deposit completion (`WALLET_DEPOSIT_COMPLETED`, `DEPOSIT_CONFIRMED`) with group `${oenexa.kafka.ledger.deposit-group:oenexa-ledger-deposit-group}`.
  - Withdrawal completion (`WALLET_WITHDRAWAL_COMPLETED`) with group `${oenexa.kafka.ledger.withdrawal-group:oenexa-ledger-withdrawal-group}`.

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_USER`, `MYSQL_PASSWORD`, `FLYWAY_ENABLED`, `SPRING_JPA_HIBERNATE_DDL_AUTO`, `KAFKA_BOOTSTRAP_SERVERS`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`.
- **Accounting Invariant:** Never mutate ledger balances directly; all mutations flow through `LedgerPostingService` double-entry journal postings with hash-chain integrity verification.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-ledger-service:test :oenexa-ledger-service:jacocoTestReport :oenexa-ledger-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-ledger-service:bootRun
```
