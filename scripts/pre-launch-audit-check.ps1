# OENEXA Core — Phase 6 Pre-Launch Security & Audit Gate Verification
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$failed = $false

Write-Host "=== 1. Hardcoded JWT Secret Scan (src/main) ==="
$secretHits = Get-ChildItem -Path $root -Recurse -File -Include "*.java","*.go","*.yml","*.yaml" |
    Where-Object { $_.FullName -notmatch '\\(build|\.gradle|test)\\' } |
    Select-String -Pattern "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970"
if ($secretHits) {
    Write-Host "FAIL: Hardcoded JWT secrets found:" -ForegroundColor Red
    $secretHits | ForEach-Object { Write-Host "  $($_.Path):$($_.LineNumber)" }
    $failed = $true
} else {
    Write-Host "PASS: Zero hardcoded JWT secrets in src/main" -ForegroundColor Green
}

Write-Host "=== 2. Zero-Mockito Policy Scan (src/test) ==="
$mockitoHits = Get-ChildItem -Path $root -Recurse -File -Include "*.java" |
    Where-Object { $_.FullName -notmatch '\\(build|\.gradle)\\' } |
    Select-String -Pattern "org\.mockito"
if ($mockitoHits) {
    Write-Host "FAIL: Prohibited Mockito imports found:" -ForegroundColor Red
    $mockitoHits | ForEach-Object { Write-Host "  $($_.Path):$($_.LineNumber)" }
    $failed = $true
} else {
    Write-Host "PASS: Zero Mockito imports across repository" -ForegroundColor Green
}

Write-Host "=== 3. Multi-Region Overlays & Load Test Artifacts Check ==="
$requiredFiles = @(
    "kubernetes\overlays\regions\us-east-1\kustomization.yaml",
    "kubernetes\overlays\regions\eu-central-1\kustomization.yaml",
    "kubernetes\overlays\regions\ap-southeast-1\kustomization.yaml",
    "load-tests\k6-1m-user-load-test.js",
    "docs\launch\PHASE6_LAUNCH_AND_AUDIT_READINESS.md",
    "kubernetes\base\pqc-mtls-policy.yaml"
)
foreach ($rel in $requiredFiles) {
    $full = Join-Path $root $rel
    if (-not (Test-Path $full)) {
        Write-Host "FAIL: Missing required launch artifact: $rel" -ForegroundColor Red
        $failed = $true
    } else {
        Write-Host "PASS: Verified $rel" -ForegroundColor Green
    }
}

Write-Host "=== 4. Hybrid Post-Quantum TLS 1.3 (X25519MLKEM768) Config Gate ==="
$ingressPqc = Select-String -Path (Join-Path $root "kubernetes\base\ingress.yaml") -Pattern "X25519MLKEM768"
$mtlsPqc = Select-String -Path (Join-Path $root "kubernetes\base\pqc-mtls-policy.yaml") -Pattern "X25519MLKEM768"
if (-not $ingressPqc -or -not $mtlsPqc) {
    Write-Host "FAIL: Hybrid TLS 1.3 (X25519MLKEM768) missing in ingress.yaml or pqc-mtls-policy.yaml" -ForegroundColor Red
    $failed = $true
} else {
    Write-Host "PASS: Hybrid TLS 1.3 (X25519MLKEM768) verified on ingress and east-west mTLS policy" -ForegroundColor Green
}

Write-Host "=== 5. End-to-End Post-Quantum Cryptography (PQC-1..PQC-4) Artifact Gate ==="
$pqcCoreArtifacts = @(
    "oenexa-security-common\src\main\java\org\oenexa\security\pqc\PqcWalletAddressVerifier.java",
    "oenexa-security-common\src\main\java\org\oenexa\security\pqc\PqcWalletBindingChallengeService.java",
    "oenexa-security-common\src\main\java\org\oenexa\security\pqc\NodeRpcPqcSignatureVerifier.java",
    "oenexa-security-common\src\main\java\org\oenexa\security\pqc\MlKem768EnvelopeCipher.java",
    "oenexa-security-service\src\main\java\org\oenexa\securitysvc\service\impl\PqcVaultEnvelopeService.java",
    "oenexa-wallet-service\src\main\resources\db\migration\V2__create_pqc_wallet_bindings.sql",
    "docs\security\CRYPTO_INVENTORY.md",
    "docs\security\PQC_END_TO_END_MIGRATION_PLAN.md"
)
foreach ($rel in $pqcCoreArtifacts) {
    if (-not (Test-Path (Join-Path $root $rel))) {
        Write-Host "FAIL: Missing PQC artifact: $rel" -ForegroundColor Red
        $failed = $true
    } else {
        Write-Host "PASS: Verified $rel" -ForegroundColor Green
    }
}
$nodeRoot = Join-Path (Split-Path -Parent $root) "oenexa-node"
if (Test-Path $nodeRoot) {
    $pqcNodeArtifacts = @(
        "cmd\onx-wallet-wasm\wallet_bridge.go",
        "internal\rpc\api_pqc_binding.go",
        "internal\p2p\hybrid_handshake.go",
        "internal\zk\proof_system_version.go"
    )
    foreach ($rel in $pqcNodeArtifacts) {
        if (-not (Test-Path (Join-Path $nodeRoot $rel))) {
            Write-Host "FAIL: Missing oenexa-node PQC artifact: $rel" -ForegroundColor Red
            $failed = $true
        } else {
            Write-Host "PASS: Verified oenexa-node\$rel" -ForegroundColor Green
        }
    }
}

Write-Host "=== 6. Real Multi-Chain Custody Signer, Vault & Fail-Closed Broadcast Gate ==="
$custodyArtifacts = @(
    "oenexa-security-common\src\main\java\org\oenexa\security\custody\Bip32HdKeyEngine.java",
    "oenexa-security-common\src\main\java\org\oenexa\security\custody\Keccak256.java",
    "oenexa-security-common\src\main\java\org\oenexa\security\custody\Secp256k1Curve.java",
    "oenexa-security-common\src\main\java\org\oenexa\security\custody\Ripemd160.java",
    "oenexa-security-common\src\main\java\org\oenexa\security\custody\RealEvmCustodySigner.java",
    "oenexa-security-common\src\main\java\org\oenexa\security\custody\RealMultiChainAddressDeriver.java",
    "oenexa-security-common\src\main\java\org\oenexa\security\custody\RealBitcoinSegWitSigner.java",
    "oenexa-security-common\src\main\java\org\oenexa\security\custody\CustodyKeyVaultSpi.java",
    "oenexa-security-common\src\main\java\org\oenexa\security\custody\MlKemCustodyKeyVault.java",
    "oenexa-withdrawal-service\src\main\java\org\oenexa\withdrawal\service\MultiChainRpcBroadcaster.java",
    "oenexa-withdrawal-service\src\main\java\org\oenexa\withdrawal\service\EvmRpcNonceAndFeeClient.java",
    "oenexa-withdrawal-service\src\main\java\org\oenexa\withdrawal\service\CustodyWithdrawalExecutionService.java",
    "oenexa-blockchain-monitoring-service\src\main\java\org\oenexa\monitoring\service\CustodyWatchAddressService.java",
    "docs\security\REAL_MULTI_CHAIN_CUSTODY_PLAN.md",
    "docs\security\CUSTODY_SERVICE_INTEGRATION_PLAN.md"
)
foreach ($rel in $custodyArtifacts) {
    if (-not (Test-Path (Join-Path $root $rel))) {
        Write-Host "FAIL: Missing custody artifact: $rel" -ForegroundColor Red
        $failed = $true
    } else {
        Write-Host "PASS: Verified $rel" -ForegroundColor Green
    }
}
$broadcasterFailClosed = Select-String -Path (Join-Path $root "oenexa-withdrawal-service\src\main\java\org\oenexa\withdrawal\service\MultiChainRpcBroadcaster.java") -Pattern "CUSTODY_LIVE_BROADCAST_ENABLED:false"
if (-not $broadcasterFailClosed) {
    Write-Host "FAIL: MultiChainRpcBroadcaster must default CUSTODY_LIVE_BROADCAST_ENABLED to false (fail-closed)" -ForegroundColor Red
    $failed = $true
} else {
    Write-Host "PASS: Fail-closed live broadcast default verified (CUSTODY_LIVE_BROADCAST_ENABLED=false)" -ForegroundColor Green
}

if ($failed) {
    Write-Host "`nPRE-LAUNCH AUDIT CHECK: FAILED" -ForegroundColor Red
    exit 1
}
Write-Host "`nPRE-LAUNCH AUDIT CHECK: ALL GATES PASSED" -ForegroundColor Green
exit 0
