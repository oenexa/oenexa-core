# oenexa-trading-service — Trading HTTP and WebSocket API

**Module type** Go service

## Responsibility

Accepts trading requests, publishes order events and serves live updates.

## How it works

1. main starts the WebSocket hub and a ticker polling loop that requests market data on a configured interval.
2. POST /api/v1/trading/orders binds the request, checks the side and publishes an order-created event through OrderProducer.
3. The handler returns ACCEPTED after publication succeeds. Cancellation publishes a cancellation event. Separate route groups manage margin and futures positions.

## Dependencies and behavior

The API uses a Kafka producer interface and in-memory margin and futures engines. An accepted response means the event was queued, not that a match has occurred.

## Code references

- [main.go](../../oenexa-trading-service/main.go)
- [handlers.go](../../oenexa-trading-service/api/handlers.go)
- [margin.go](../../oenexa-trading-service/api/margin.go)
- [futures.go](../../oenexa-trading-service/api/futures.go)

[Module index](README.md)

