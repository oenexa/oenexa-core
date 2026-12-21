# Mandatory BDD, TDD & Zero-Mock Testing Standards

> Part of the [OENEXA Core Test & Logic Specification](./README.md).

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
