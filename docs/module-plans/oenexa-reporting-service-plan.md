# Module Development Plan: `oenexa-reporting-service`

**Role:** Platform Service — Regulatory, Tax, Financial & Compliance Report Generation  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `ReportController.java`
- **Services / Engines (3):** `ReportingServiceApplication.java`, `ReportService.java`, `ReportServiceImpl.java`
- **Entities / Models (10):** 10 files
- **Database Migrations (0):** None yet
- **Test Files (6):** 6 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_reporting_schema.sql`.
2. [x] Support streaming CSV/PDF/JSON exports with signed integrity checksums (`SHA3-256` via `ReportIntegrityChecksumService`).
3. [x] Verify 100% JaCoCo coverage across report generators (`jacocoTestCoverageVerification` **PASSED at 1.00** with `ReportServiceEdgeCoverageTest`).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-reporting-service:test :oenexa-reporting-service:jacocoTestReport :oenexa-reporting-service:jacocoTestCoverageVerification
```
