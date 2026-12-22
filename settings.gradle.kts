pluginManagement {
    repositories {
        maven {
            name = "GoogleMavenCentralMirror"
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
        }
        gradlePluginPortal()
        mavenCentral()
    }
}

rootProject.name = "oenexa-core"

// ═══════════════════════════════════════════════════
// OENEXA Core™ — Multi-Module Project Settings
// ═══════════════════════════════════════════════════

// ── Shared Libraries ──
include("oenexa-common")
include("oenexa-security-common")

// ── API Gateway ──
include("oenexa-api-gateway")

// ── Core Services (Phase 1: Foundation) ──
include("oenexa-identity-service")
include("oenexa-user-service")
include("oenexa-kyc-service")
include("oenexa-asset-service")

// ── Financial Services (Phase 2: Financial Core) ──
include("oenexa-wallet-service")
include("oenexa-ledger-service")
include("oenexa-blockchain-monitoring-service")
include("oenexa-payment-service")
include("oenexa-banking-service")

// ── Trading Services (Phase 3: Trading Platform) ──
// oenexa-trading-service and oenexa-matching-engine are built in Go
include("oenexa-market-data-service")
include("oenexa-exchange-integration-service")
include("oenexa-liquidity-service")
include("oenexa-oms-service")
include("oenexa-settlement-service")
include("oenexa-portfolio-service")
include("oenexa-withdrawal-service")

// ── Security, Risk & Compliance Platform ──
include("oenexa-security-service")
include("oenexa-risk-engine")
include("oenexa-compliance-service")

// ── Platform Services ──
include("oenexa-notification-service")
include("oenexa-reporting-service")
include("oenexa-audit-service")
include("oenexa-admin-service")
include("oenexa-analytics-service")
