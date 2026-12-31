# oenexa-security-common — Shared authentication and wallet proofs

## Follow a wallet challenge

1. Check the caller identity and owner in the [wallet service](oenexa-wallet-service.md). The shared authentication filter accepts signed platform credentials or trusted gateway assertions. A signed identity alone does not bind a particular request body.
2. The address verifier checks the algorithm, version, raw public key and canonical address. The wallet requests compliance approval before issuing the challenge. Store the nonce and expiry in the shared challenge store.
3. The wallet claims the challenge in a separate transaction before node verification. The local verifier checks the exact signed bytes. The node must also accept the proof and return matching metadata. The wallet checks approval again before persisting the binding.
4. Failed verification consumes the claim. Obtain a fresh challenge. Never retry by clearing the stored claim. Keep a binding distinct from a financial posting.

## Developer check

Test concurrent replay, key substitution and a revoked approval. For TLS, exercise a trusted hybrid peer, a classical-only peer and an untrusted certificate. Check the [readiness guide](../security/post-quantum-readiness.md) for database, certificate, rollout and rollback requirements.

## Source and tests

- [GatewayTrustVerifier.java](../../oenexa-security-common/src/main/java/org/oenexa/security/gateway/GatewayTrustVerifier.java)
- [PqcWalletBindingChallengeService.java](../../oenexa-security-common/src/main/java/org/oenexa/security/pqc/PqcWalletBindingChallengeService.java)
- [NodeRpcPqcSignatureVerifier.java](../../oenexa-security-common/src/main/java/org/oenexa/security/pqc/NodeRpcPqcSignatureVerifier.java)
- [JpaPqcChallengeStore.java](../../oenexa-wallet-service/src/main/java/org/oenexa/wallet/service/JpaPqcChallengeStore.java)
- [PqcWalletBindingService.java](../../oenexa-wallet-service/src/main/java/org/oenexa/wallet/service/PqcWalletBindingService.java)
- [HybridTlsHandshakeTest.java](../../oenexa-security-common/src/test/java/org/oenexa/security/pqc/HybridTlsHandshakeTest.java)
- [PqcWalletBindingChallengeServiceTest.java](../../oenexa-security-common/src/test/java/org/oenexa/security/pqc/PqcWalletBindingChallengeServiceTest.java)

[Module index](README.md) · [Repository directory](../development-process/08-repository-logic.md)
