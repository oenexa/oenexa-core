# OENEXA Cryptographic Inventory & PQC Migration Register (NIST IR 8547)

| Asset / Boundary | Repository / Module | Current Algorithm(s) | Quantum-Safe? | Target Algorithm | Owner | Status |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| L1 Transactions & Validator Consensus | `oenexa-node` (`internal/crypto`, `consensus`) | `ML-DSA-65` (FIPS 204), `SHA3-256` | **YES** | `ML-DSA-65` | Blockchain Core | Production-ready |
| L1 Shielded Note Encryption | `oenexa-node` (`internal/shielded`) | `ML-KEM-768` (FIPS 203), `AES-256-GCM` | **YES** | `ML-KEM-768` | Blockchain Core | Production-ready |
| L1 Keystores at Rest | `oenexa-node` (`internal/keystore`) | `Argon2id` + `AES-256-GCM` | **YES** | `Argon2id` + `AES-256-GCM` | Blockchain Core | Production-ready |
| L1 P2P Transport Handshake | `oenexa-node` (`internal/p2p/hybrid_handshake.go`) | `X25519` + `ML-KEM-768` + `ML-DSA-65` + `AES-256-GCM` | **YES (Hybrid)** | `X25519+ML-KEM-768` | Blockchain Core | Implemented (Phase PQC-2) |
| Native Wallet Binding Proof | `oenexa-node` ↔ `oenexa-wallet-service` | `ML-DSA-65` + `SHA3-256` + single-use nonce | **YES** | `ML-DSA-65` | Core / Wallet | Implemented (Phase PQC-1) |
| Public Ingress & East-West mTLS | `oenexa-core` (`kubernetes/base/`) | `TLS 1.3` (`X25519MLKEM768:X25519:P-256`) | **YES (Hybrid)** | `X25519MLKEM768` (RFC 10024) | Platform / Infra | Configured (Phase PQC-2) |
| Vault / KMS DEK Wrapping | `oenexa-security-common`, `oenexa-security-service` | `ML-KEM-768` + `AES-256-GCM` (`PqcVaultEnvelopeService`) | **YES** | `ML-KEM-768` | Security Core | Implemented (Phase PQC-3) |
| Short-Lived API Access JWTs | `oenexa-security-common`, `oenexa-identity-service` | `RS256` (`<= 15m` TTL) | Partial (short-lived) | Dual `RS256` + JWS `ML-DSA-65` | Identity Team | Planned (IETF JOSE PQ) |
| L1 Shielded Privacy ZK Proofs | `oenexa-node` (`internal/zk`) | `Groth16` (BN254 pairing) | **NO** | `V2_PQ_STARK` (Hash-based FRI) | Cryptography Team | Planned (Phase PQC-4) |
| Release Binary & OCI Signing | `oenexa-node` / `oenexa-core` CI | `ML-DSA-65` (`oenexa-node`); OCI cosign (`oenexa-core`) | Partial | `ML-DSA-65` everywhere | DevSecOps | In Progress |
