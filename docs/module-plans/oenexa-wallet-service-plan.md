# Module Development Plan: `oenexa-wallet-service`

**Role:** Financial Core — Multi-Wallet Custody, Deposits/Withdrawals, Transfers & PQC Bindings  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (4):** `AdminCustodyController.java`, `AuthController.java`, `PqcWalletBindingController.java`, `WalletController.java`
- **Services / Engines (11):** `WalletServiceApplication.java`, `UserDetailsServiceImpl.java`, `AssetNetworkRegistryService.java`, `AuthService.java`, `HotColdCustodyService.java`, `PqcWalletBindingService.java`, `UserWalletProvisioningService.java`, `WalletDepositAndWithdrawalService.java`, `WalletService.java`, `WalletTransferAndLockService.java`, `WalletAssetPolicyHelper.java`
- **Entities / Models (10):** 10 files
- **Database Migrations (2):** `V1__create_supported_asset_networks.sql`, `V2__create_pqc_wallet_bindings.sql`
- **Test Files (21):** 21 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [ ] Wire `PqcWalletBindingService.isVerifiedNativeBinding` into `WalletDepositAndWithdrawalService` so verified `ML-DSA-65` bindings can perform native ONXC operations while unverified/synthetic addresses remain fail-closed.
2. [ ] Drive `oenexa-wallet-service` to 100% JaCoCo coverage across custody, transfer, and PQC binding services.
3. [ ] Validate Flyway migrations `V1` and `V2__create_pqc_wallet_bindings.sql` against MySQL and H2.

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-wallet-service:test :oenexa-wallet-service:jacocoTestReport :oenexa-wallet-service:jacocoTestCoverageVerification
```
