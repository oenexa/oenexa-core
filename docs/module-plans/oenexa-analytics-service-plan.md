# Module Development Plan: `oenexa-analytics-service`

**Role:** Platform Service — Real-Time Platform Metrics, Trading Volumes & Executive KPIs  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `AnalyticsController.java`
- **Services / Engines (3):** `AnalyticsServiceApplication.java`, `AnalyticsService.java`, `AnalyticsServiceImpl.java`
- **Entities / Models (6):** 6 files
- **Database Migrations (0):** None yet
- **Test Files (7):** 7 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Maintain 100% JaCoCo coverage (verified via `:oenexa-analytics-service:jacocoTestCoverageVerification`).
2. [x] Add Flyway SQL migration `V1__init_analytics_schema.sql` for aggregated metric rollups.
3. [x] Expose multi-region latency & business volume KPIs (`MultiRegionKpiService`).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-analytics-service:test :oenexa-analytics-service:jacocoTestReport :oenexa-analytics-service:jacocoTestCoverageVerification
```
