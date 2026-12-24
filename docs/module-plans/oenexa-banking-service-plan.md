# Module Development Plan: `oenexa-banking-service`

**Role:** Financial Core — Bank Account Linking, Beneficiaries & Fiat Settlement Rails  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `BankingController.java`
- **Services / Engines (4):** `BankingServiceApplication.java`, `BankingService.java`, `BankingValidationAndRailHelper.java`, `BankingServiceImpl.java`
- **Entities / Models (5):** 5 files
- **Database Migrations (0):** None yet
- **Test Files (5):** 5 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_banking_schema.sql`.
2. [x] Enforce compliance Golden Rule verification (`BeneficiaryComplianceGateService`) before approving beneficiary payouts.
3. [x] Verify 100% JaCoCo coverage across banking services and controllers (`jacocoTestCoverageVerification` **PASSED at 1.00**).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-banking-service:test :oenexa-banking-service:jacocoTestReport :oenexa-banking-service:jacocoTestCoverageVerification
```
