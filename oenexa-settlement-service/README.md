# `oenexa-settlement-service` — Developer Notes

Trade settlement, maker/taker clearing, and inter-exchange obligation reconciliation service.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8102}` |
| **Base Package** | `org.oenexa.settlement` |
| **Database** | MySQL (`${DB_NAME:oenexa_settlement_db}` via `${DB_HOST}:${DB_PORT}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: validate` |
| **Event Bus** | Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`, group `settlement-service-group`) |
| **Docker Compose** | `Dockerfile.settlement` (`docker-compose.prod.yml` service `settlement-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-settlement-service.md) • [Development Plan](../docs/module-plans/oenexa-settlement-service-plan.md) |

---

## Key Components

- **Controller:** `SettlementController` (`/api/v1/settlement`) — `POST /trades`, `GET /trades/{tradeId}`, `GET /user/{userId}`, `GET /obligations`, `POST /obligations/reconcile`.
- **Services:** `SettlementService` / `SettlementServiceImpl`, `SettlementReconciliationService`.
- **Entities & Migrations:** `TradeSettlementEntity`, `ExchangeObligationEntity`, `SettlementStatus`, `ObligationStatus`, and `V1__init_settlement_schema.sql` (`settlement_batches`).
- **Kafka Producer:** `KafkaSettlementEventPublisher` -> `EventTopics.TOPIC_SETTLEMENT_EVENTS` (`settlement-events`: `SETTLEMENT_STARTED`, `SETTLEMENT_COMPLETED`).

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `FLYWAY_ENABLED`, `KAFKA_BOOTSTRAP_SERVERS`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`.
- **Security:** `/api/v1/settlement/obligations/**` requires `ROLE_ADMIN`; trade settlement endpoints require authentication.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-settlement-service:test :oenexa-settlement-service:jacocoTestReport :oenexa-settlement-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-settlement-service:bootRun
```
