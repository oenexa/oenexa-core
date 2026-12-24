# OENEXA Core — Phase 5 Enterprise Load Testing & Multi-Region Rollout

## 1. Multi-Region Kubernetes Overlays
Active-active Kustomize overlays are provided under `kubernetes/overlays/regions/`:
- `kubernetes/overlays/regions/us-east-1` (Primary Americas, 6–50 replicas HPA)
- `kubernetes/overlays/regions/eu-central-1` (Active-Secondary EMEA, 4–40 replicas HPA)
- `kubernetes/overlays/regions/ap-southeast-1` (Active-Secondary APAC, 4–40 replicas HPA)

Every service deployment template includes multi-AZ `topologySpreadConstraints` and a `PodDisruptionBudget` (`minAvailable: 50%`), and `oenexa-api-gateway` propagates `X-Oenexa-Region` and `X-Oenexa-Region-Role` headers.

Deploy a region overlay:
```bash
kubectl apply -k kubernetes/overlays/regions/us-east-1
kubectl apply -k kubernetes/overlays/regions/eu-central-1
kubectl apply -k kubernetes/overlays/regions/ap-southeast-1
```

## 2. 1M-User Enterprise Load Test (k6)
`k6-1m-user-load-test.js` models 1,000,000 daily active users distributed across the 3 active-active regions (5,000–20,000 peak concurrent VUs per region) with strict SLA gates (`p95 < 250ms`, `p99 < 500ms`, `< 1%` error rate).

```powershell
# Smoke run (local)
.\load-tests\run-load-test.ps1 -BaseUrl "http://localhost:8080" -TargetVUs 50 -RampUp "15s" -SteadyState "30s" -RampDown "10s"

# Regional 1M-DAU scale run
.\load-tests\run-load-test.ps1 -BaseUrl "https://api.oenexa.com" -TargetVUs 5000 -RampUp "2m" -SteadyState "10m" -RampDown "2m"
```
