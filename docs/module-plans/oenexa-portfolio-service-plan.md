# Module Development Plan: `oenexa-portfolio-service`

**Role:** Trading Platform — Real-Time Portfolio Valuation, Balances & PnL Analytics  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `PortfolioController.java`
- **Services / Engines (3):** `PortfolioServiceApplication.java`, `PortfolioService.java`, `PortfolioServiceImpl.java`
- **Entities / Models (2):** 2 files
- **Database Migrations (0):** None yet
- **Test Files (3):** 3 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_portfolio_schema.sql`.
2. [x] Connect portfolio valuation dynamically to `oenexa-market-data-service` (`DynamicPortfolioPriceClient`) with configurable TTL cache (`oenexa.portfolio.price-cache-ttl-ms`).
3. [x] Drive `oenexa-portfolio-service` to 100% JaCoCo coverage (`jacocoTestCoverageVerification` **PASSED at 1.00** with `PortfolioFullCoverageTest`).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-portfolio-service:test :oenexa-portfolio-service:jacocoTestReport :oenexa-portfolio-service:jacocoTestCoverageVerification
```
