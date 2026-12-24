# Module Development Plan: `oenexa-risk-engine`

**Role:** Security & Risk Platform — Real-Time Margin Health, Exposure Limits & Liquidation Scoring  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `RiskController.java`
- **Services / Engines (3):** `RiskEngineApplication.java`, `RiskScoringService.java`, `RiskScoringServiceImpl.java`
- **Entities / Models (4):** 4 files
- **Database Migrations (0):** None yet
- **Test Files (4):** 4 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_risk_schema.sql`.
2. [x] Externalize exposure/velocity/whitelist/limit thresholds (`large-tx-threshold`, `extreme-velocity-per-hour`, `high-velocity-per-hour`, `whitelist-cooling-hours`, `daily-limit-warning-ratio`) via `@Value`.
3. [x] Drive `oenexa-risk-engine` to 100% JaCoCo coverage (`jacocoTestCoverageVerification` **PASSED at 1.00** with `RiskScoringEdgeCoverageTest`).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-risk-engine:test :oenexa-risk-engine:jacocoTestReport :oenexa-risk-engine:jacocoTestCoverageVerification
```
