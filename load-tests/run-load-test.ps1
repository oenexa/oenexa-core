param(
    [string]$BaseUrl = $env:BASE_URL,
    [int]$TargetVUs = 5000,
    [string]$RampUp = "2m",
    [string]$SteadyState = "5m",
    [string]$RampDown = "1m",
    [string]$AuthToken = $env:AUTH_TOKEN
)

if (-not $BaseUrl) { $BaseUrl = "http://localhost:8080" }

if (-not (Get-Command k6 -ErrorAction SilentlyContinue)) {
    Write-Error "k6 is not installed. Install k6 (https://k6.io/docs/get-started/installation/) and re-run."
    exit 1
}

$env:BASE_URL = $BaseUrl
$env:TARGET_VUS = "$TargetVUs"
$env:RAMP_UP = $RampUp
$env:STEADY_STATE = $SteadyState
$env:RAMP_DOWN = $RampDown
if ($AuthToken) { $env:AUTH_TOKEN = $AuthToken }

Write-Host "Running OENEXA 1M-User Enterprise Load Test against $BaseUrl (TARGET_VUS=$TargetVUs)..."
k6 run "$PSScriptRoot\k6-1m-user-load-test.js"
