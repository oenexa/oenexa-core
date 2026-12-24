# Module Development Plan: `oenexa-oms-service`

**Role:** Trading Platform — Order Management, Child Order Slicing (TWAP/VWAP) & Execution Tracking  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `OmsOrderController.java`
- **Services / Engines (5):** `OmsServiceApplication.java`, `DynamicMarketPriceResolver.java`, `MarketPriceResolver.java`, `OmsOrderService.java`, `OmsOrderServiceImpl.java`
- **Entities / Models (6):** 6 files
- **Database Migrations (0):** None yet
- **Test Files (4):** 4 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_oms_schema.sql` for parent/child orders and executions.
2. [x] Enforce pre-trade compliance & risk-engine gatekeeper checks (`PreTradeRiskComplianceGate` enforcing KYC/AML/Sanctions/risk/notional Golden Rule) before routing child orders.
3. [x] Drive `OmsOrderServiceImpl` and `DynamicMarketPriceResolver` to 100% JaCoCo coverage (`jacocoTestCoverageVerification` **PASSED at 1.00** with `OmsFullCoverageTest`).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-oms-service:test :oenexa-oms-service:jacocoTestReport :oenexa-oms-service:jacocoTestCoverageVerification
```
