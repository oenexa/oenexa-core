# oenexa-identity-service — Identity and session lifecycle

## Why a login can return without a token

1. `AuthServiceImpl.login` normalizes the email and checks the account lock before comparing the password. A failed password increments the failure count and can trigger a time-limited lock. Check the audit outcome and committed state when diagnosing a failure.
2. An inactive account is denied. With MFA enabled and no code supplied, the response requests a second factor and carries no access or refresh token. A wrong code fails verification. Keep the challenge out of application logs.
3. On success the service clears the failure count, records login metadata, builds the principal, issues tokens, creates a session and requests publication of a login event. Check delivery separately.
4. Refresh requires a valid token, active session and active account. The implementation returns a new access token alongside the existing refresh token. Logout deactivates the session. Test refresh after logout independently of access-token expiration.

## Developer check

Use a test account with MFA enabled. Exercise missing, invalid and valid codes, then logout and attempt refresh. Compare session state and audit outcomes without recording codes, tokens or passwords. A successful login does not authorize a financial operation. Continue with [compliance](oenexa-compliance-service.md).

## Source and tests

- [AuthServiceImpl.java](../../oenexa-identity-service/src/main/java/org/oenexa/identity/service/impl/AuthServiceImpl.java)
- [IdentityMfaAndSessionService.java](../../oenexa-identity-service/src/main/java/org/oenexa/identity/service/impl/IdentityMfaAndSessionService.java)
- [AuthSessionAndMfaIntegrationTest.java](../../oenexa-identity-service/src/test/java/org/oenexa/identity/service/impl/AuthSessionAndMfaIntegrationTest.java)

[Module index](README.md) · [Repository directory](../development-process/08-repository-logic.md)
