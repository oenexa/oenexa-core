# Post-quantum security readiness

**Status = INCOMPLETE.** Core can check an ONXC wallet ownership proof. The binding is only an identity record. It grants no ability to deposit, withdraw, sweep, or settle native funds. Production transport, credential issuance, custody recovery, and compliance checks still require independent evidence.

## What this protects

The ONXC node uses a 1,952-byte raw ML-DSA-65 public key. Its address is the lower-case `0x`-prefixed SHA3-256 digest of those exact bytes. Deriving an address from a user ID and a salt cannot establish a controlled signing key. Never send funds to legacy synthetic addresses.

`PqcWalletAddressVerifier` enforces the raw key length, canonical lower-case hex (optional single `0x` prefix on the key), canonical 32-byte address, algorithm and version. A matching digest alone proves only that the bytes match the address. `MlDsa65WalletSignatureVerifier` imports the raw key through Java 25 JCA `EncodedKeySpec` in RAW format and verifies a 3,309-byte signature. Core then requires independent node confirmation via `onxc_verifyWalletBindingSignature`. The JSON-RPC response must agree on ID, version, boolean validity, algorithm, binding version and canonical address. Malformed, duplicate, oversized and conflicting replies fail closed.

The wallet reserves ONXC currency and the exact native network aliases `OENEXA`, `ONXC`, `OENEXA_PQC` and `OENEXA_SHIELDED`. Database and catalog overrides cannot demote these aliases. The wallet rejects synthetic address generation, native deposits (including supplied destinations), withdrawals and native custody sweeps before crediting or debiting funds. This guard does not validate off-chain transfers or other networks. Existing native entries in `wallet_addresses` can still be read. Inventory, quarantine and reconcile those records before any settlement rollout. Never silently reinterpret bare, upper-case or old 20-byte addresses as verified bindings.

## Wallet client contract

Use an authenticated platform access token with a canonical lower-case UUID claim or a trusted gateway assertion carrying the same signed UUID. Legacy email-only identities are denied. Restrict service ingress to authenticated callers. Gateway HMAC assertions have a limited replay window and do not sign request bodies.

1. POST `/api/v1/wallets/pqc/challenge` with `userId`, `publicKeyHex`, `canonicalAddress`, `algorithm = ML-DSA-65` and `bindingVersion = v1`. The owner must match the authenticated UUID. The service requests a signed compliance assessment before storing a challenge.
2. On the client, check the domain, owner, address and expiration. Pass the exact returned `data.challengeMessage` to the node WASM bridge `signWalletBindingChallenge`. It signs the UTF-8 bytes of `OENEXA:WALLET_BINDING:v1:<owner>:<address>:<nonce>:<expiryEpochMillis>`. The wallet keeps the keystore and unlock password local. Never send a password, seed or private key to Core. Map the bridge's `address` to `canonicalAddress`.
3. POST `/api/v1/wallets/pqc/verify` with `userId`, `challengeId`, `signatureHex` and optionally the same `publicKeyHex`. A separate database transaction claims the challenge once across replicas. Invalid signatures, node errors, expired challenges, replay and revoked approval cannot create a binding. A failed proof attempt requires a new challenge. Only the original challenged public key is stored. The fingerprint is SHA3-256 of its raw bytes, without the address prefix.
4. GET `/api/v1/wallets/pqc/bindings?userId=<owner UUID>` to list metadata. Success returns HTTP 201 for issuance or verification and 200 for a list. Malformed requests return 400, unauthenticated callers 401, denied access or proof 403, and expired, duplicate or consumed records 409.

The challenge lifetime is five minutes. Expiry is exclusive and is checked again after remote verification and approval. The database retains claim timestamps for reconciliation. Plan retention, capacity limits and rate limits for the challenge endpoint. Monitor `PQC_CHALLENGE_ISSUED`, `PQC_BINDING_VERIFIED`, `PQC_WALLET_BINDING_REJECTED`, `PQC_COMPLIANCE_DENIED`, `PQC_NODE_VERIFICATION_FAILED` and `PQC_NATIVE_OPERATION_REJECTED`. Correlate challenge and evaluation IDs without recording credentials or proof bodies.

## Deployment prerequisites

- Back up the wallet schema and verify restoration first. Apply Flyway V2 (bindings) and V3 (challenges) after V1 using the approved migration job. The wallet defaults to Hibernate validation with automatic Flyway disabled. All replicas must share a transactional database and synchronized clocks. H2 MySQL mode tests do not replace staging MySQL migration, restore and race tests.
- Configure `OENEXA_NODE_RPC_URL` to the trusted HTTPS JSON-RPC root `/`. The only HTTP exception is 127.0.0.1 for a local node, which defaults to port 8545. The general-purpose `CHAIN_NODE_URI` is no longer used for proof verification. Configure a dedicated HTTPS endpoint in production.
- Set `OENEXA_COMPLIANCE_BASE_URL` to the HTTPS origin for `/api/v1/compliance/gatekeeper/assess`. Supply `OENEXA_COMPLIANCE_SERVICE_TOKEN` and `OENEXA_AUDIT_HMAC_SECRET` from the secrets manager, with scoped access and rotation. Missing configuration denies binding writes. Each approval covers a zero-amount `WALLET_BINDING` assessment. The current gatekeeper signs the evaluation ID, customer, action, decision and violation count. The other fields rely on authenticated TLS and fresh correlation. The server currently assigns an assumed KYC level and sets PEP success on approved responses. Independent verified KYC, KYB, PEP and other required evidence remain release blockers for financial access.
- The outbound proof and approval HTTPS clients require TLS 1.3 with `X25519MLKEM768`, default certificate trust, hostname verification and no redirects. Both servers or their trusted TLS terminators must support the group. Verify each deployed hop. A Kubernetes ConfigMap or ingress annotation alone cannot prove negotiation, mutual TLS or peer identity.
- `MlKem768EnvelopeCipher` enforces ML-KEM-768 and AES-256-GCM with a fresh encapsulation, 96-bit IV, 128-bit tag and matching associated data. Vault keys held only in process memory cannot support restart recovery. Do not use these as the sole copy of a production wrapping key. Verify KMS/HSM version recovery, rotation, backups and restoration before enabling persistent custody.
- Token signatures, public PKI, partner protocols and artifact verification need their own migrations. A JWKS descriptor alone cannot provide ML-DSA token verification. See the [inventory](CRYPTO_INVENTORY.md) and [migration plan](PQC_END_TO_END_MIGRATION_PLAN.md).

## Reproducible checks

Use JDK 25 with the hybrid TLS group available. Run full suites before coverage verification. Filtered tests replace JaCoCo execution data.

```powershell
.\gradlew.bat --no-daemon :oenexa-security-common:test :oenexa-wallet-service:test :oenexa-withdrawal-service:test
.\gradlew.bat --no-daemon :oenexa-security-common:jacocoTestReport :oenexa-wallet-service:jacocoTestReport :oenexa-withdrawal-service:jacocoTestReport :oenexa-security-common:jacocoTestCoverageVerification :oenexa-wallet-service:jacocoTestCoverageVerification :oenexa-withdrawal-service:jacocoTestCoverageVerification
```

The public-only Go fixture is in `oenexa-security-common/src/test/resources/pqc/node-binding-v1.properties`. Its source hash identifies the exact node bridge. Verify the original and modified messages with `MlDsa65WalletSignatureVerifierTest`. Run the sibling node's signing and RPC tests from its own module with `go test -mod=readonly ./cmd/onx-wallet-wasm ./internal/rpc -run 'Test(Sign|Verify)WalletBinding' -count=1`. The Java integration tests use an isolated loopback node and test compliance responses. Validate the deployed client, node and compliance platform together before rollout.

## Rollback

Block the binding routes at ingress and stop issuance before rolling back application code. Preserve V2/V3 records, verified keys, challenge claims and evaluation history. Keep native settlement blocked and avoid rolling back to a build that can issue synthetic native addresses. A database restore requires reconciliation against the audit log and invalidation of pending challenges before traffic resumes. Never restore an old snapshot as the live replay authority.

## Standards

The design follows [FIPS 204 for ML-DSA](https://csrc.nist.gov/pubs/fips/204/final), [FIPS 203 for ML-KEM](https://csrc.nist.gov/pubs/fips/203/final) and [RFC 10024 for hybrid TLS](https://datatracker.ietf.org/doc/rfc10024/). [NIST IR 8547](https://csrc.nist.gov/pubs/ir/8547/final) guides migration priorities. [FIPS 205](https://csrc.nist.gov/pubs/fips/205/final) defines SLH-DSA as a separate signature family. Use of these algorithms alone provides no FIPS 140-3 certification.

