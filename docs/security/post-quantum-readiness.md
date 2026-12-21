# Post-Quantum Security Readiness

## Status

**Partially implemented; not a claim of end-to-end quantum-safe operation.** This document records the implemented native-wallet control, the current cryptographic boundary, and the remaining cross-repository work required before that claim can be made.

## Purpose and scope

The ONXC node now creates wallets using ML-DSA-65 and derives a native address as `SHA3-256(raw ML-DSA-65 public key)`. Before this change, `oenexa-core` could synthesize an ONXC-looking address from user metadata and SHA-256. Such an address had no corresponding ML-DSA-65 key and was not spendable on the ONXC chain.

This change establishes a shared, versioned verifier in `oenexa-security-common` and makes `oenexa-wallet-service` fail closed for synthetic ONXC address generation and native financial operations. Native ONXC deposits and withdrawals are unavailable until the proof-of-possession binding flow is deployed. It covers the ONXC native-wallet boundary only; it does not replace interoperable RS256 JWTs, classical PKI, ingress TLS, partner APIs, KMS wrapping, or external blockchain schemes.

## Implemented design

- `PqcWalletAddressVerifier` accepts exactly a raw 1,952-byte ML-DSA-65 public key encoded as lower-case hexadecimal, optionally with one lower-case `0x` prefix.
- It derives the canonical native address as lower-case `0x` plus the FIPS 202 SHA3-256 digest of the raw public key, then compares a claimed address in constant time.
- It explicitly requires `algorithm = ML-DSA-65` and `bindingVersion = v1`; no algorithm fallback exists.
- `CryptoAddressGenerator.generateAddress` rejects the exact normalized native aliases `OENEXA`, `ONXC`, `OENEXA_PQC`, and `OENEXA_SHIELDED` instead of returning a synthetic address. `deriveOenexaNativeAddress` is the only native-address derivation entry point.
- Structural native address validation accepts only the canonical 32-byte `0x` lower-case representation emitted by the ONXC wallet WASM API. The node's 20-byte, bare, and upper-case compatibility forms are deliberately not accepted as native wallet bindings; they require an explicit, separately reviewed migration policy.
- The wallet service rejects native address generation, deposits (including caller-supplied `toAddress` values), and withdrawals before an address, credit, transaction, or balance mutation is persisted. Rejections emit a security event log without key material.

The verifier intentionally proves **raw-byte-to-address consistency**, not ML-DSA public-key validity or private-key control. A correctly sized arbitrary byte sequence can produce a matching address. A matching address alone must never authorize a wallet binding, a withdrawal, or a transaction.

There is no current endpoint that can establish a verified native binding. The fail-closed control is an interim protection, not a user-satisfiable feature flag. Off-chain `ONXC` ledger balances, wallet records, and internal transfers are out of scope unless they enter a native-chain address or signing path.

## Required dependencies and next milestones

| Milestone | Owner | Required evidence |
| --- | --- | --- |
| Add a domain-separated `signWalletBindingChallenge` API to `oenexa-node` wallet WASM | Node / wallet client | Cross-language fixture with a raw public key, challenge, ML-DSA-65 signature, and successful verification |
| Add a single-use, expiry-bound challenge and proof-of-possession verifier in core | Core / identity | Migration, replay/expiry/owner-mismatch tests, and signed audit events |
| Persist verified public key, algorithm, binding version, proof reference, and binding time | Wallet / database | Reviewed Flyway migration and restore test |
| Configure hybrid TLS 1.3 at the actual TLS termination point | Platform / ingress | External TLS scan showing a negotiated approved hybrid group and a classical compatibility path |
| Inventory and migrate long-lived asymmetric keys, KMS wrapping, backups, code signing, and partner protocols | Security / platform | Reviewed crypto inventory, migration owners, and retirement dates |

The node currently exports raw ML-DSA-65 public keys. Java 25 can perform ML-DSA operations, but its `KeyFactory` consumes X.509 SubjectPublicKeyInfo rather than the node's raw wire representation. Do not implement a local signature adapter until a deterministic node-to-Java fixture proves serialization and verification compatibility. Until then, proof-of-possession verification belongs at the node boundary or in an explicitly tested adapter.

Before enabling native operations, inventory every existing `wallet_addresses` record for native aliases. Legacy synthetic records are readable today but cannot be used by the guarded deposit or withdrawal flows. Disable, migrate, or explicitly retire them with an approved customer communication and reconciliation plan; never silently reinterpret one as a PQC binding.

## Standards baseline

- [NIST FIPS 203](https://csrc.nist.gov/pubs/fips/203/final): ML-KEM for key establishment and key wrapping.
- [NIST FIPS 204](https://csrc.nist.gov/pubs/fips/204/final): ML-DSA for digital signatures; the ONXC native wallet uses ML-DSA-65.
- [NIST FIPS 205](https://csrc.nist.gov/pubs/fips/205/final): SLH-DSA, an alternate hash-based signature family.
- [NIST IR 8547](https://nvlpubs.nist.gov/nistpubs/IR/2026/NIST.IR.8547.pdf): risk-prioritized crypto inventory and early migration for harvest-now/decrypt-later exposure.
- [RFC 10024](https://datatracker.ietf.org/doc/rfc10024/): hybrid TLS 1.3 named groups, including `X25519MLKEM768`.

The runtime validated for this change is Oracle JDK 25.0.5.0.3. It exposes ML-DSA and ML-KEM through JCA. A FIPS algorithm does not by itself establish FIPS 140-3 compliance; production use must use an approved provider/HSM configuration where that compliance is required.

## Security and operational guidance

- Never accept a native ONXC address created from a user ID, email, deterministic salt, or any other metadata. Require a verified ML-DSA-65 proof of possession before persisting a binding.
- Preserve the raw public-key bytes exactly as emitted by the node for address derivation. Normalize only the outer hexadecimal representation, and reject multiple prefixes, upper-case input, wrong lengths, or alternate hashes.
- Keep native wallet private keys in the client keystore or approved HSM; core services must not receive a seed phrase, keystore password, or raw private key.
- Maintain short-lived classical JWTs during a versioned migration. Do not replace JWS/PKI algorithms without compatibility, key-distribution, and relying-party evidence.
- Configure hybrid TLS at the ingress/load balancer rather than only in service JVM properties, because the repository's Kubernetes ingress terminates public TLS.
- Log binding requests, challenge issuance, proof verification results, key fingerprints, failures, and rollback actions without logging raw private material.

## Validation evidence

The following focused tests are required for this first control:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-25.0.5.0.3'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
.\gradlew.bat --no-daemon :oenexa-security-common:test --tests org.oenexa.security.pqc.PqcWalletAddressVerifierTest
.\gradlew.bat --no-daemon :oenexa-wallet-service:test --tests org.oenexa.wallet.util.CryptoAddressGeneratorTest
.\gradlew.bat --no-daemon :oenexa-wallet-service:test --tests org.oenexa.wallet.service.WalletDepositAndWithdrawalServiceTest
.\gradlew.bat --no-daemon :oenexa-wallet-service:test --tests org.oenexa.wallet.controller.WalletCryptoControllerTest
```

They cover canonical SHA3-256 derivation, wrong/malformed inputs, unsupported algorithm/version rejection, digest-provider failure, fail-closed synthetic ONXC generation, service-level state protection, and HTTP 400 responses.

## Rollback

This change adds no schema migration and creates no persisted PQC wallet binding. If an emergency rollback is required, redeploy the preceding application image and remove the newly introduced callers only after security approval. Do not restore synthetic ONXC address generation as an operational workaround; it creates addresses with no controlled ML-DSA-65 key and risks irreversible loss of funds. The canonical-only validation deliberately rejects prior 20-byte, bare, and upper-case native formats; retain the fail-closed posture until an approved compatibility migration is available.

