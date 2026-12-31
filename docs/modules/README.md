# OENEXA Core module guide

This guide describes the modules in the current working tree. Each linked page traces a representative flow through the implementation and identifies its collaborators and outputs.

The [development plan](DEVELOPMENT_PLAN.md) records the first increment and the proposed sequence for later work.

## How the platform is organized

The Java projects are registered in [settings.gradle.kts](../../settings.gradle.kts). The trading service and matching engine are separate Go modules. Shared types live in the common library. Services generally expose controllers, call service classes and use repositories or event publishers for their own records and messages.

The pages describe code paths, not a verified deployment. A method that publishes an event does not establish that a consumer received it. Some services also contain fallback or in-memory behavior, which is called out on the relevant page.

## Follow an order

1. The [trading service](oenexa-trading-service.md) accepts an order request and publishes an order event.
2. The [matching engine](oenexa-matching-engine.md) consumes order events, updates its in-memory book and publishes resulting trades.
3. The [order management](oenexa-oms-service.md) and [settlement](oenexa-settlement-service.md) pages describe their own record flows. Check their implementation when tracing how a particular deployment connects these flows.

## Module catalog

### Shared and entry points

| Module | Responsibility |
| --- | --- |
| [oenexa-common](oenexa-common.md) | Shared platform library |
| [oenexa-security-common](oenexa-security-common.md) | Shared authentication, proof verification and challenge claims |
| [oenexa-api-gateway](oenexa-api-gateway.md) | Request entry point and regional metadata |
| [oenexa-identity-service](oenexa-identity-service.md) | Login, MFA, refresh and logout |

### Customers and assets

| Module | Responsibility |
| --- | --- |
| [oenexa-user-service](oenexa-user-service.md) | User profiles |
| [oenexa-kyc-service](oenexa-kyc-service.md) | Customer verification records |
| [oenexa-asset-service](oenexa-asset-service.md) | Asset catalog |

### Financial records and transfers

| Module | Responsibility |
| --- | --- |
| [oenexa-wallet-service](oenexa-wallet-service.md) | Wallet balances and history |
| [oenexa-ledger-service](oenexa-ledger-service.md) | Ledger journals |
| [oenexa-blockchain-monitoring-service](oenexa-blockchain-monitoring-service.md) | Deposit tracking |
| [oenexa-payment-service](oenexa-payment-service.md) | Payment records |
| [oenexa-banking-service](oenexa-banking-service.md) | Banking transfers |
| [oenexa-withdrawal-service](oenexa-withdrawal-service.md) | Withdrawal requests |
| [oenexa-settlement-service](oenexa-settlement-service.md) | Trade settlement records |

### Trading and market data

| Module | Responsibility |
| --- | --- |
| [oenexa-trading-service](oenexa-trading-service.md) | Trading HTTP and WebSocket API |
| [oenexa-matching-engine](oenexa-matching-engine.md) | Order matching |
| [oenexa-oms-service](oenexa-oms-service.md) | Order management |
| [oenexa-market-data-service](oenexa-market-data-service.md) | Market data views |
| [oenexa-exchange-integration-service](oenexa-exchange-integration-service.md) | Exchange adapters and bots |
| [oenexa-liquidity-service](oenexa-liquidity-service.md) | Liquidity estimates |
| [oenexa-portfolio-service](oenexa-portfolio-service.md) | Portfolio positions |
| [oenexa-risk-engine](oenexa-risk-engine.md) | Financial risk scoring |

### Platform operations

| Module | Responsibility |
| --- | --- |
| [oenexa-compliance-service](oenexa-compliance-service.md) | Compliance case workflow |
| [oenexa-security-service](oenexa-security-service.md) | Secret versions, nonce checks and envelope recovery |
| [oenexa-notification-service](oenexa-notification-service.md) | Notification delivery |
| [oenexa-reporting-service](oenexa-reporting-service.md) | Financial reports |
| [oenexa-audit-service](oenexa-audit-service.md) | Activity and audit records |
| [oenexa-admin-service](oenexa-admin-service.md) | Administration and rollout status |
| [oenexa-analytics-service](oenexa-analytics-service.md) | Platform analytics |

## Review scope

Each registered Java project and both Go modules have a guide. The pages cover representative flows. For neighboring services, start with the [repository directory](../development-process/08-repository-logic.md). Confirm runtime wiring and deployed versions independently.

## Maintaining these pages

When changing a flow, update its module page and source links. Record whether data is stored, calculated or held in memory, and distinguish emitted events from confirmed downstream results.

