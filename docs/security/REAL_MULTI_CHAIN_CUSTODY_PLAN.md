# Real Multi-Chain Custody Signer & Testnet Broadcaster Plan

**Objective:** Replace synthetic address generation and simulated withdrawal hashes with real, spendable **BIP-32/BIP-44/BIP-84 HD** (EVM, Bitcoin, Solana, Tron) + **ML-DSA-65** (ONXC) cryptographic key management, **ML-KEM-768** seed encryption at rest, and real **JSON-RPC Testnet/Mainnet transaction broadcasting** with fail-closed safety guards.

---

## Phased Execution Plan

| Phase | Scope | Target Modules | Key Deliverables |
| :--- | :--- | :--- | :--- |
| **CUSTODY-1** | BIP-32 / BIP-44 HD Master & Child Key Derivation + `ML-KEM-768` Seed Sealing | `oenexa-security-common` | **COMPLETE**: `Bip32HdKeyEngine` (RFC 2104 HMAC-SHA512, SLIP-0044 coin paths for BTC/ETH/TRX/SOL, `AutoCloseable` zeroization, official BIP-32 Test Vector 1 verified, `ML-KEM-768` seed sealing) |
| **CUSTODY-2** | Multi-Chain Testnet/Mainnet JSON-RPC Broadcaster & Fail-Closed Guard | `oenexa-withdrawal-service` | **COMPLETE**: `MultiChainRpcBroadcaster` (`eth_sendRawTransaction`, `onxc_sendRawTransaction`, `sendrawtransaction`, fail-closed `CUSTODY_LIVE_BROADCAST_ENABLED` gate) |
| **CUSTODY-3** | Real `secp256k1` / `Ed25519` Address Encoding & Raw Transaction Signing | `oenexa-security-common` | **COMPLETE**: `Keccak256`, `Secp256k1Curve` (RFC 6979 low-S), `Ripemd160`, `RealEvmCustodySigner` (EIP-55 & EIP-1559), `RealMultiChainAddressDeriver` (BIP-173 BTC `bc1q`/`tb1q`, Tron `T...`, RFC 8032 Ed25519 Solana Base58), `RealBitcoinSegWitSigner` (BIP-143 SegWit v0) |
| **CUSTODY-4** | HSM / KMS Post-Quantum Wrapping & Testnet E2E Campaign | `oenexa-security-common`, `oenexa-withdrawal-service` | **COMPLETE**: `CustodyKeyVaultSpi`, `MlKemCustodyKeyVault` (`ML-KEM-768 + AES-256-GCM` with `HsmKeyWrappingHook` for PKCS#11 / Cloud KMS, AAD key-ID/version binding, deterministic zeroization via `deriveAndExecute`) |

---

## Security Invariants
- **Never** log, persist in plaintext, or expose raw seed phrases or private keys.
- Encrypt master HD seeds at rest using `MlKemCustodyKeyVault` (`ML-KEM-768` + `AES-256-GCM` + optional PKCS#11/KMS `HsmKeyWrappingHook`).
- Keep live mainnet/testnet broadcasting **fail-closed** (`CUSTODY_LIVE_BROADCAST_ENABLED=false`) until explicitly armed with authenticated RPC endpoints and compliance approval.
- Zeroize private key and seed byte arrays immediately after signing (`AutoCloseable` `ZeroizableSeed` and `ExtendedPrivateKey`).

---

## Live Testnet E2E Campaign Runbook (Operator Checklist)

To execute a live Testnet deposit -> sweep -> withdrawal verification:

1. **Provision Testnet RPC Endpoints (Env Vars — never hardcode):**
   - `CUSTODY_LIVE_BROADCAST_ENABLED=true`
   - `EVM_SEPOLIA_RPC_URL=<authenticated Sepolia HTTPS RPC>`
   - `BTC_TESTNET_RPC_URL=<authenticated Bitcoin Testnet3/Signet RPC>`
   - `ONXC_TESTNET_RPC_URL=<authenticated oenexa-node Testnet RPC>`
2. **Derive & Fund Testnet Deposit Addresses:**
   - EVM Sepolia: `m/44'/60'/0'/0/0` -> `RealMultiChainAddressDeriver.deriveEvmAddress(...)`
   - Bitcoin Testnet: `m/84'/1'/0'/0/0` -> `RealMultiChainAddressDeriver.deriveBitcoinBech32Address(..., true)`
   - Tron Shasta: `m/44'/195'/0'/0/0` -> `RealMultiChainAddressDeriver.deriveTronAddress(...)`
   - Solana Devnet: `RealMultiChainAddressDeriver.deriveSolanaAddress(...)`
3. **Sign & Broadcast via `MultiChainRpcBroadcaster`:**
   - Sign inside `MlKemCustodyKeyVault.deriveAndExecute(...)` so raw keys are zeroized immediately after signing.
   - Broadcast the returned `signedRawTxHex` / `rawHex` through `MultiChainRpcBroadcaster` and confirm finalization on-chain.
