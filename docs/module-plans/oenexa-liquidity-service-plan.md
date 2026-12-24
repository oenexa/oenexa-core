# Module Development Plan: `oenexa-liquidity-service`

**Role:** Trading Platform — Cross-Venue Liquidity Aggregation & Smart Order Routing  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `LiquidityController.java`
- **Services / Engines (5):** `LiquidityServiceApplication.java`, `ConsolidatedOrderBookDto.java`, `LiquidityAggregationService.java`, `LiquidityAggregationServiceImpl.java`, `LiquidityVenueRegistry.java`
- **Entities / Models (0):** 0 files
- **Database Migrations (0):** None yet
- **Test Files (3):** 3 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Externalize slippage cap (`oenexa.liquidity.max-slippage-bps`) and fallback price registry (`ConcurrentHashMap` + `updateFallbackPrice`) via dynamic configuration.
2. [ ] Drive `LiquidityAggregationServiceImpl` to 100% JaCoCo coverage.
3. [x] Add latency-aware venue scoring metrics for smart order routing (`LatencyAwareVenueScorer` with EWMA live latency tracking, reliability & fee weights, verified with zero-Mockito BDD tests).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-liquidity-service:test :oenexa-liquidity-service:jacocoTestReport :oenexa-liquidity-service:jacocoTestCoverageVerification
```
