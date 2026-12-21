# OENEXA Core — Coding Conventions & Test Strategy

> Part of the [OENEXA Core Development Process Guides](./README.md). Strict BDD/TDD & Zero-Mock mandates are defined in [`docs/testing/bdd-tdd-and-zero-mock-standards.md`](../testing/bdd-tdd-and-zero-mock-standards.md).

## 1. Java Naming & Annotation Conventions

| Element | Convention | Example |
| :--- | :--- | :--- |
| Package | `org.oenexa.{domain}` | `org.oenexa.identity` |
| Entity / Repository | `{Name}Entity` / `{Name}Repository` (`@Entity @Table`, `@Getter/@Setter` — not `@Data`) | `UserEntity`, `UserRepository` |
| Service / Controller | `{Name}Service` (`{Name}ServiceImpl` `@Service`) / `{Name}Controller` (`@RestController`) | `AuthServiceImpl`, `AuthController` |
| DTO & Mapper | `{Action}Request`, `{Name}Response` (`@Data` / `@Builder`), `{Name}Mapper` | `RegisterRequest`, `UserMapper` |
| Kafka & Migrations | `{Domain}Event{Producer,Consumer}`, `V{n}__{description}.sql` | `V1__create_identity_tables.sql` |

## 2. Testing Pyramid & Toolchain

- **Split:** `75%` Unit (BDD/TDD domain logic, real services/DBs, mappers, utils) / `20%` Integration (`Testcontainers`, Kafka, MySQL, H2) / `5%` E2E.
- **Strict Enforcement:** Zero Mockito (`org.mockito` excluded in `build.gradle.kts`), zero hand-rolled mock classes, and **100% JaCoCo coverage (`minimum = 1.00`)** across core modules.

| Level | Tooling | Scope |
| :--- | :--- | :--- |
| Unit / BDD | JUnit 5 + Spring Test (real concrete services) | Given-When-Then specs (`// Given`, `// When`, `// Then`) |
| Coverage | JaCoCo (`minimum = 1.00`) / `go test` | Instructions & branch gates |
| Integration & API | Testcontainers, H2, MockMvc, REST Assured | DB transactions, Kafka events, HTTP contracts |
| Load & Security | Gatling / k6, OWASP ZAP | Performance & vulnerability testing |
