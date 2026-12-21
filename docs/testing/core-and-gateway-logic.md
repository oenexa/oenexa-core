# Core Business Logic: Common, Security & API Gateway

> Part of the [OENEXA Core Test & Logic Specification](./README.md).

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
