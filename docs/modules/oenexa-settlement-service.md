# oenexa-settlement-service — Trade settlement records

**Module type** Java service

## Responsibility

Records settlement results and exchange obligations for trades.

## How it works

1. settleTrade checks for an existing settlement by trade ID and returns it when found.
2. The service derives base and quote currencies from the symbol, calculates the quote amount and fees, and saves a SETTLED record.
3. For an external exchange it updates the stored obligation for the exchange and currency. It publishes settlement lifecycle events.

## Dependencies and behavior

Uses settlement and obligation repositories and a settlement event publisher. The record is a service result and does not by itself establish an external payment.

## Code references

- [SettlementServiceImpl.java](../../oenexa-settlement-service/src/main/java/org/oenexa/settlement/service/SettlementServiceImpl.java)

[Module index](README.md)

