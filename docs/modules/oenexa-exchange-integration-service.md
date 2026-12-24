# oenexa-exchange-integration-service — Exchange adapters and bots

**Module type** Java service

## Responsibility

Provides a common interface to exchange connectors and maintains a grid bot engine.

## How it works

1. ExchangeIntegrationServiceImpl loads account records and seeds defaults when the account repository is empty.
2. Ticker, order book and price methods select a connector from ExchangeConnectorRegistry and delegate the request.
3. GridBotEngineService keeps bot state in a concurrent map and returns snapshots of that state. Its create path validates the supplied configuration.

## Dependencies and behavior

Connector behavior varies by venue. The grid bot map is in process memory, so a process restart does not preserve that map.

## Code references

- [ExchangeIntegrationServiceImpl.java](../../oenexa-exchange-integration-service/src/main/java/org/oenexa/exchange/service/ExchangeIntegrationServiceImpl.java)
- [GridBotEngineService.java](../../oenexa-exchange-integration-service/src/main/java/org/oenexa/exchange/bot/GridBotEngineService.java)

[Module index](README.md)

