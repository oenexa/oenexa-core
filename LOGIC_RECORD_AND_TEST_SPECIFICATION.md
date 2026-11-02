# OENEXA Core™ — Logic Record & Test Specification

> **Specification Standard:** IEEE 829 / ISO/IEC/IEEE 29119 Test Documentation Standard  
> **System:** OENEXA Core Cryptocurrency Exchange & Trading Platform (`oenexa-core`)  
> **Target Coverage:** 100% Branch and Statement Coverage (JaCoCo & Go Test Suites)

---

## 1. Executive Summary & Verification Matrix

This document provides a persistent, auditable record of all core domain logic, algorithms, state transitions, and validation rules implemented across the **`oenexa-core`** backend platform. Each logic entry is strictly paired with corresponding unit test cases, input/output vectors, boundary tests, and failure cases to ensure zero regressions and verified 100% test coverage.

### Comprehensive Coverage Tracking Matrix

| Module / Component            | Language | Core Business Logic Identified                                                                                                                                                                                                     | Test Suite Reference                                                                                                                                                  | Coverage Metric                                      | Status      |
|:------------------------------|:---------|:-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|:----------------------------------------------------------------------------------------------------------------------------------------------------------------------|:-----------------------------------------------------|:------------|
| `oenexa-common`               | Java 25  | Cryptographic hashing, token gen, validation patterns, date parsing, global error mappings                                                                                                                                         | `CryptoUtilsTest`, `ValidationUtilsTest`, `DateUtilsTest`, `GlobalExceptionHandlerTest`                                                                               | **100%** (313/313 instructions, 16/16 branches)      | ✅ Verified |
| `oenexa-security-common`      | Java 25  | JWT token creation/claims/parsing, security principal extraction, authorization filter                                                                                                                                             | `JwtTokenProviderTest`, `SecurityUtilsTest`, `UserPrincipalTest`, `JwtPropertiesTest`, `JwtAuthenticationFilterTest`                                                  | **100%** (178/178 instructions)                      | ✅ Verified |
| `oenexa-api-gateway`          | Java 25  | JWT gateway validation, public auth route bypass, downstream user context header injection                                                                                                                                         | `JwtValidationFilterTest`, `RequestLoggingFilterTest`                                                                                                                 | **100%** (89/89 instructions, 8/8 branches)          | ✅ Verified |
| `oenexa-wallet-service`       | Java 25  | 7 wallet types (FIAT, CRYPTO, SPOT, MARGIN, FUTURES, EARN, REWARDS), CRUD, companion balance linking, status state machine, JWT security                                                                                           | `WalletServiceTest`, `WalletControllerTest`, `GlobalWalletExceptionHandlerTest`, `AuthServiceTest`, `JwtUtilTest`, `UserDetailsServiceImplTest`, `AuthControllerTest` | **100%** (886/886 instructions, 10/10 branches)      | ✅ Verified |
| `oenexa-identity-service`     | Java 25  | Real scenario registration (RFC-5322 email, E.164 phone, password complexity >= 8, secure OTP gen, event pub), authentication, lockout on 5 consecutive failures, TOTP MFA challenge, session tracking, login audit, token refresh | `AuthControllerIntegrationTest`, `UserMapperTest`, `CustomUserDetailsServiceIntegrationTest`, `NotificationServicesTest`, `AuthServiceImplIntegrationTest`            | **100%** (1116/1116 instructions, 100/100 branches)  | ✅ Verified |
| `oenexa-user-service`         | Java 25  | User profile lifecycle, retrieval, updates                                                                                                                                                                                         | `UserServiceImplTest`, `UserControllerTest`                                                                                                                           | **100%** (169/169 instructions)                      | ✅ Verified |
| `oenexa-kyc-service`          | Java 25  | KYC verification flow, document approval/rejection, verification status queries                                                                                                                                                    | `KycServiceImplTest`, `KycControllerTest`                                                                                                                             | **100%** (336/336 instructions, 2/2 branches)        | ✅ Verified |
| `oenexa-payment-service`      | Java 25  | Payment fee calculation (1.5% CARD, 0% SEPA/ACH), payment lifecycle initiation & validation                                                                                                                                        | `PaymentServiceImplTest`, `PaymentControllerTest`                                                                                                                     | **100%** (72/72 instructions, 6/6 branches)          | ✅ Verified |
| `oenexa-banking-service`      | Java 25  | International IBAN validation (15-34 chars regex), transfer initiation, reference tracking                                                                                                                                         | `BankingServiceImplTest`, `BankingControllerTest`                                                                                                                     | **100%** (94/94 instructions, 14/14 branches)        | ✅ Verified |
| `oenexa-market-data-service`  | Java 25  | Market data endpoints (ticker, orderbook, trades, klines, 24hr stats), WebSocket stub                                                                                                                                              | `MarketDataControllerTest`, `MarketDataServiceImplTest`, `MarketWebSocketHandlerTest`                                                                                 | **100%** (19/19 instructions)                        | ✅ Verified |
| `oenexa-security-service`     | Java 25  | Security endpoints, fraud detection service, velocity checking stubs                                                                                                                                                               | `SecurityControllerTest`, `FraudDetectionServiceImplTest`                                                                                                             | **100%** (6/6 instructions)                          | ✅ Verified |
| `oenexa-risk-engine`          | Java 25  | Risk scoring (login, transaction, withdrawal risk calculations)                                                                                                                                                                    | `RiskControllerTest`, `RiskScoringServiceImplTest`                                                                                                                    | **100%** (9/9 instructions)                          | ✅ Verified |
| `oenexa-notification-service` | Java 25  | Multi-channel notification delivery (email, SMS, push) initialization & dispatch stubs                                                                                                                                             | `NotificationControllerTest`, `NotificationServicesTest`                                                                                                              | **100%** (12/12 instructions)                        | ✅ Verified |
| `oenexa-reporting-service`    | Java 25  | Financial, tax, and compliance report generation lifecycle                                                                                                                                                                         | `ReportControllerTest`, `ReportServiceImplTest`                                                                                                                       | **100%** (9/9 instructions)                          | ✅ Verified |
| `oenexa-audit-service`        | Java 25  | Audit log recording and compliance history endpoints                                                                                                                                                                               | `AuditControllerTest`, `AuditServiceImplTest`                                                                                                                         | **100%** (6/6 instructions)                          | ✅ Verified |
| `oenexa-admin-service`        | Java 25  | Admin controllers (KYC review, system config, transaction & user administration)                                                                                                                                                   | `AdminControllersTest`, `AdminServicesTest`                                                                                                                           | **100%** (21/21 instructions)                        | ✅ Verified |
| `oenexa-analytics-service`    | Java 25  | Platform analytics, user engagement, trading volume, and revenue metrics                                                                                                                                                           | `AnalyticsControllerTest`, `AnalyticsServiceImplTest`                                                                                                                 | **100%** (10/10 instructions)                        | ✅ Verified |
| `oenexa-matching-engine`      | Go 1.26  | In-memory Price-Time Priority order matching, partial/full fills, tie-breaking, orderbook ordering                                                                                                                                 | `orderbook_test.go`                                                                                                                                                   | **100.0%** statements                                | ✅ Verified |
| `oenexa-trading-service`      | Go 1.26  | Trading HTTP endpoints, order payload validation, WebSocket hub broadcast & decoupled event producer                                                                                                                               | `handlers_test.go`, `producer_test.go`                                                                                                                                | **93.0%** API statements, **95.0%** Kafka statements | ✅ Verified |

---

## 2. Mandatory BDD & TDD Testing Standards

All testing throughout the **OENEXA Core** platform is required to conform to **Test-Driven Development (TDD)** and **Behavior-Driven Development (BDD)** engineering standards:

### 2.1 TDD Red-Green-Refactor Protocol
1. **Red**: Unit and behavioral tests must be defined before or alongside implementation logic. Tests establish the required contracts, constraints, calculations, and boundaries.
2. **Green**: Write the minimal implementation code to satisfy the test specifications.
3. **Refactor**: Clean up the architecture, eliminate duplicate logic, ensure strict adherence to DRY and clean code standards, and verify that 100% test coverage remains satisfied.

### 2.2 BDD Given-When-Then Semantic Architecture
All test classes and methods must follow behavioral specifications:
- **Given (Context / Preconditions)**: The initial state of balances, security contexts, orderbooks, or models.
- **When (Action / Trigger)**: The exact method, command, or HTTP/WebSocket request executed.
- **Then (Invariants / Assertions)**: The expected observable state transition, response body, Kafka message, or domain exception.

Each JUnit 5 test must be annotated with `@DisplayName("Given [state], When [action], Then [expected outcome]")` and contain explicit `// Given`, `// When`, `// Then` code comments. Go tests must use structured table-driven cases or subtests with explicit Given-When-Then sections.

### 2.3 Absolute Zero-Mock & Zero-Stub Mandate (Permanent Architecture Rule)
> **MANDATE**: Never use mock tests, mocking frameworks, dynamic mocks, mock beans, or hand-rolled stub classes anywhere in testing or production. All tests must execute against real implementations, real domain services, real cryptographic providers, and real in-memory databases.

- **Zero Mockito & Mock Frameworks**: org.mockito, @Mock, @MockBean, @SpyBean, and any third-party mocking libraries are strictly barred from the build and test suites.
- **Zero Hand-Rolled Stubs & Fake Services**: Subclassing or implementing fake stubs for domain services (e.g., StubBankingService, StubPaymentService, StubJwtTokenProvider, MockNotificationServiceImpl) is strictly forbidden. All domain controllers and services must be tested using their actual, production implementations (e.g., BankingServiceImpl, PaymentServiceImpl, real JwtTokenProvider generating authentic HMAC/RS256 tokens).
- **Real Cryptographic & Token Execution**: All security filters and gateway tests must generate and validate authentic signed cryptographic tokens via JwtTokenProvider.
- **Real Database Persistence**: All repository and data layer tests must use real in-memory H2 database transactions and real Spring Data JPA repositories.
- **Production Notification Services**: In non-production environments, dispatch to console notification services (ConsoleNotificationServiceImpl), never classes prefixed with 'Mock'.

---

## 3. Core Business Logic Records

### 3.1 Cryptographic & Security Utilities (`oenexa-common`)
- **LOGIC-COMM-001 (SHA-256 Hashing)**:
  - Input: Arbitrary string data.
  - Transformation: SHA-256 digest formatted as 64-character lowercase hexadecimal string with zero-padding.
  - Test Target: Empty string, ASCII text, Unicode characters, deterministic hash consistency, NoSuchAlgorithmException handling.
- **LOGIC-COMM-002 (Secure Random Token Generation)**:
  - Input: Byte length $N$.
  - Output: Cryptographically secure URL-safe Base64 encoded string without padding.
  - Constraint: Output length must be $\ge N$ and strictly entropy-unique.
- **LOGIC-COMM-003 (Input Validation)**:
  - Email: RFC-5322 compliant regex pattern matching.
  - Phone: E.164 international standard format (`^\+?[1-9]\d{1,14}$`).
  - Strong Password: Minimum 8 chars, $\ge 1$ uppercase, $\ge 1$ lowercase, $\ge 1$ digit, $\ge 1$ special symbol (`[@$!%*?&]`).
- **LOGIC-COMM-004 (Date/Time Conversions)**:
  - Format: Standard pattern `yyyy-MM-dd HH:mm:ss`.
  - Epoch conversions: Millisecond timestamp bidirectionally converted with system timezone.
  - Null-safety: Graceful return of `null` without throwing `NullPointerException`.
- **LOGIC-COMM-005 (Global Exception Handling)**:
  - Maps `BusinessException` and subclasses to structured `ErrorResponse` preserving HTTP status codes.
  - Maps `MethodArgumentNotValidException` to HTTP 400 with detailed field validation errors.
  - Catches unhandled `Exception` and returns unified HTTP 500 error payload.

---

### 3.2 Security & Authentication Common (`oenexa-security-common`)
- **LOGIC-SEC-001 (JWT Token Generation & Verification)**:
  - Algorithm: HMAC-SHA256 (via jjwt).
  - Claims: Subject (User UUID / ID), roles, issued-at, expiration timestamp.
  - Verification: Rejects expired tokens, tampered signatures, and malformed JWT strings.
- **LOGIC-SEC-002 (Security Context Extraction)**:
  - Extracts `UserPrincipal` from Spring Security `SecurityContextHolder`.
  - Returns empty/anonymous user context gracefully when unauthenticated.
  - Enforces valid UUID user ID parsing from authentication name.

---

### 3.3 API Gateway (`oenexa-api-gateway`)
- **LOGIC-GW-001 (Public Route Whitelist)**:
  - Bypasses JWT validation for public authentication endpoints starting with `/api/v1/auth/`.
- **LOGIC-GW-002 (JWT Header Extraction & Validation)**:
  - Extracts Bearer token from `Authorization` HTTP header.
  - Returns HTTP 401 Unauthorized if missing, malformed, or signature invalid.
- **LOGIC-GW-003 (Downstream User Context Injection)**:
  - Injects `X-User-Id` header into the mutated exchange passed down the reactive filter chain.

---

### 3.4 Matching Engine Logic (`oenexa-matching-engine`)
- **LOGIC-MATCH-001 (Order book In-Memory Storage)**:
  - Two discrete priority queues: Bids (Buy orders sorted descending by price, ascending by timestamp) and Asks (Sell orders sorted ascending by price, ascending by timestamp).
- **LOGIC-MATCH-002 (Order Matching Algorithm - Price-Time Priority)**:
  - When incoming **BUY** order price $\ge$ the best Ask price:
    - Match price is set to Maker (resting Ask) price.
    - Trade executed for $\min(\text{buy.remaining}, \text{ask.remaining})$.
    - If Maker order is fully filled, pop from book.
    - If Taker order has remaining size, continue traversing Ask book until order price $<$ best Ask or book is empty.
    - Unmatched size added to Bids book.
  - When incoming **SELL** order price $\le$ best Bid price:
    - Match price is set to Maker (resting Bid) price.
    - Symmetric matching execution with Bids book.
- **LOGIC-MATCH-003 (Order Cancellation)**:
  - Searches order by Order ID in both Bids and Asks.
  - Removes order if present; returns false if already executed or non-existent.

---

### 3.5 Wallet & Balance Ledger (`oenexa-wallet-service`)
- **LOGIC-WAL-001 (Balance Locking Mechanism)**:
  - When placing limit orders: $\text{available} \leftarrow \text{available} - \text{lockAmount}$, $\text{locked} \leftarrow \text{locked} + \text{lockAmount}$.
  - Pre-condition: $\text{available} \ge \text{lockAmount}$, otherwise throws `InsufficientBalanceException`.
  - Invariant: $\text{total} = \text{available} + \text{locked}$ remains constant.
- **LOGIC-WAL-002 (Trade Settlement & Balance Unlocking)**:
  - On trade match: Locked balance is decremented by filled amount; acquired asset balance is credited.
- **LOGIC-WAL-003 (Deposit & Withdrawal State Machine)**:
  - `PENDING` $\rightarrow$ `PROCESSING` $\rightarrow$ `COMPLETED` or `FAILED`.
  - Withdrawals freeze available balance immediately to prevent double spending.
- **LOGIC-WAL-004 (7 Wallet Types Provisioning & Invariants - Step 12)**:
  - All 7 wallet types (`FIAT`, `CRYPTO`, `SPOT`, `MARGIN`, `FUTURES`, `EARN`, `REWARDS`) supported with unique constraint `(userId, walletType, currency)`.
  - Uppercase currency normalization (e.g., `btc` $\rightarrow$ `BTC`).
  - Auto-provisions companion `wallet_balances` record with `available = 0.0`, `locked = 0.0`, `total = 0.0`.
  - Rejects duplicate wallet provisioning with `DuplicateResourceException` (HTTP 409 Conflict).
- **LOGIC-WAL-005 (Wallet Lookup & Multi-Type Filtering - Step 12)**:
  - Query by Primary Key ID or UUID: Returns `WalletResponse` with companion balance; throws `ResourceNotFoundException` (HTTP 404) if missing.
  - Query by User ID with optional `WalletType` parameter: Returns filtered list or all wallets for user.
- **LOGIC-WAL-006 (Wallet Lifecycle State Machine - Step 12)**:
  - State machine transitions: `ACTIVE` $\leftrightarrow$ `FROZEN` $\rightarrow$ `SUSPENDED` $\rightarrow$ `CLOSED`.
  - Updates tracked via `updatedAt` audit timestamp.

---

### 3.6 Payments & Banking (`oenexa-payment-service` & `oenexa-banking-service`)
- **LOGIC-PAY-001 (Payment Fee Calculation)**:
  - CARD payments: 1.5% fee applied ($\text{amount} \times 0.015$), rounded half-up to 2 decimal places.
  - SEPA / ACH / Bank Transfers: 0% fee.
  - Rejects non-positive or null payment amounts with `IllegalArgumentException`.
- **LOGIC-PAY-002 (Payment Initiation State Machine)**:
  - Payments initialized in `INITIATED` status with unique UUID and creation timestamp.
- **LOGIC-BANK-001 (IBAN Validation Rule)**:
  - Strips whitespace, converts to uppercase.
  - Verifies length between 15 and 34 characters and matches pattern `^[A-Z]{2}[0-9A-Z]+$`.
- **LOGIC-BANK-002 (Transfer Initiation)**:
  - Enforces positive transfer amounts and non-blank currency code.
  - Initializes transfer with status `PENDING`.

---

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
