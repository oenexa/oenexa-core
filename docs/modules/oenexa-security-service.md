# oenexa-security-service — Secret versions and request authentication

## Diagnose a rejected request

`SecurityVaultServiceImpl.validateHmac` checks timestamp drift and nonce reuse before looking up the active key. It computes the expected signature over the payload, nonce and timestamp joined by colons. A match leads to a consumed nonce record with a ten-minute expiry. When investigating failures, compare reason codes, version IDs and clock offsets. Never print the signed payload or key.

| Outcome | First check |
| --- | --- |
| `TIMESTAMP_OUT_OF_BOUNDS` | Compare clock skew with the configured tolerance. |
| `NONCE_ALREADY_USED` | Determine whether the caller retried a completed request. Check the business outcome before retrying. |
| `KEY_NOT_FOUND` | Confirm the requested key name has an active version. |
| `SIGNATURE_MISMATCH` | Compare serialization and algorithm selection using synthetic test inputs. |

## Keep rotation paths separate

The service also includes `PqcVaultEnvelopeService`. It keeps versioned encapsulation key pairs in process memory and selects an active version for wrapping. Opening requires the corresponding version and matching context. Rotation in one instance does not prove restart recovery. Test old and new envelopes, altered context and unavailable versions. Verify externally backed recovery before storing persistent secrets. See [shared security](oenexa-security-common.md) for the library boundary.

## Source and tests

- [SecurityVaultServiceImpl.java](../../oenexa-security-service/src/main/java/org/oenexa/securitysvc/service/impl/SecurityVaultServiceImpl.java)
- [PqcVaultEnvelopeService.java](../../oenexa-security-service/src/main/java/org/oenexa/securitysvc/service/impl/PqcVaultEnvelopeService.java)
- [PqcVaultEnvelopeServiceTest.java](../../oenexa-security-service/src/test/java/org/oenexa/securitysvc/service/impl/PqcVaultEnvelopeServiceTest.java)
- [SecurityVaultServiceImplTest.java](../../oenexa-security-service/src/test/java/org/oenexa/securitysvc/service/impl/SecurityVaultServiceImplTest.java)

[Module index](README.md) · [Repository directory](../development-process/08-repository-logic.md)
