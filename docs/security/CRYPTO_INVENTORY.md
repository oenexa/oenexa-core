# OENEXA Cryptographic Inventory & PQC Migration Register (NIST IR 8547)

| Asset / Boundary | Repository / Module | Current Algorithm(s) | Evidence scope | Target Algorithm | Owner | Status |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| L1 Transactions & Validator Consensus | `oenexa-node` (`internal/crypto`, `consensus`) | `ML-DSA-65` (FIPS 204), `SHA3-256` | Node implementation | `ML-DSA-65` | Blockchain Core | Deployment and consensus review pending |
| L1 Shielded Note Encryption | `oenexa-node` (`internal/shielded`) | `ML-KEM-768` (FIPS 203), `AES-256-GCM` | Node implementation | `ML-KEM-768` | Blockchain Core | Deployment and recovery review pending |
| L1 Keystores at Rest | `oenexa-node` (`internal/keystore`) | `Argon2id` + `AES-256-GCM` | Symmetric protection | `Argon2id` + `AES-256-GCM` | Blockchain Core | Backup and recovery review pending |
| L1 P2P Transport Handshake | `oenexa-node` (`internal/p2p/hybrid_handshake.go`) | `X25519` + `ML-KEM-768` + `ML-DSA-65` + `AES-256-GCM` | Hybrid design | `X25519+ML-KEM-768` | Blockchain Core | Verify deployed negotiation and trust |
| Native Wallet Binding Proof | `oenexa-node` ↔ `oenexa-wallet-service` | `ML-DSA-65` + `SHA3-256` + single-use nonce | Local interoperability tested | `ML-DSA-65` | Core / Wallet | Proof only. Settlement blocked |
| Public Ingress & East-West mTLS | `oenexa-core` (`kubernetes/base/`) | `TLS 1.3` (`X25519MLKEM768:X25519:P-256`) | Unverified | `X25519MLKEM768` (RFC 10024) | Platform / Infra | Fallback groups configured. Verify each hop |
| Vault / KMS DEK Wrapping | `oenexa-security-common`, `oenexa-security-service` | `ML-KEM-768` + `AES-256-GCM` (`PqcVaultEnvelopeService`) | Local tests | `ML-KEM-768` | Security Core | Verify provider, key retention and recovery |
| Short-Lived API Access JWTs | `oenexa-security-common`, `oenexa-identity-service` | `RS256` (`<= 15m` TTL) | Classical | Dual `RS256` + JWS `ML-DSA-65` | Identity Team | Short TTL does not migrate the signature |
| L1 Shielded Privacy ZK Proofs | `oenexa-node` (`internal/zk`) | `Groth16` (BN254 pairing) | Legacy path remains | `V2_PQ_STARK` (Hash-based FRI) | Cryptography Team | Confirm deployed verifier and legacy retirement |
| Release Binary & OCI Signing | `oenexa-node` / `oenexa-core` CI | `ML-DSA-65` (`oenexa-node`); OCI cosign (`oenexa-core`) | Mixed | `ML-DSA-65` everywhere | DevSecOps | Verify build and release policies |
| Wallet binding and approval HTTPS clients | `oenexa-security-common`, `oenexa-wallet-service` | TLS 1.3 with `X25519MLKEM768` | Loopback handshakes | Authenticated hybrid connections | Core / Wallet | Verify both deployed endpoints and termination points |
| Native settlement | Wallet, withdrawals, monitoring and ledger | ONXC settlement hold | Local tests | Independently verified native settlement | Core / Finance | Keep blocked pending the [release checks](post-quantum-readiness.md) |
