# Module Development Plan: `oenexa-asset-service`

**Role:** Core Service — Asset Master Catalog, Network Registry & Market Stats  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (2):** `AdminAssetController.java`, `AssetController.java`
- **Services / Engines (14):** `AssetServiceApplication.java`, `AssetCatalogQueryService.java`, `AssetConfigurationHelper.java`, `AssetDiscoveryService.java`, `AssetDiscoveryServiceImpl.java`, `AssetMasterCatalog.java`, `AssetQueryHelper.java`, `AssetResponseMapper.java`, `AssetService.java`, `AssetServiceImpl.java`, `AssetSupplySyncScheduler.java`, `AssetSyncPersistenceHelper.java`
- **Entities / Models (16):** 16 files
- **Database Migrations (0):** None yet
- **Test Files (7):** 7 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_asset_schema.sql` and move static catalog/supply benchmarks to DB-backed seeds.
2. [ ] Drive `CoinMarketDataServiceImpl` and remaining helpers to 100% JaCoCo coverage (now at **99.03%** — `AssetController`, `AdminAssetController`, `GlobalAssetExceptionHandler`, `AssetSupplySyncScheduler`, `AssetConfigurationHelper`, and `AssetResponseMapper` all verified at **100%** via `AssetServiceCoverageBoostTest`).
3. [x] Expose dynamic asset listing/delisting registry (`DynamicAssetListingService`) without redeployment.

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-asset-service:test :oenexa-asset-service:jacocoTestReport :oenexa-asset-service:jacocoTestCoverageVerification
```
