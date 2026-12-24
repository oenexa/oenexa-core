# `oenexa-exchange-integration-service` — Developer Notes

Multi-exchange adapter layer (Bitget Spot v2, Binance, OKX, Bybit, Kraken, Coinbase, KuCoin, Bitstamp), encrypted API credential vault, Spot Grid Trading Bot Engine, Copy Trading, and AI Trading Assistant.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8097}` |
| **Base Package** | `org.oenexa.exchange` |
| **Database** | MySQL (`${DB_NAME:oenexa_exchange_db}` via `${DB_HOST}:${DB_PORT}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: validate` |
| **Event Bus** | Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`, group `exchange-integration-group`) |
| **Docker Compose** | `Dockerfile.exchange` (`docker-compose.prod.yml` service `exchange-integration-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-exchange-integration-service.md) • [Development Plan](../docs/module-plans/oenexa-exchange-integration-service-plan.md) |

---

## Key Components

- **Controllers:**
  - `ExchangeMarketController` (`/api/v1/exchanges`) — `GET /status`, `/{exchangeId}/status`, `/{exchangeId}/ticker/{symbol}`, `/{exchangeId}/orderbook/{symbol}`, `/{exchangeId}/price/{symbol}`, `/{exchangeId}/trades/{symbol}`.
  - `ExchangeTradeController` (`/api/v1/exchanges`) — `POST /{exchangeId}/orders`, `DELETE /{exchangeId}/orders/{exchangeOrderId}`, `GET /{exchangeId}/balances`.
  - `ExchangeCredentialsController` (`/api/v1/exchanges/credentials`) — `POST /`, `POST /{credentialsId}/validate`, `GET /` (`ROLE_ADMIN`).
  - `GridBotController` (`/api/v1/bots`) — `GET /status`, `GET /`, `POST /`, `GET /{id}`, `POST /{id}/start|pause|stop|tick`, `DELETE /{id}`, `POST /kill-switch`.
  - `CopyTradingController` (`/api/v1/copy-trading`) & `AiTradingAssistantController` (`/api/v1/ai-assistant`).
- **Connectors (`org.oenexa.exchange.connector`):** `ExchangeConnectorRegistry`, `AbstractExchangeConnector`, `BitgetConnector` (Bitget Spot v2 HMAC-SHA256 + fail-closed `BITGET_LIVE_TRADING_ENABLED` gate), `BinanceConnector`, `OkxConnector`, `BybitConnector`, `KrakenConnector`, `CoinbaseConnector`, `KuCoinConnector`, `BitstampConnector`.
- **Services:** `ExchangeIntegrationService` / `Impl` (requires configured `EXCHANGE_ENCRYPTION_KEY`; fails closed when missing), `GridBotEngineService` (in-memory `ConcurrentHashMap` + global kill switch), `CopyTradingService`, `AiTradingAssistantService`.
- **Kafka Producer:** `KafkaExchangeEventPublisher` -> `EventTopics.TOPIC_EXCHANGE_EVENTS` (`exchange-events`).
- **Migrations:** `V1__init_exchange_schema.sql` (`exchange_orders`).

---

## Configuration & Environment Variables

- **Required Secret (Fail-Closed):** `EXCHANGE_ENCRYPTION_KEY` (`oenexa.exchange.encryption-key`) has **no hardcoded default**—registering or decrypting credentials fails with `IllegalStateException` if unset.
- **Bitget Safety Gates:** `BITGET_API_KEY`, `BITGET_API_SECRET`, `BITGET_PASSPHRASE`, `BITGET_BASE_URL`, `BITGET_DEMO_MODE` (`true` by default), `BITGET_LIVE_TRADING_ENABLED` (`false` by default — fail-closed).
- **Grid Bot Bounds:** `oenexa.bot.grid.min-grids`, `max-grids`, `min-investment`, `max-investment`.
- **Connector Overrides:** `oenexa.exchange.binance-api-url`, `coinbase-api-url`, `kraken-api-url`, `price-cache-ttl-ms`, `default-fee-rate`, `default-spread-ratio`.
- **Infra:** `SERVER_PORT`, `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `FLYWAY_ENABLED`, `KAFKA_BOOTSTRAP_SERVERS`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`.
- **Persistence Gotcha:** `GridBotEngineService` holds active bots in process memory; restarts do not restore running bots.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-exchange-integration-service:test
.\gradlew.bat :oenexa-exchange-integration-service:bootRun
```
