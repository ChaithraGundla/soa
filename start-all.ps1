# Builds (if needed) and starts the whole platform, each service in its own window.
# Usage:  .\start-all.ps1          (add -Build to force a rebuild)
param([switch]$Build)

$root = $PSScriptRoot
Set-Location $root

if ($Build -or -not (Test-Path "$root\api-gateway\target\api-gateway-1.0.0.jar")) {
    Write-Host "Building all modules..." -ForegroundColor Cyan
    & "$root\mvnw.cmd" -B -q package -DskipTests
    if ($LASTEXITCODE -ne 0) { throw "Build failed" }
}

function Start-EpharmaService([string]$name) {
    $jar = "$root\$name\target\$name-1.0.0.jar"
    Start-Process powershell -ArgumentList "-NoExit", "-Command", "`$host.UI.RawUI.WindowTitle='$name'; java -jar '$jar'"
    Write-Host "Started $name" -ForegroundColor Green
}

Start-EpharmaService "discovery-server"
Write-Host "Waiting for Eureka on :8761 ..."
do { Start-Sleep 2 } until ((Test-NetConnection localhost -Port 8761 -WarningAction SilentlyContinue).TcpTestSucceeded)

"medicine-catalog-service", "inventory-service", "order-service", "supplier-service", "api-gateway" |
    ForEach-Object { Start-EpharmaService $_ }

Write-Host ""
Write-Host "Eureka dashboard : http://localhost:8761" -ForegroundColor Yellow
Write-Host "API Gateway      : http://localhost:8080   (header X-API-KEY: epharma-secret-key)" -ForegroundColor Yellow
Write-Host "Wait ~30s for all services to show UP in Eureka, then run .\test-api.ps1"
