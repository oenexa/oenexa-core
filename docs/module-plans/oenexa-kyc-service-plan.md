# Module Development Plan: `oenexa-kyc-service`

**Role:** Core Service — KYC/KYB Verification, Document Storage & PEP/Sanctions Screening  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `KycController.java`
- **Services / Engines (16):** `KycServiceApplication.java`, `ComplianceDecisionEngine.java`, `KycProviderService.java`, `KycRiskEngine.java`, `KycService.java`, `KycTrustEngine.java`, `PepSanctionsScreeningService.java`, `SourceOfFundsWealthService.java`, `StorageService.java`, `InternalKycProviderServiceImpl.java`, `KycEvaluationCoordinator.java`, `KycMapper.java`
- **Entities / Models (16):** 16 files
- **Database Migrations (0):** None yet
- **Test Files (15):** 15 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_kyc_schema.sql` and externalize sanctions/PEP watchlist loading from DB/config.
2. [ ] Drive `PepSanctionsScreeningService` and `S3StorageServiceImpl` to 100% JaCoCo coverage.
3. [x] Emit signed compliance audit events (`KycComplianceAuditEventService` with `SHA3-256` digest verification) for every KYC tier approval/rejection.

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-kyc-service:test :oenexa-kyc-service:jacocoTestReport :oenexa-kyc-service:jacocoTestCoverageVerification
```
