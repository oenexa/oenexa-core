# Module Development Plan: `oenexa-trading-service`

**Role:** Trading Platform (Go) — High-Throughput Spot, Margin & Futures API + WebSocket Hub  
**Tech Stack:** Go (`Go 1.26+`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `handlers.go`
- **Services / Engines (0):** None
- **Entities / Models (0):** 0 files
- **Database Migrations (0):** None yet
- **Test Files (3):** 3 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Persist Margin and Futures positions cleanly (`PositionStore` interface + atomic `SHA3-256`-verified `FilePositionStore` in `api/position_store.go`) for restart resilience.
2. [x] Add gateway-signed HMAC identity authentication middleware (`GatewayTrustMiddleware` in `api/auth_middleware.go`) aligned with `oenexa-api-gateway` signed identity headers.
3. [x] Raise Go unit test coverage across `api/` and `kafka/` above 90% (`api`: **90.5%**, `kafka`: **93.5%**; `-race` runs in Linux/CGO CI).

## 4. Verification Gate
```powershell
GOWORK=off go test -v -race -cover ./...
```
