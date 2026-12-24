# Module Development Plan: `oenexa-market-data-service`

**Role:** Trading Platform — Real-Time Institutional Price Feeds, Order Books & Trades  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `MarketDataController.java`
- **Services / Engines (8):** `MarketDataServiceApplication.java`, `OrderBookSnapshot.java`, `MarketDataService.java`, `PriceFeedService.java`, `InstitutionalPriceFeedServiceImpl.java`, `LiveMarketDataFeeder.java`, `MarketDataServiceImpl.java`, `SyntheticMarketDataGenerator.java`
- **Entities / Models (5):** 5 files
- **Database Migrations (0):** None yet
- **Test Files (5):** 5 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_market_data_schema.sql` for historical OHLCV/ticker snapshots.
2. [x] Add multi-venue dynamic oracle failover (`MultiVenueOracleFailoverService`) with ordered live venue endpoints via `@Value`.
3. [ ] Drive `InstitutionalPriceFeedServiceImpl` to 100% JaCoCo coverage.

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-market-data-service:test :oenexa-market-data-service:jacocoTestReport :oenexa-market-data-service:jacocoTestCoverageVerification
```
