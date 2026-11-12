param(
    [string]$GatewayBaseUrl = "http://localhost:8080",
    [switch]$LiveCheck
)

$ErrorActionPreference = "Stop"

Write-Host "=== OENEXA Wave 4 Ecosystem Verification ==="

# 1. Static checks across infrastructure and frontend security boundaries
$requiredFiles = @(
    "C:\workspace\oenexarepo\oenexa-core\kubernetes\base\ingress.yaml",
    "C:\workspace\oenexarepo\oenexa-core\kubernetes\base\networkpolicy.yaml",
    "C:\workspace\oenexarepo\oenexa-core\kubernetes\base\configmap.yaml",
    "C:\workspace\oenexarepo\oenexa-core\scripts\create-kafka-topics.sh",
    "C:\workspace\oenexarepo\oenexa-core\scripts\init-least-privilege-users.sql",
    "C:\workspace\oenexarepo\oenexa-ui\src\utils\sessionStore.ts",
    "C:\workspace\oenexarepo\oenexa-node\Caddyfile"
)

foreach ($file in $requiredFiles) {
    if (-not (Test-Path $file)) {
        throw "Missing required Wave 4 artifact: $file"
    }
    Write-Host "[OK] Found $file"
}

# Verify zero JWT persistence in localStorage in hardened frontend files
$jwtLeakPatterns = @("localStorage.setItem('oenexa_jwt'", "localStorage.setItem('oenexa_token'")
$checkedSources = @(
    "C:\workspace\oenexarepo\oenexa-ui\src\hooks\useAuth.ts",
    "C:\workspace\oenexarepo\oenexa-ui\src\utils\api.ts",
    "C:\workspace\oenexarepo\oenexa-ai-web\src\App.tsx"
)
foreach ($src in $checkedSources) {
    $content = Get-Content -Raw -Path $src
    foreach ($pattern in $jwtLeakPatterns) {
        if ($content.Contains($pattern)) {
            throw "Security regression: found $pattern in $src"
        }
    }
    Write-Host "[OK] Zero localStorage JWT persistence in $src"
}

if (-not $LiveCheck) {
    Write-Host "Static Wave 4 checks passed. Pass -LiveCheck to probe a running API Gateway at $GatewayBaseUrl."
    exit 0
}

# 2. Optional live gateway & OIDC SSO checks
Write-Host "Running live checks against $GatewayBaseUrl..."
$jwks = Invoke-RestMethod -Uri "$GatewayBaseUrl/.well-known/jwks.json" -Method Get
if (-not $jwks.keys -or $jwks.keys.Count -lt 1) {
    throw "JWKS endpoint did not return any public keys"
}
Write-Host "[OK] /.well-known/jwks.json returned $($jwks.keys.Count) key(s)"

try {
    Invoke-WebRequest -Uri "$GatewayBaseUrl/actuator/prometheus" -Method Get -ErrorAction Stop | Out-Null
    throw "Expected /actuator/prometheus to be blocked at gateway"
} catch {
    $status = $_.Exception.Response.StatusCode.value__
    if ($status -ne 403 -and $status -ne 401) {
        throw "Unexpected status for /actuator/prometheus: $status"
    }
    Write-Host "[OK] /actuator/prometheus blocked with HTTP $status"
}

Write-Host "All Wave 4 live checks passed."
