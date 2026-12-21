# Core Business Logic: KYC, Risk, Security & Identity Lifecycle

> Part of the [OENEXA Core Test & Logic Specification](./README.md).

### 3.7 KYC Verification Engine (`oenexa-kyc-service`)
- **LOGIC-KYC-001 (Tier Progression)**:
  - Tier 0: Unverified (Trading disabled).
  - Tier 1: Email & phone verified (Daily withdrawal limit: \$2,000).
  - Tier 2: Government ID & proof of address approved (Daily withdrawal limit: \$50,000).
  - Tier 3: Enhanced due diligence & source of funds (Unlimited).
- **LOGIC-KYC-002 (Automated AML Sanctions Screening)**:
  - Matching against sanction lists; scores $> 0.75$ automatically flag account for manual compliance review.

---

### 3.8 Risk Engine & Fraud Detection (`oenexa-risk-engine` & `oenexa-security-service`)
- **LOGIC-RISK-001 (Pre-Trade Margin Check)**:
  - Margin Requirement: $\text{RequiredMargin} = \frac{\text{PositionSize} \times \text{EntryPrice}}{\text{Leverage}}$.
  - Trade rejected if free collateral $<$ required margin.
- **LOGIC-SEC-001 (Velocity & IP Anomalies)**:
  - More than 5 failed logins within 15 minutes triggers 30-minute account cooldown.
  - Concurrent logins from disparate geographical IP blocks within 1 hour flag high-risk security alert.


---

### 3.9 Identity Service Real Scenario Lifecycle (`oenexa-identity-service`)
- **LOGIC-ID-001 (Real Scenario User Registration)**:
  - Email format validation (RFC-5322), duplicate check (HTTP 409 Conflict).
  - Phone format validation (E.164), duplicate check (HTTP 409 Conflict).
  - Password complexity: $\ge 8$ characters with at least one uppercase letter, one lowercase letter, one number, and one special character.
  - Cryptographically secure 6-digit numeric OTP generation (`SecureRandom.nextInt(900000) + 100000`) with 15-minute expiration timestamp.
  - Multichannel notification dispatch (email OTP + optional SMS OTP).
  - Kafka domain event emission (`user.registered`).
- **LOGIC-ID-002 (Real Scenario Authentication & Brute Force Lockout)**:
  - Credential verification with BCrypt `PasswordEncoder`.
  - Account status check (`ACTIVE` permitted; `SUSPENDED`, `LOCKED`, `CLOSED` rejected).
  - Brute force protection: consecutive failed attempts increment `failedLoginCount`; 5 consecutive failed attempts trigger a 30-minute account lockout (`lockedUntil`).
  - Automatic lockout expiration: when lock duration elapses, failed count is reset and valid login succeeds.
  - Multi-Factor Authentication (TOTP): when `mfaEnabled` is true, login without code triggers `mfaRequired: true` challenge; valid code returns tokens.
  - Audit logging: writes `LoginAuditEntity` with status (`SUCCESS`, `FAILED`, `LOCKED`, `MFA_REQUIRED`), IP address, user agent, failure reason, and timestamp.
  - Session tracking: persists `UserSessionEntity` with active status, refresh token, expiry, and IP.
  - Kafka domain event emission (`user.login`).
- **LOGIC-ID-003 (Email & Phone OTP Verification)**:
  - OTP expiry check ($t \le \text{expiresAt}$).
  - Cryptographic verification against stored OTP.
  - Activates account status from `PENDING` to `ACTIVE` upon email verification.
  - Invalidates OTP upon successful verification.
- **LOGIC-ID-004 (Token Refresh & Session Revocation)**:
  - Refresh token validation, active user status verification.
  - Issues new access token with 15-minute TTL.
  - Session revocation: deactivates `UserSessionEntity` upon logout.
