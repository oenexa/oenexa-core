# Module Development Plan: `oenexa-user-service`

**Role:** Core Service — User Profiles, Preferences, Tiering & Account Lifecycle  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `UserController.java`
- **Services / Engines (3):** `UserServiceApplication.java`, `UserService.java`, `UserServiceImpl.java`
- **Entities / Models (2):** 2 files
- **Database Migrations (0):** None yet
- **Test Files (8):** 8 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_user_schema.sql` for production schema governance.
2. [x] Verify 100% JaCoCo coverage on profile update, tier upgrade, and account suspension flows (`jacocoTestCoverageVerification` **PASSED at 1.00**).
3. [x] Add audit event correlation IDs on all profile mutations (`UserMutationAuditService` wired into `UserServiceImpl`).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-user-service:test :oenexa-user-service:jacocoTestReport :oenexa-user-service:jacocoTestCoverageVerification
```
