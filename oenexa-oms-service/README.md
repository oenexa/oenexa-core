# `oenexa-oms-service` — Developer Notes

Order Management System (OMS) managing parent/child order lifecycles, pre-trade risk & compliance gating, dynamic market price resolution, execution tracking, and cancellation.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8101}` |
| **Base Package** | `org.oenexa.oms` |
| **Database** | MySQL (`${DB_NAME:oenexa_oms_db}` via `${DB_HOST}:${DB_PORT}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: validate` |
| **Integrations** | `oenexa-market-data-service` (`MARKET_DATA_SERVICE_URL`), Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`, group `oms-service-group`) |
| **Docker Compose** | `Dockerfile.oms` (`docker-compose.prod.yml` service `oms-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-oms-service.md) • [Development Plan](../docs/module-plans/oenexa-oms-service-plan.md) |

---

## Key Components

- **Controller:** `OmsOrderController` (`/api/v1/orders`) — `POST /`, `GET /{orderId}`, `GET /client/{clientOrderId}`, `GET /user/{userId}`, `DELETE /{orderId}`.
- **Services:** `OmsOrderService` / `OmsOrderServiceImpl`, `PreTradeRiskComplianceGate`, `MarketPriceResolver` / `DynamicMarketPriceResolver` (configurable `oenexa.services.market-data.url`, `oenexa.oms.external-oracle-url`, `oenexa.oms.price-cache-ttl-ms`).
- **Entities & Migrations:** `OmsOrderEntity`, `OmsChildOrderEntity`, `OmsExecutionEntity`, `OmsOrderStatus`, `OrderSide`, `OrderType`, and `V1__init_oms_schema.sql` (`oms_orders`).
- **Kafka Producer:** `KafkaOmsEventPublisher` -> `EventTopics.TOPIC_OMS_ORDER_EVENTS` (`oms-order-events`: `OMS_ORDER_CREATED`, `OMS_ORDER_ROUTED`, `OMS_ORDER_PARTIALLY_FILLED`, `OMS_ORDER_FILLED`, `OMS_ORDER_CANCELLED`, `OMS_ORDER_FAILED`).

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `FLYWAY_ENABLED`, `KAFKA_BOOTSTRAP_SERVERS`, `MARKET_DATA_SERVICE_URL`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`.
- **Security:** All `/api/v1/orders/**` endpoints require authentication (`SecurityConstants.PUBLIC_URLS` and `/actuator/health/**` permitted).

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-oms-service:test :oenexa-oms-service:jacocoTestReport :oenexa-oms-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-oms-service:bootRun
```
