# End-to-End Post-Quantum Cryptography (PQC) Migration Plan

**Status = INCOMPLETE.** The current evidence covers local checks of specific paths in Core and the node. Keep native settlement on hold until an independent review verifies the complete client, compliance, custody, ledger and node flow.

| Phase | Current scope | Evidence still required |
| --- | --- | --- |
| PQC-1 Wallet binding | Node ML-DSA-65 signing and verification, Core challenge claims, identity and approval checks, wallet migrations V2 and V3 | Deployed wallet integration, MySQL replay and recovery tests, authoritative compliance evidence |
| PQC-2 Transport | Core requires hybrid TLS on the outbound binding and approval clients. Node includes a hybrid peer handshake. | Verify actual group negotiation and identity on each production hop, including ingress, service mesh and peer connections |
| PQC-3 Credentials and key custody | ML-KEM-768 envelopes, wrapping metadata validation and key descriptor support | Durable key recovery and rotation, token signing and verification migration, artifact verification and rollback drills |
| PQC-4 Shielded transactions | Node has versioned proof handling. | Independent review of the deployed verifier, migration rules and retirement of legacy proofs |
| PQC-5 Release assurance | Local tests and repository checks provide partial evidence. | Passing coverage and security gates, integration and load evidence, external review, staged rollback and release approval |

See the [readiness guide](post-quantum-readiness.md) for reproduction steps, limitations and rollback. Track individual boundaries in the [inventory](CRYPTO_INVENTORY.md).
