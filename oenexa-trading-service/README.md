# `oenexa-trading-service` — Developer Notes

Go-based HTTP & WebSocket trading gateway handling spot order ingestion, margin positions, futures positions, real-time WebSocket market/order broadcasts, and signed API Gateway trust enforcement.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Go 1.26 Service (Gin + Gorilla WebSocket + `kafka-go`) |
| **Default Port** | `${PORT:8084}` (mapped to host `8085:8084` in `docker-compose.prod.yml`) |
| **Go Module** | `github.com/oenexa/trading-service` |
| **Dependencies** | Apache Kafka (`KAFKA_BROKERS`), `oenexa-market-data-service` (`MARKET_DATA_SERVICE_URL`) |
| **Docker Compose** | `Dockerfile.trading` (`docker-compose.prod.yml` service `trading-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-trading-service.md) • [Development Plan](../docs/module-plans/oenexa-trading-service-plan.md) |

---

## Key Files & Components

- `main.go` — loads env configuration, initializes `kafka.EventProducer` and `api.WSHub`, runs background live ticker poller against `MARKET_DATA_SERVICE_URL`, and starts Gin HTTP server.
- `api/handlers.go` — `Router`, `OrderProducer` interface, `/health`, `/ws`, `/api/v1/trading/orders` (`POST`, `DELETE /:orderId`, supports `X-Idempotency-Key`).
- `api/margin.go` — `MarginEngine` (`/api/v1/margin/positions`: open, list, adjust collateral, close; env limits `MAX_MARGIN_LEVERAGE`, `MAINTENANCE_MARGIN_RATIO`).
- `api/futures.go` — `FuturesEngine` (`/api/v1/futures/positions`: open, list, apply funding, close; env limits `MAX_FUTURES_LEVERAGE`, `FUTURES_MAINTENANCE_MARGIN_RATIO`, `FUTURES_DEFAULT_FUNDING_RATE`).
- `api/position_store.go` — thread-safe in-memory position state helpers.
- `api/websocket.go` — `WSHub` broadcasting ticker/orderbook/trade feeds on `/ws`.
- `api/auth_middleware.go` — `GatewayTrustMiddleware` verifying HMAC-SHA256 gateway headers (`X-Oenexa-Sub`, `X-User-Id`, `X-User-Roles`, `X-Oenexa-Gateway-Timestamp`, `X-Oenexa-Gateway-Signature`) when `OENEXA_GATEWAY_TRUST_SECRET` is set.
- `kafka/producer.go` — publishes order created/cancelled events to `KAFKA_ORDER_CREATED_TOPIC`.

---

## Configuration & Gotchas

- **Env Vars:** `PORT`, `KAFKA_BROKERS`, `KAFKA_ORDER_CREATED_TOPIC`, `MARKET_DATA_SERVICE_URL`, `TICKER_SYMBOL`, `TICKER_INTERVAL_MS`, `OENEXA_GATEWAY_TRUST_SECRET`, `MAX_MARGIN_LEVERAGE`, `MAINTENANCE_MARGIN_RATIO`, `MAX_FUTURES_LEVERAGE`, `FUTURES_MAINTENANCE_MARGIN_RATIO`, `FUTURES_DEFAULT_FUNDING_RATE`.
- **Port & Route Note:** Default `PORT` (`8084`) matches `oenexa-asset-service`'s default `SERVER_PORT`. `oenexa-api-gateway` routes `/api/v1/trades/**` to `:8085`, while `handlers.go` exposes `/api/v1/trading/orders`.
- **State Persistence:** Margin and futures engines currently maintain positions in process memory (`sync.RWMutex` maps).

---

## Build, Test & Run

```powershell
cd oenexa-trading-service
go test -v ./...
go run .
```
