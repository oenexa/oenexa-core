# End-to-End Post-Quantum Cryptography (PQC) Migration Plan

**Objective:** Close every remaining classical cryptography gap across `oenexa-node` and `oenexa-core` so wallets, bindings, transport, authentication, secrets/KMS, and shielded privacy proofs are quantum-safe end-to-end (NIST FIPS 203 / 204 / 205 & RFC 10024).

## Roadmap Summary

| Phase | Scope | Target Repositories | Key Deliverables |
| :--- | :--- | :--- | :--- |
| **Phase PQC-1** | Node-to-Core `ML-DSA-65` Proof-of-Possession Binding | `oenexa-node`, `oenexa-core` | **COMPLETE**: WASM `signWalletBindingChallenge`, `onxc_verifyWalletBindingSignature` RPC, `NodeRpcPqcSignatureVerifier`, `V2__create_pqc_wallet_bindings.sql`, `/api/v1/wallets/pqc/{challenge,verify,bindings}` |
| **Phase PQC-2** | Hybrid Post-Quantum Transport Everywhere | `oenexa-core`, `oenexa-node` | **COMPLETE**: Hybrid `X25519+ML-KEM-768` + `ML-DSA-65` P2P handshake (`internal/p2p/hybrid_handshake.go`), east-west `pqc-mtls-policy.yaml`, & automated `X25519MLKEM768` TLS 1.3 audit gate |
| **Phase PQC-3** | Post-Quantum Auth, KMS Wrapping & Artifact Signing | `oenexa-core` | **IN PROGRESS (Core Done)**: `MlKem768EnvelopeCipher` & `PqcVaultEnvelopeService` (FIPS 203 DEK wrapping), `CRYPTO_INVENTORY.md` (NIST IR 8547); remaining: dual-key JWKS & `ML-DSA-65` CI artifact signing |
| **Phase PQC-4** | Post-Quantum Shielded Privacy Proofs (`Groth16` → `STARK`) | `oenexa-node` | **COMPLETE (Versioned Verifier & Governance Sunset)**: `ProofSystemVersion` (`V1_GROTH16_BN254` / `V2_PQ_STARK`), transparent `SHA3-256` FRI transcript prover/verifier (`internal/zk/proof_system_version.go`), & PQC-only sunset policy |
| **Phase PQC-5** | External Cryptographic Audit & CI Gates | `oenexa-node`, `oenexa-core` | **AUTOMATED GATES COMPLETE**: 5-gate `scripts/pre-launch-audit-check.ps1` verifying zero hardcoded secrets, zero Mockito, multi-region/load artifacts, Hybrid TLS 1.3 (`X25519MLKEM768`), & all PQC-1..PQC-4 artifacts across both repos *(external 3rd-party auditor sign-off ready)* |

See [post-quantum-readiness.md](./post-quantum-readiness.md) for current implemented controls and rollback policies.
