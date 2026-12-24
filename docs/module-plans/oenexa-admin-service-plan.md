# Module Development Plan: `oenexa-admin-service`

**Role:** Platform Service — Admin Operations, KYC Review, Launch Governance & Mobile Compatibility  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (5):** `AdminKycController.java`, `AdminLaunchController.java`, `AdminSystemController.java`, `AdminTransactionController.java`, `AdminUserController.java`
- **Services / Engines (10):** `AdminServiceApplication.java`, `AdminKycService.java`, `AdminSystemService.java`, `AdminTransactionService.java`, `AdminUserService.java`, `LaunchRolloutService.java`, `AdminKycServiceImpl.java`, `AdminSystemServiceImpl.java`, `AdminTransactionServiceImpl.java`, `AdminUserServiceImpl.java`
- **Entities / Models (0):** 0 files
- **Database Migrations (0):** None yet
- **Test Files (3):** 3 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Maintain 100% JaCoCo coverage (`jacocoTestCoverageVerification` **PASSED at 1.00**) including `LaunchRolloutService`, `AdminLaunchController`, and `AdminImmutableAuditEmitter`.
2. [x] Persist launch rollout stage and private-beta allowlists in DB via Flyway migration `V1__init_admin_launch_schema.sql`.
3. [x] Emit immutable SHA3-256 hash-chained audit events on every admin action (`AdminImmutableAuditEmitter` wired into `LaunchRolloutService`).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-admin-service:test :oenexa-admin-service:jacocoTestReport :oenexa-admin-service:jacocoTestCoverageVerification
```
