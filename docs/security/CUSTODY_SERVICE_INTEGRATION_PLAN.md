# Multi-Chain Custody Service Integration Plan

**Objective:** Wire the verified cryptographic custody engines (`Bip32HdKeyEngine`, `RealEvmCustodySigner`, `RealBitcoinSegWitSigner`, `RealMultiChainAddressDeriver`, `MlKemCustodyKeyVault`) and `MultiChainRpcBroadcaster` directly into OENEXA's runtime microservices so withdrawals, deposit address provisioning, and on-chain monitoring execute real cryptographic signing and fail-closed Testnet/Mainnet broadcasting.

---

## Phased Integration Roadmap

| Phase | Scope | Target Modules | Deliverables | Status |
| :--- | :--- | :--- | :--- | :--- |
| **INT-1** | Withdrawal Custody Signing & Broadcast Orchestrator | `oenexa-withdrawal-service` | `CustodyWithdrawalExecutionService` wiring `MlKemCustodyKeyVault` + `RealEvmCustodySigner` / `RealBitcoinSegWitSigner` + `MultiChainRpcBroadcaster`, integrated into `WithdrawalServiceImpl` with fail-closed `CUSTODY_LIVE_BROADCAST_ENABLED` | **COMPLETE** |
| **INT-2** | Live EVM Nonce & EIP-1559 Fee Oracle Client | `oenexa-withdrawal-service` | `EvmRpcNonceAndFeeClient` (`eth_getTransactionCount`, `eth_maxPriorityFeePerGas`, `eth_gasPrice`) wired into `CustodyWithdrawalExecutionService` with dynamic fallback | **COMPLETE** |
| **INT-3** | Watch-Only Deposit Address Provisioning & Monitoring Bridge | `oenexa-blockchain-monitoring-service` | `CustodyWatchAddressService` deriving real EIP-55 / Bech32 / Base58 deposit addresses and registering them idempotently with `MonitoredAddressRepository` | **COMPLETE** |
| **INT-4** | End-to-End Testnet Verification & Pre-Launch Gate | `oenexa-withdrawal-service`, `oenexa-blockchain-monitoring-service`, `scripts/` | `CustodyTestnetE2ETest` (Sepolia + ONXC live JSON-RPC E2E) + Gate 6 in `scripts/pre-launch-audit-check.ps1` (**ALL 6 GATES PASSED**) | **COMPLETE** |

---

## Safety & Governance Invariants
- **Fail-Closed Broadcasting:** `oenexa.custody.live-broadcast-enabled` (`CUSTODY_LIVE_BROADCAST_ENABLED`) defaults to `false`. Live RPC calls only occur when explicitly enabled.
- **Zero Plaintext Seed Persistence:** Master seeds are wrapped at rest in `MlKemCustodyKeyVault` (`ML-KEM-768 + AES-256-GCM`) and zeroized immediately after signing via `deriveAndExecute`.
- **No Premature Finality:** Live-broadcasted withdrawals remain in `BROADCASTED` status until on-chain confirmations are verified by `oenexa-blockchain-monitoring-service`.
- **Zero Mockito & Zero Hardcoded Secrets:** All tests use native stubs and JDK `HttpServer`; all RPC URLs, chain IDs, and key IDs are externalized via Spring properties / environment variables.
