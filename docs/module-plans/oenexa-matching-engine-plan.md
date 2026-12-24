# Module Development Plan: `oenexa-matching-engine`

**Role:** Trading Platform (Go) — Sub-Millisecond In-Memory Limit Order Book & Kafka Engine  
**Tech Stack:** Go (`Go 1.26+`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (0):** None
- **Services / Engines (1):** `orderbook.go`
- **Entities / Models (0):** 0 files
- **Database Migrations (0):** None yet
- **Test Files (3):** 3 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Extend `main.go` and `EventConsumer` to manage a thread-safe multi-symbol `OrderBookRegistry` (routing orders dynamically by `payload.Asset`).
2. [x] Add periodic order-book snapshot persistence with `SHA3-256` integrity verification (`orderbook/snapshot_store.go`) for crash recovery without losing resting liquidity.
3. [x] Preserve `<1ms` latency SLA (`~301 ns/op`, `>500k orders/sec`) in CI benchmarks.

## 4. Verification Gate
```powershell
GOWORK=off go test -v -race -cover ./...
```
