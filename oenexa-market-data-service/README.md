# `oenexa-market-data-service` — Developer Notes

Real-time market data service providing tickers, orderbook depth, recent trades, OHLCV klines, 24h market stats, multi-venue price feed aggregation, Redis caching, and STOMP WebSocket broadcasts.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot + WebSocket Service |
| **Default Port** | `${SERVER_PORT:8099}` |
| **Base Package** | `org.oenexa.marketdata` |
| **Cache / Bus** | Redis (`${REDIS_HOST}:${REDIS_PORT}`), Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`) |
| **Migrations** | `V1__init_market_data_schema.sql` (`market_ticker_snapshots`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-market-data-service.md) • [Development Plan](../docs/module-plans/oenexa-market-data-service-plan.md) |

---

## Key Components

- **Controller:** `MarketDataController` (`/api/v1/market`) — `GET /ticker`, `GET /orderbook`, `GET /trades`, `GET /klines`, `GET /24hr`.
- **WebSocket:** `WebSocketConfig` (STOMP broker on `/topic`) and `MarketWebSocketHandler`.
- **Services:** `MarketDataService` / `MarketDataServiceImpl` (publishes ticker/orderbook updates to `/topic/ticker/{symbol}`, `/topic/ticker`, `/topic/orderbook/{symbol}`), `PriceFeedService`, `InstitutionalPriceFeedServiceImpl` (configurable `oenexa.marketdata.binance.api.url`, `oenexa.node.rpc.url`, `oenexa.marketdata.cache-ttl-ms`), `MultiVenueOracleFailoverService`, `LiveMarketDataFeeder`, `SyntheticMarketDataGenerator`.
- **Kafka Consumer:** `MarketDataConsumer`.
- **Models:** `Ticker`, `OrderBookSnapshot`, `PriceLevel`, `Trade`, `Kline`, `MarketStats`.

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `KAFKA_BOOTSTRAP_SERVERS`, `REDIS_HOST`, `REDIS_PORT`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`, plus `oenexa.marketdata.*` / `oenexa.node.rpc.url`.
- **Security:** `GET /api/v1/market/**`, `/ws/market/**`, `/actuator/health/**`, and `SecurityConstants.PUBLIC_URLS` are permitted (`SecurityConfig`).
- **Build Note:** Does not declare `spring-boot-starter-data-jpa` in `build.gradle.kts` (uses Redis/in-memory caches and Kafka).

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-market-data-service:test :oenexa-market-data-service:jacocoTestReport :oenexa-market-data-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-market-data-service:bootRun
```
