# OENEXA Core — Build System, Shared Libraries & Service Pattern

> Part of the [OENEXA Core Development Process Guides](./README.md).

## 1. Centralized Gradle Build (`gradle/libs.versions.toml` & Root `build.gradle.kts`)

| Category | Stack Versions |
| :--- | :--- |
| **Core** | Java 26 toolchain, Spring Boot `4.1.0`, Spring Cloud `2025.0.0` |
| **Data** | MySQL Connector `9.3`, Flyway `11.9`, Hibernate `7.1` |
| **Messaging** | Spring Kafka `4.0`, Redis / Lettuce |
| **Security & Mapping** | JJWT `0.12.6`, BouncyCastle `1.80`, Argon2, MapStruct `1.6.3`, Lombok `1.18.38` |
| **Testing** | JUnit 5, Testcontainers `1.21`, MockMvc, REST Assured (Zero Mockito) |

- Root `build.gradle.kts` declares Spring Boot plugins (`apply false`), Java 26, UTF-8, `-parameters`, Lombok + MapStruct processors, and JUnit 5 across all subprojects.
- **Libraries** (`oenexa-common`, `oenexa-security-common`) use `java-library`; **Services** apply Spring Boot and depend on both shared libraries.

## 2. Shared Libraries

### `oenexa-common`
| Package | Key Types |
| :--- | :--- |
| `entity` | `BaseEntity`, `AuditableEntity` |
| `dto` | `ApiResponse<T>`, `PageResponse<T>`, `ErrorResponse` |
| `exception` | `BusinessException`, `ResourceNotFoundException`, `DuplicateResourceException`, `InsufficientBalanceException` |
| `util` & `constant` | `DateUtils`, `CryptoUtils`, `ValidationUtils`; `AccountStatus`, `KycStatus`, `WalletType`, `OrderType/Side`, `RiskLevel` |
| `event` | `BaseEvent`, `DomainEvent`, `EventTopics` |

### `oenexa-security-common`
| Package | Key Types |
| :--- | :--- |
| `jwt` | `JwtTokenProvider`, `JwtAuthenticationFilter`, `JwtProperties` |
| `model`, `annotation`, `config` | `UserPrincipal`, `AuthenticatedUser`, `@CurrentUser`, `SecurityConstants` |

## 3. Standard Microservice Package Layout

Every service enforces the layered flow **`Controller (@RestController/@Valid) -> Service (@Service/@Transactional) -> Repository (JpaRepository) -> Entity (@Entity/@Table) -> Kafka (Producer/Consumer)`**:

```text
oenexa-{service}/src/
├── main/java/org/oenexa/{domain}/{config,controller,service/impl,repository,entity,dto/{request,response},mapper,exception,kafka/{producer,consumer}}
├── main/resources/{application.yml,db/migration/V*__*.sql}
└── test/java/org/oenexa/{domain}/{controller,service,repository}/
```
