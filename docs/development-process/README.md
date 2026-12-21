# OENEXA Core — Development Process & Architecture Guides

> Feature-split engineering reference for the `oenexa-core` multi-module platform.

| Guide | Topics Covered |
| :--- | :--- |
| [01 — Architecture, Modules & Ports](./01-architecture-and-modules.md) | DDD principles, 19-module layout, dependency graph, port map (`:8080–:8096`) |
| [02 — Build System & Shared Libraries](./02-build-and-shared-libraries.md) | Gradle Version Catalog, `oenexa-common`, `oenexa-security-common`, service layers |
| [03 — Data & Event Architecture](./03-data-and-events.md) | 10 MySQL schemas, Flyway migrations, 14-topic Kafka registry |
| [04 — Security & API Standards](./04-security-and-api.md) | Gateway JWT/RBAC/TOTP stack, REST conventions, endpoint directory |
| [05 — Infrastructure, CI/CD & Rollout](./05-infrastructure-and-cicd.md) | Local Docker infra, Kustomize overlays, CI pipeline, Blue-Green deployment |
| [06 — Delivery Roadmap & Local Setup](./06-phase-roadmap-and-setup.md) | Phases 1–6 status matrix, Gradle/Docker quick start, IntelliJ setup |
| [07 — Coding Standards & Testing](./07-coding-standards-and-testing.md) | Naming/annotations, test pyramid, JaCoCo gates |

See also: [Core Logic & Testing Specifications](../testing/README.md).
