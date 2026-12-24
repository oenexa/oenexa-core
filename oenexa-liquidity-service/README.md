# `oenexa-liquidity-service` — Developer Notes

Liquidity aggregation and Smart Order Routing (SOR) engine querying exchange venues via `oenexa-exchange-integration-service`, consolidating orderbook depth, estimating optimal split routes, and executing child order slices.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service (Stateless / In-Memory Venue Registry) |
| **Default Port** | `${SERVER_PORT:8098}` |
| **Base Package** | `org.oenexa.liquidity` |
| **Integrations** | `oenexa-exchange-integration-service` (`EXCHANGE_SERVICE_URL`), Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`) |
| **Docker Compose** | `Dockerfile.liquidity` (`docker-compose.prod.yml` service `liquidity-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-liquidity-service.md) • [Development Plan](../docs/module-plans/oenexa-liquidity-service-plan.md) |

---

## Key Components

- **Controller:** `LiquidityController` (`/api/v1/liquidity`) — `GET /venues`, `GET /venues/{exchangeId}`, `GET /depth/consolidated/{symbol}`, `POST /route/estimate`, `POST /route/execute`.
- **Services:** `LiquidityAggregationService` / `LiquidityAggregationServiceImpl`, `LiquidityVenueRegistry`.
- **Kafka Producer:** `KafkaLiquidityEventPublisher` -> `EventTopics.TOPIC_LIQUIDITY_EVENTS` (`liquidity-events`: `LIQUIDITY_ORDER_ROUTED`, `LIQUIDITY_ORDER_EXECUTED`).
- **DTOs:** `LiquidityVenueDto`, `ConsolidatedOrderBookDto`, `ConsolidatedPriceLevelDto`, `RouteEstimateRequest`, `RouteEstimateResponse`, `OrderSliceDto`, `ExecuteRouteRequest`, `LiquidityExecutionResult`, `ChildOrderExecutionDto`.

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `KAFKA_BOOTSTRAP_SERVERS`, `EXCHANGE_SERVICE_URL` (`oenexa.services.exchange-service-url`), `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`.
- **Security:** `GET /api/v1/liquidity/venues/**`, `GET /api/v1/liquidity/depth/**`, `/actuator/health/**`, and `SecurityConstants.PUBLIC_URLS` are public; routing/execution endpoints require authentication.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-liquidity-service:test :oenexa-liquidity-service:jacocoTestReport :oenexa-liquidity-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-liquidity-service:bootRun
```
