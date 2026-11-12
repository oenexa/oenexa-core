# OENEXA Unified Domain Consolidation & Portal Development Plan

## 1. Canonical Domain & Redirect Matrix

| Product / Role | Canonical Origin | Vanity Redirects (`301`) | Backend / Target |
| :--- | :--- | :--- | :--- |
| **Main Website & Coin Info** | `https://oenexa.com` (`/`, `/coins`, `/coins/:symbol`) | `https://www.oenexa.com`, `https://coin.oenexa.com` -> `/coins` | `oenexa-ui` |
| **Unified Exchange, Trade & Wallet** | `https://app.oenexa.com` (`/trade`, `/exchange`, `/wallet`, `/kyc`) | `https://exchange.oenexa.com` -> `/exchange`, `https://trade.oenexa.com` -> `/trade`, `https://wallet.oenexa.com` -> `/wallet` | `oenexa-ui` |
| **Central SSO / Identity** | `https://id.oenexa.com` | `https://identity.oenexa.com` -> `https://id.oenexa.com` | `oenexa-api-gateway` (`identity-service`) |
| **API Gateway** | `https://api.oenexa.com` | — | `oenexa-api-gateway` (`8080`) |
| **AI Platform** | `https://ai.oenexa.com` | — | `oenexa-ai-web` + `oenexa-ai-core` |
| **Blockchain Explorer** | `https://explorer.oenexa.com` | — | `oenexa-explorer` |
| **Blockchain Node RPC** | `https://rpc.oenexa.com` | `https://node.oenexa.com`, `https://chain.oenexa.com` | `oenexa-node` (`8545`) |
| **Admin Portal** | `https://admin.oenexa.com` | — | `oenexa-ui` (`/admin`) |
| **Documentation** | `https://docs.oenexa.com` | — | `oenexa-ui` (`/docs`) |
| **Oengo Platform** | `https://oengo.oenexa.com` | — | `oengo-web` + `oengo-api` |

## 2. Implementation Checklist
- [x] Phase 1: `oenexa-ui` routes (`/exchange`, `/wallet`, `/coins`, `/coins/:symbol`, `/admin`, `/docs`), `AdminPortalPage`, `DocsPortalPage`, `OenexaEcosystemBar` updates, and Vitest coverage.
- [x] Phase 2: `Caddyfile` (`oenexa-node` & `repo/oenexa-node`) + `kubernetes/base/ingress.yaml` (`oenexa-core`) updates with `admin`, `docs`, `rpc`, `node`, and 301 vanity redirects.
- [x] Phase 3: Build/test verification and CI/CD push to `main`.
