# OENEXA Core — Infrastructure, CI/CD & Blue-Green Deployment

> Part of the [OENEXA Core Development Process Guides](./README.md).

## 1. Local Docker Infrastructure

| Container | Image | Port(s) | Role |
| :--- | :--- | :--- | :--- |
| MySQL | `mysql:9.3` | `3306` (`3307` host override) | 10 service schemas |
| Redis | `redis:8-alpine` | `6379` | Cache, sessions, rate limits |
| Kafka & Zookeeper | `confluentinc/cp-{kafka,zookeeper}:7.9.0` | `9092` / `2181` | Event bus (+ Kafka UI `:8180`) |
| Elasticsearch & MinIO | `elasticsearch:8.18.3` / `minio:latest` | `9200` / `9000–9001` | Search/telemetry & S3 object store |

## 2. Kubernetes & Environment Promotion

- Declarative Kustomize layout: `kubernetes/base/{namespace,configmap,service-deployment-template}.yaml` + `kubernetes/overlays/{dev,staging,production}/`.
- **Pipeline (`PR -> CI -> Merge -> CD`):** Build modules, Zero-Mock unit/integration tests, SonarQube, Trivy scan $\to$ OCI image build & GHCR/ECR push $\to$ GitOps rollout + health checks.

| Environment | Branch / Trigger | Target Host |
| :--- | :--- | :--- |
| Development | `develop` push | `dev.oenexa.com` |
| Staging | `release/*` push | `staging.oenexa.com` |
| Production | `main` (`v*` tag) | `app.oenexa.com` |

- **Blue-Green Rollout:** Deploy GREEN $\to$ run smoke probes $\to$ shift LB traffic BLUE $\to$ GREEN $\to$ monitor SLOs (instant fallback to BLUE on error).
