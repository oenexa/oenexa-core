# Module Development Plan: `oenexa-audit-service`

**Role:** Platform Service — Immutable Security & Business Event Audit Trail  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `AuditController.java`
- **Services / Engines (3):** `AuditServiceApplication.java`, `AuditService.java`, `AuditServiceImpl.java`
- **Entities / Models (5):** 5 files
- **Database Migrations (0):** None yet
- **Test Files (6):** 6 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_audit_schema.sql` with append-only hash-chain verification (`AuditEventIntegrityService`).
2. [x] Index audit events dynamically into Elasticsearch via `${ELASTICSEARCH_URIS}` (`ElasticsearchAuditIndexer` with multi-node failover and zero-Mockito `HttpServer` BDD tests).
3. [x] Verify 100% JaCoCo coverage across audit ingestion, integrity verification, Elasticsearch indexing, and query APIs (`jacocoTestCoverageVerification` **PASSED at 1.00**).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-audit-service:test :oenexa-audit-service:jacocoTestReport :oenexa-audit-service:jacocoTestCoverageVerification
```
