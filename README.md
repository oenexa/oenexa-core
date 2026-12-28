# OENEXA Core™ Backend Platform (`oenexa-core`)

[![Backend CI/CD Pipeline](https://github.com/oenexa/oenexa-core/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/oenexa/oenexa-core/actions/workflows/backend-ci.yml)
[![Java](https://img.shields.io/badge/Java-25-orange.svg)](https://openjdk.org/projects/jdk/25/)
[![Go](https://img.shields.io/badge/Go-1.26-blue.svg)](https://golang.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.0-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Docker](https://img.shields.io/badge/Docker-Enabled-2496ED.svg)](https://www.docker.com/)

**OENEXA Core** (`oenexa-core`) is the enterprise-grade, high-performance hybrid-architecture cryptocurrency exchange and trading backend platform. It powers the core orderbook matching engine, real-time trading gateway, multi-currency ledger/wallet systems, and automated compliance and risk pipelines.

> ℹ️ **Frontend Architecture**: The Web UI has been decoupled into its own independent domain-driven repository at [`oenexa/oenexa-ui`](https://github.com/oenexa/oenexa-ui).

---

## 🏗️ Architecture Overview

The platform uses a polyglot microservice architecture designed for ultra-low latency execution and strict financial consistency:

- **Order Matching & Trading Core (Go 1.26)**: In-memory orderbook matching engine and high-throughput WebSocket API gateway with Kafka event pipelining.
- **Financial & Regulatory Engines (Java 25 / Spring Boot 4.1.0)**: ACID transactional double-entry ledger, multi-currency wallets, KYC verification, payment gateway integrations, and bank reconciliations.
- **Database per Service Pattern**: Independent schemas provisioned in MySQL 9 with Flyway migrations, Redis 8 for low-latency session and rate limiting, and Apache Kafka for event-driven messaging.

```
┌─────────────────────────────────────────────────────────────────────────┐
│                    API GATEWAY LAYER (:8080)                            │
│  Rate Limiting  •  JWT Verification  •  Route Mapping  •  Resilience4j  │
└────────────────────────────────────┬────────────────────────────────────┘
                                     │
                                     ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                     MICROSERVICES LAYER                                 │
│                                                                         │
│  Identity (:8081)    • User (:8082)         • KYC/AML (:8083)           │
│  Wallet (:8084)      • Trading Engine (:8085 Go)                        │
│  Matching (:8086 Go) • Payment (:8087)      • Security & Fraud (:8088)  │
│  Notification (:8089)• Reporting (:8090)    • Audit (:8091)             │
│  Market Data (:8092) • Admin Portal (:8093) • Risk Engine (:8094)       │
│  Analytics (:8095)   • Banking (:8096)                                  │
└────────────────────────────────────┬────────────────────────────────────┘
                                     │
                                     ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                        DATA & MESSAGING LAYER                           │
│  MySQL 9 (10 Isolated DBs) • Redis 8 • Apache Kafka • MinIO S3 • Elastic│
└─────────────────────────────────────────────────────────────────────────┘
```

---

## 📦 Microservice Module Registry

| Service Module                | Tech Stack   | Port | Primary Responsibility                                          |
|:------------------------------|:-------------|:-----|:----------------------------------------------------------------|
| `oenexa-common`               | Java 25      | N/A  | Shared DTOs, domain models, exceptions, and utility classes     |
| `oenexa-security-common`      | Java 25      | N/A  | Shared JWT filters, token providers, and security contexts      |
| `oenexa-api-gateway`          | Spring Cloud | 8080 | Central API entry point, routing, and rate limiting             |
| `oenexa-identity-service`     | Spring Boot  | 8081 | Authentication, OAuth2/OIDC, MFA, and credential issuing        |
| `oenexa-user-service`         | Spring Boot  | 8082 | User profiles, accounts, and preferences management             |
| `oenexa-kyc-service`          | Spring Boot  | 8083 | Identity verification, document intake, and AML checks          |
| `oenexa-wallet-service`       | Spring Boot  | 8084 | Multi-currency balances, deposits, withdrawals, and locks       |
| `oenexa-trading-service`      | Go 1.26      | 8085 | Trading REST endpoints, WebSocket live hub, order submission    |
| `oenexa-matching-engine`      | Go 1.26      | 8086 | Ultra-fast in-memory orderbook matching & trade generation      |
| `oenexa-payment-service`      | Spring Boot  | 8087 | Fiat payment rails, credit card, and crypto on-ramps            |
| `oenexa-security-service`     | Spring Boot  | 8088 | Real-time fraud detection, IP intelligence, and device auditing |
| `oenexa-notification-service` | Spring Boot  | 8089 | Transactional email, SMS, and push notification dispatch        |
| `oenexa-reporting-service`    | Spring Boot  | 8090 | Financial ledgers, compliance tax reports, and statements       |
| `oenexa-audit-service`        | Spring Boot  | 8091 | Immutable append-only audit trails for regulatory compliance    |
| `oenexa-market-data-service`  | Spring Boot  | 8092 | Candlesticks, ticker aggregation, and historic trade archives   |
| `oenexa-admin-service`        | Spring Boot  | 8093 | Administrative dashboard and operational controls               |
| `oenexa-risk-engine`          | Spring Boot  | 8094 | Pre-trade and post-trade risk evaluations and limits            |
| `oenexa-analytics-service`    | Spring Boot  | 8095 | User engagement and platform telemetry analysis                 |
| `oenexa-banking-service`      | Spring Boot  | 8096 | Direct banking integration, SEPA/ACH wires, and settlements     |
| `oenexa-exchange-integration-service` | Spring Boot | 8097 | External exchange connectors (Bitget Spot v2, Binance, OKX, Bybit, Kraken, Coinbase, KuCoin, Bitstamp) & Spot Grid Trading Bot Engine |

---

## 🛠️ Step-by-Step Development Process & Design

For deep architectural blueprints, database schema specifications, Kafka topic catalogs, logic records, and design patterns, consult:
- **[OENEXA Core Development Process Guides](./docs/development-process/README.md)**
- **[Logic Record & BDD/TDD Test Specifications](./docs/testing/README.md)**

---

## 🚀 How to Run Locally

### Prerequisites
- [Docker Desktop](https://www.docker.com/products/docker-desktop/) (running)
- **Java 25** (Eclipse Temurin or OpenJDK 25)
- **Go 1.22+** (Go 1.26 recommended)

### 1. Infrastructure Boot (Docker Compose)
Start the foundational databases, cache, and Kafka messaging services:
```bash
docker compose up -d
```
This automatically initiates:
- **MySQL 9** (Port 3307, configurable via `MYSQL_PORT`) with all 10 databases initialized via `scripts/init-databases.sql`
- **Redis 8** (Port 6379)
- **Kafka & Zookeeper** (Ports 9092, 2181)
- **Kafka UI** (Port 8180 - open `http://localhost:8180` to inspect topics)
- **Elasticsearch 8** (Port 9200)
- **MinIO S3** (Ports 9000, 9001)

### 2. Run All Core Services (One-Click)
Use the automated launcher scripts:
- **Windows (PowerShell):**
  ```powershell
  .\run-all.ps1
  ```
- **Linux / macOS:**
  ```bash
  chmod +x run-all.sh
  ./run-all.sh
  ```

This starts the Docker infrastructure, compiles and runs the Java Wallet Service, boots the Go Trading Service (with WebSocket hub on `:8084`), launches the Go Matching Engine, and connects to `../oenexa-ui` if present.

### 3. Running Automated Tests
Run unit, integration, and Cucumber BDD test suites across all 17 submodules:
- **Windows:**
  ```powershell
  .\run-test.ps1
  ```
- **Linux / macOS:**
  ```bash
  ./run-test.sh
  ```
Or directly via Gradle:
```bash
./gradlew test
```

---

## 🤖 Bitget Spot Grid Trading Bots — Setup, Run & Deploy Guide

The **Bitget Spot v2 Connector** and **Spot Grid Trading Bot Engine** live inside `oenexa-exchange-integration-service` (port **`8097`**).

### 1. Security & Bitget API Key Setup (Read First)
1. **Never commit API keys or paste them in chat.** Store them only in `.env` (gitignored) or your secret manager.
2. In Bitget (**API Management → Create API Key**):
   - Enable **Read** + **Spot Trade** permissions **ONLY**.
   - Keep **Withdrawals DISABLED** (`OFF`).
   - Enable **IP Whitelisting** bound to your local/VPS static IP.
3. Copy `.env.example` to `.env` and set your Bitget credentials:
   ```bash
   cp .env.example .env
   ```
   ```env
   # Bitget Spot v2 Credentials (Demo/Paper mode enabled by default)
   BITGET_API_KEY=<your-bitget-api-key>
   BITGET_API_SECRET=<your-bitget-api-secret>
   BITGET_PASSPHRASE=<your-bitget-passphrase>

   # Safety Gates (fail-closed by default)
   BITGET_DEMO_MODE=true
   BITGET_LIVE_TRADING_ENABLED=false
   ```
   - When `BITGET_DEMO_MODE=true`, all signed requests automatically include Bitget's `paptrading: 1` header and default to safe Paper/Demo execution.
   - Live orders (`mode: "LIVE"`) are **strictly blocked (fail-closed)** until you explicitly set **both** `BITGET_DEMO_MODE=false` and `BITGET_LIVE_TRADING_ENABLED=true` with all 3 credentials configured.

### 2. Run the Trading Bot Backend Locally
1. **Start infrastructure (MySQL, Redis, Kafka):**
   ```bash
   docker compose up -d mysql redis kafka
   ```
2. **Run `oenexa-exchange-integration-service` on port `8097`:**
   - **Windows (PowerShell):**
     ```powershell
     .\gradlew.bat :oenexa-exchange-integration-service:bootRun
     ```
   - **Linux / macOS:**
     ```bash
     ./gradlew :oenexa-exchange-integration-service:bootRun
     ```
3. **Verify health & Bitget readiness:**
   ```bash
   curl -fsS http://127.0.0.1:8097/actuator/health
   curl -fsS http://127.0.0.1:8097/api/v1/bots/status
   ```
   Expected response includes `"exchange": "BITGET"`, `"demoModeDefault": true`, `"liveTradingEnabled": false`, and `"killSwitchActive": false`.

### 3. Run Automated Bot & Connector Tests
```bash
# Windows
.\gradlew.bat :oenexa-exchange-integration-service:test --tests "org.oenexa.exchange.gridbot.BitgetGridBotTest"

# Linux / macOS
./gradlew :oenexa-exchange-integration-service:test --tests "org.oenexa.exchange.gridbot.BitgetGridBotTest"
```
This verifies Bitget v2 HMAC-SHA256 signing, fail-closed LIVE gating, Spot Grid buy-low/sell-high realized PnL accounting, Stop-Loss triggers, and the global Emergency Kill Switch.

### 4. Spot Grid Bot REST API Reference (`/api/v1/bots`)
All mutating endpoints require a valid JWT `Authorization: Bearer <token>` header (`GET /api/v1/bots/status` is publicly readable and never exposes secrets):

| Method | Endpoint | Purpose |
|:---|:---|:---|
| `GET` | `/api/v1/bots/status` | Bitget API readiness, Demo/Live flags, Kill Switch & aggregate realized PnL |
| `GET` | `/api/v1/bots` | List all Spot Grid bots |
| `POST` | `/api/v1/bots` | Create a new Spot Grid bot (`PAPER` by default) |
| `GET` | `/api/v1/bots/{id}` | Inspect bot state, grid ladder levels, and recent fills |
| `POST` | `/api/v1/bots/{id}/start` | Start or resume a bot |
| `POST` | `/api/v1/bots/{id}/pause` | Pause a running bot |
| `POST` | `/api/v1/bots/{id}/stop` | Stop a bot |
| `POST` | `/api/v1/bots/{id}/tick` | Trigger immediate price evaluation (accepts `{"simulatedPrice": ...}` in `PAPER` mode) |
| `DELETE` | `/api/v1/bots/{id}` | Delete a stopped or paused bot |
| `POST` | `/api/v1/bots/kill-switch` | Emergency halt (`{"active": true}`) or disarm (`{"active": false}`) all bots |

### 5. Production Deployment (Docker / VPS / Kubernetes)
#### Option A: Docker Compose on VPS (Recommended)
1. **Build the container image (`Dockerfile.exchange`):**
   ```bash
   docker build -f Dockerfile.exchange -t oenexa/exchange-integration-service:latest .
   ```
2. **Provision `.env` on the VPS** (chmod `600`, never committed to git):
   ```bash
   chmod 600 /opt/oenexa/services/oenexa-core/.env
   ```
   Include `DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `EXCHANGE_ENCRYPTION_KEY`, `BITGET_API_KEY`, `BITGET_API_SECRET`, `BITGET_PASSPHRASE`, `BITGET_DEMO_MODE=true`, `BITGET_LIVE_TRADING_ENABLED=false`.
3. **Start or update production stack:**
   ```bash
   docker compose -f docker-compose.prod.yml up -d --build oenexa-exchange-integration-service
   docker ps --filter name=exchange
   ```
4. **Reverse Proxy (Caddy example) to expose `/api/v1/bots/*` and `/api/v1/exchanges/*`:**
   ```caddy
   handle /api/v1/bots/* {
       reverse_proxy oenexa-exchange-integration-service:8097
   }
   handle /api/v1/exchanges/* {
       reverse_proxy oenexa-exchange-integration-service:8097
   }
   ```
5. **Post-Deploy Verification Checklist:**
   ```bash
   curl -fsS https://<your-domain>/api/v1/bots/status
   # Confirm apiKeyConfigured=true, killSwitchActive=false, and test 1 PAPER bot cycle
   # before ever flipping BITGET_DEMO_MODE=false and BITGET_LIVE_TRADING_ENABLED=true.
   ```

#### Option B: Kubernetes (Kustomize)
- Declarative manifests and overlays for `dev`, `staging`, and `production` live in [`kubernetes/`](kubernetes/). Inject Bitget credentials via Kubernetes `Secret` (`envFrom.secretRef`), never in ConfigMaps.

---

## 🚢 Production Deployment & CI/CD

- **GitHub Actions**: Fully automated multi-stage CI/CD pipeline defined in [`.github/workflows/backend-ci.yml`](.github/workflows/backend-ci.yml).
  - Code Quality & Security: Go vet/fmt, Gosec scanner, Java test suites.
  - Containerization: Builds and publishes OCI container images to GitHub Container Registry (`ghcr.io/oenexa/oenexa-core/*`).
  - Automated VPS Delivery: Secure deployment via SCP/SSH orchestrating `docker-compose.prod.yml`.
- **Kubernetes**: Production-ready declarative K8s manifests with Kustomize overlays in [`kubernetes/`](kubernetes/) for `dev`, `staging`, and `production`.

## Documentation
- [Documentation Index](docs/README.md)
- [Architecture & Operations Baseline](docs/ARCHITECTURE.md)
