# `oenexa-matching-engine` — Developer Notes

Go-based ultra-low-latency Price-Time FIFO in-memory orderbook matching engine consuming order events from Kafka and publishing matched trade executions and cancellation confirmations.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Go 1.26 Worker Service (`segmentio/kafka-go`, no HTTP listener) |
| **Go Module** | `github.com/oenexa/matching-engine` |
| **Dependencies** | Apache Kafka (`KAFKA_BROKERS`) |
| **Docker Compose** | `Dockerfile.matching` (`docker-compose.prod.yml` service `matching-engine`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-matching-engine.md) • [Development Plan](../docs/module-plans/oenexa-matching-engine-plan.md) |

---

## Key Files & Components

- `main.go` — initializes `orderbook.NewOrderBookRegistry`, `kafka.NewTradeProducer`, and starts `kafka.NewEventConsumer`.
- `orderbook/orderbook.go` — Price-Time FIFO `OrderBook` matching logic (`Buy`/`Sell`, `Trade` generation).
- `orderbook/registry.go` — `OrderBookRegistry` managing per-symbol orderbooks and `CancelOrder`.
- `orderbook/snapshot_store.go` — snapshot persistence/serialization support for orderbook state.
- `kafka/consumer.go` — `EventConsumer` reading `OrderEventPayload` (`ORDER_CREATED`, `ORDER_CANCELLED` / `Side == "CANCEL"`) from `KAFKA_ORDER_CREATED_TOPIC`.
- `kafka/producer.go` — `TradeProducer` (via `MessageWriter` interface) publishing matched trades and order cancellations to `KAFKA_ORDER_MATCHED_TOPIC`.

---

## Kafka Event Contracts

- **Consumes (`KAFKA_ORDER_CREATED_TOPIC`, default `trading.order.created`, group `KAFKA_CONSUMER_GROUP`):**
  - `OrderEventPayload`: `eventType`, `orderId`, `userId`, `asset`, `side` (`BUY`/`SELL`/`CANCEL`), `size`, `price`, `timestamp`.
- **Publishes (`KAFKA_ORDER_MATCHED_TOPIC`, default `trading.order.matched`):**
  - Trade JSON: `makerOrderId`, `takerOrderId`, `makerUserId`, `takerUserId`, `price`, `size`, `timestamp`.
  - Cancellation JSON: `eventType: "ORDER_CANCELLED"`, `orderId`, `userId`, `asset`.

---

## Configuration & Gotchas

- **Env Vars:** `KAFKA_BROKERS`, `MATCHING_DEFAULT_SYMBOL`, `KAFKA_ORDER_CREATED_TOPIC`, `KAFKA_ORDER_MATCHED_TOPIC`, `KAFKA_CONSUMER_GROUP`.
- **In-Memory Book:** Active resting orders reside in memory; coordinate snapshot restoration (`snapshot_store.go`) across restarts if durable recovery is required.

---

## Build, Test & Run

```powershell
cd oenexa-matching-engine
go test -v ./...
go run .
```
