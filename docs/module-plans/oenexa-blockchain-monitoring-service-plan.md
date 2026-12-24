# Module Development Plan: `oenexa-blockchain-monitoring-service`

**Role:** Financial Core — Multi-Chain RPC Deposit Scanning & Confirmation Tracking  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (2):** `DepositController.java`, `MonitoringController.java`
- **Services / Engines (5):** `MonitoringServiceApplication.java`, `BlockchainMonitoringService.java`, `BlockchainMonitoringServiceImpl.java`, `DepositProcessingService.java`, `DepositProcessingServiceImpl.java`
- **Entities / Models (5):** 5 files
- **Database Migrations (0):** None yet
- **Test Files (6):** 6 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_monitoring_schema.sql` for `monitored_chains` and `blockchain_deposits`.
2. [x] Support dynamic RPC failover lists per chain (`registerFailoverRpcUrls` / `resolveRpcEndpoints` in `BlockchainMonitoringServiceImpl`).
3. [ ] Drive `BlockchainMonitoringServiceImpl` and chain scanners to 100% JaCoCo coverage.

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-blockchain-monitoring-service:test :oenexa-blockchain-monitoring-service:jacocoTestReport :oenexa-blockchain-monitoring-service:jacocoTestCoverageVerification
```
