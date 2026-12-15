# Architecture Specification: oenexa-core

> **Domain:** Platform/Core  
> **Status:** APPROVED & ACTIVE  
> **Classification:** Enterprise Architecture Baseline  

## 1. Domain Purpose & Responsibilities
Core foundational services, system daemons, and backend utilities for OENEXA

## 2. Architectural Boundaries & Invariants
- **Single Responsibility:** oenexa-core manages exclusively its bounded context.
- **Data Sovereignty:** Exclusively owns its datastore (db_oenexa_core). Zero cross-service database access.
- **Inter-service Communication:** Strictly via REST/gRPC synchronous APIs or CloudEvents asynchronous message bus.
- **Secret Management:** Dynamically fetched via Vault; zero static credentials.

## 3. Component Architecture & Data Flow
```mermaid
flowchart LR
    Client["Client / API Gateway"] -->|"REST / gRPC"| Service["oenexa-core"]
    Service -->|"Read/Write"| DB[("Private Datastore")]
    Service -->|"CloudEvents"| Kafka["Kafka / NATS Event Bus"]
```
