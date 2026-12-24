# Module Development Plan: `oenexa-withdrawal-service`

**Role:** Trading Platform — Whitelisted Crypto Withdrawals, Sanctions Screening & Admin Approval  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `WithdrawalController.java`
- **Services / Engines (3):** `WithdrawalServiceApplication.java`, `WithdrawalService.java`, `WithdrawalServiceImpl.java`
- **Entities / Models (3):** 3 files
- **Database Migrations (0):** None yet
- **Test Files (3):** 3 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_withdrawal_schema.sql`.
2. [x] Externalize per-asset withdrawal fees, prices, and confirmation counts from static maps to dynamic `ConcurrentHashMap` registries with runtime update APIs (`updateAssetPrice`, `updateAssetWithdrawalFee`, `updateNetworkConfirmations`) and `@Value` defaults.
3. [ ] Drive `WithdrawalServiceImpl` to 100% JaCoCo coverage.

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-withdrawal-service:test :oenexa-withdrawal-service:jacocoTestReport :oenexa-withdrawal-service:jacocoTestCoverageVerification
```
