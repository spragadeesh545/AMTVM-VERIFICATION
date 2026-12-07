# ---------------------------------------------------------------------------
# AMTVM - start both servers in one go.
#
#   Right-click this file  ->  "Run with PowerShell"
#   or from a terminal:      powershell -ExecutionPolicy Bypass -File .\start-dev.ps1
#
# It opens two windows (backend, frontend) and waits until the API answers
# before opening the browser. Close those two windows to stop the app.
# ---------------------------------------------------------------------------

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot

# Make sure tools installed after this shell started are visible.
$env:Path = [Environment]::GetEnvironmentVariable("Path", "Machine") + ";" +
            [Environment]::GetEnvironmentVariable("Path", "User")

Write-Host "AMTVM launcher" -ForegroundColor Cyan
Write-Host ""

# --- 1. MySQL must be running, or the backend cannot start -----------------
$mysql = Get-Service -Name "MySQL80" -ErrorAction SilentlyContinue
if ($null -eq $mysql) {
    Write-Host "WARNING: MySQL80 service not found. The backend will fail to start." -ForegroundColor Yellow
} elseif ($mysql.Status -ne "Running") {
    Write-Host "Starting MySQL80..." -ForegroundColor Yellow
    try { Start-Service "MySQL80" } catch { Write-Host "Could not start MySQL80 (try running as Administrator)." -ForegroundColor Red }
}

# --- 2. Backend ------------------------------------------------------------
Write-Host "Starting backend (Spring Boot)..." -ForegroundColor Green
$backend = Start-Process powershell -ArgumentList @(
    "-NoExit", "-Command",
    "`$host.UI.RawUI.WindowTitle='AMTVM backend'; Set-Location '$root\backend'; mvn spring-boot:run"
) -PassThru

# --- 3. Frontend -----------------------------------------------------------
Write-Host "Starting frontend (Vite)..." -ForegroundColor Green
$frontend = Start-Process powershell -ArgumentList @(
    "-NoExit", "-Command",
    "`$host.UI.RawUI.WindowTitle='AMTVM frontend'; Set-Location '$root\frontend'; npm run dev"
) -PassThru

# --- 4. Wait for the API to answer ----------------------------------------
Write-Host ""
Write-Host "Waiting for the API on http://localhost:8080 ..." -ForegroundColor Cyan
$ready = $false
for ($i = 1; $i -le 60; $i++) {
    Start-Sleep -Seconds 2
    try {
        $health = Invoke-RestMethod "http://localhost:8080/api/health" -TimeoutSec 3
        if ($health.status -eq "UP") { $ready = $true; break }
    } catch { }
}

if ($ready) {
    Write-Host ""
    Write-Host "Ready.  Backend: $($health.status)   Database: $($health.database.status)" -ForegroundColor Green
    Write-Host "Opening http://localhost:5173 ..." -ForegroundColor Green
    Start-Sleep -Seconds 3
    Start-Process "http://localhost:5173"
} else {
    Write-Host ""
    Write-Host "The API did not come up in time." -ForegroundColor Red
    Write-Host "Look at the 'AMTVM backend' window for the actual error." -ForegroundColor Yellow
}

Write-Host ""
Write-Host "Demo logins:  verifier / Verifier@123     admin / Admin@123" -ForegroundColor Cyan
Write-Host "To stop: close the 'AMTVM backend' and 'AMTVM frontend' windows." -ForegroundColor Cyan
