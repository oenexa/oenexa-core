# oenexa-matching-engine — Order matching

**Module type** Go service

## Responsibility

Matches incoming orders against an in-memory order book and publishes resulting trades.

## How it works

1. main creates an order book, a trade producer and a Kafka event consumer.
2. The consumer decodes order events. Cancellation removes a resting order by ID. A normal order is passed to AddOrder.
3. AddOrder matches against the opposite side and rests any remainder. Bids are sorted by descending price and asks by ascending price, with timestamp ordering for equal prices. The consumer publishes each resulting trade.

## Dependencies and behavior

The reviewed book stores slices in memory and uses a mutex around updates. Order lookup and cancellation scan the slices. The book is initialized for one configured default symbol in main.

## Code references

- [main.go](../../oenexa-matching-engine/main.go)
- [orderbook.go](../../oenexa-matching-engine/orderbook/orderbook.go)
- [consumer.go](../../oenexa-matching-engine/kafka/consumer.go)

[Module index](README.md)

