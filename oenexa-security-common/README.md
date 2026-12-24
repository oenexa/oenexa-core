# `oenexa-security-common` — Developer Notes

Shared `java-library` module providing stateless JWT authentication/filters, API Gateway trust verification, multi-chain HD key/address derivation & signing, and Post-Quantum Cryptography (PQC) primitives (`ML-DSA-65`, `ML-KEM-768`).

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Shared Java Library (`java-library`, non-executable) |
| **Java / Build** | Java 25 LTS / Gradle (`:oenexa-security-common`) |
| **Base Package** | `org.oenexa.security` |
| **Depends On** | `:oenexa-common` |
| **Further Reading** | [Development Plan](../docs/module-plans/oenexa-security-common-plan.md) • [PQC Migration Plan](../docs/security/PQC_END_TO_END_MIGRATION_PLAN.md) • [Crypto Inventory](../docs/security/CRYPTO_INVENTORY.md) |

---

## Key Packages & Components

- **Stateless Auth & JWT (`org.oenexa.security.jwt`, `config`, `model`, `annotation`, `gateway`)**:
  - `JwtTokenProvider`, `JwtProperties`, `JwtAuthenticationFilter`, `OenexaStatelessAuthFilter`.
  - `GatewayTrustVerifier` — verifies HMAC-signed gateway identity forwarding headers (`X-Oenexa-Sub`, `X-User-Id`, `X-User-Roles`, `X-Oenexa-Gateway-Timestamp`, `X-Oenexa-Gateway-Signature`).
  - `SecurityConstants` — defines `TOKEN_PREFIX`, `HEADER_STRING`, and `PUBLIC_URLS` (`/api/v1/auth/**`, `/.well-known/jwks.json`, `/actuator/health`, `/actuator/info`, `/v3/api-docs/**`).
  - `AuthenticatedUser`, `UserPrincipal`, `@CurrentUser`, `SecurityUtils`.
- **Multi-Chain Custody & Signing (`org.oenexa.security.custody`)**:
  - `Bip32HdKeyEngine`, `Secp256k1Curve`, `Keccak256`, `Ripemd160`.
  - `RealMultiChainAddressDeriver`, `RealBitcoinSegWitSigner`, `RealEvmCustodySigner`.
  - `CustodyKeyVaultSpi`, `MlKemCustodyKeyVault`.
- **Post-Quantum Cryptography (`org.oenexa.security.pqc`)**:
  - `MlDsa65WalletSignatureVerifier` — ML-DSA-65 signature verification for PQC wallet bindings.
  - `MlKem768EnvelopeCipher` — ML-KEM-768 key encapsulation envelope encryption (via BouncyCastle).
  - `NodeRpcPqcSignatureVerifier`, `PqcWalletAddressVerifier`, `PqcWalletBindingChallengeService`.

---

## Developer Guidelines & Gotchas

- **Gateway Trust vs Direct JWT:** Services wiring `OenexaStatelessAuthFilter` validate either bearer JWTs via `JwtTokenProvider` or signed gateway headers via `GatewayTrustVerifier` when a trust secret is configured.
- **No Mockito:** Follow BDD Given–When–Then tests with real BouncyCastle / JJWT primitives or simple manual stubs. Root build enforces `1.00` JaCoCo coverage.

---

## Build & Test

```powershell
# Windows
.\gradlew.bat :oenexa-security-common:test :oenexa-security-common:jacocoTestReport :oenexa-security-common:jacocoTestCoverageVerification

# Linux / macOS
./gradlew :oenexa-security-common:test :oenexa-security-common:jacocoTestReport :oenexa-security-common:jacocoTestCoverageVerification
```
