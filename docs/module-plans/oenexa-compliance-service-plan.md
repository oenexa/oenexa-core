# Module Development Plan: `oenexa-compliance-service`

**Role:** Compliance Platform — Golden Rule Gatekeeper, AML, Sanctions, Travel Rule, UBO & SAR Generation  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (8):** `AmlController.java`, `BlockchainComplianceController.java`, `ComplianceCaseController.java`, `ComplianceGatekeeperController.java`, `CorporateKybController.java`, `DeviceIntelligenceController.java`, `FraudController.java`, `TrustEngineController.java`
- **Services / Engines (37):** `ComplianceServiceApplication.java`, `DeviceIntelligenceDto.java`, `DeviceIntelligenceEntity.java`, `TrustEngineEventPublisher.java`, `TrustEngineEventPublisherImpl.java`, `DeviceIntelligenceRepository.java`, `AmlMonitoringService.java`, `AmlPatternDetectionEngine.java`, `BlockchainComplianceService.java`, `BlockchainRiskEngine.java`, `CaseManagementService.java`, `CaseStateMachineEngine.java`
- **Entities / Models (17):** 17 files
- **Database Migrations (0):** None yet
- **Test Files (45):** 45 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_compliance_schema.sql`.
2. [x] Externalize VASP directory endpoints (`TravelRuleServiceImpl`) via `@Value` dynamic config.
3. [ ] Drive `oenexa-compliance-service` to 100% JaCoCo coverage.

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-compliance-service:test :oenexa-compliance-service:jacocoTestReport :oenexa-compliance-service:jacocoTestCoverageVerification
```
