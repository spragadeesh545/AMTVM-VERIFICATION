# ---------------------------------------------------------------------------
# AMTVM - background launcher for LAN access, router port forwarding and
# automatic startup after Windows signs in.
#
#   powershell -ExecutionPolicy Bypass -File .\start-amtvm.ps1
#   powershell -ExecutionPolicy Bypass -File .\start-amtvm.ps1 -OpenBrowser
#   powershell -ExecutionPolicy Bypass -File .\start-amtvm.ps1 `
#       -PublicUrl "http://YOUR-PUBLIC-IP-OR-DOMAIN:5173"
#
# PublicUrl (or the user environment variable AMTVM_PUBLIC_URL) controls the
# link placed in password-reset emails. If it is not set, the current LAN IP
# is used automatically. This script does not change router port forwarding.
# ---------------------------------------------------------------------------

[CmdletBinding()]
param(
    [string]$PublicUrl = $env:AMTVM_PUBLIC_URL,
    [switch]$OpenBrowser
)

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$backendDir = Join-Path $root "backend"
$frontendDir = Join-Path $root "frontend"
$logDir = Join-Path $root "logs"
New-Item -ItemType Directory -Force -Path $logDir | Out-Null

# Pick up tools installed after this shell was opened.
$env:Path = [Environment]::GetEnvironmentVariable("Path", "Machine") + ";" +
            [Environment]::GetEnvironmentVariable("Path", "User")

function Get-LanIp {
    try {
        $route = Get-NetRoute -DestinationPrefix "0.0.0.0/0" -ErrorAction Stop |
            Sort-Object { $_.RouteMetric + $_.InterfaceMetric } |
            Select-Object -First 1
        if ($route) {
            $ip = Get-NetIPAddress -AddressFamily IPv4 -InterfaceIndex $route.InterfaceIndex -ErrorAction SilentlyContinue |
                Where-Object { $_.IPAddress -notlike "169.254.*" -and $_.IPAddress -notlike "127.*" } |
                Select-Object -First 1 -ExpandProperty IPAddress
            if ($ip) { return $ip }
        }
    } catch { }
    return "127.0.0.1"
}

function Resolve-BaseUrl([string]$value) {
    if ([string]::IsNullOrWhiteSpace($value)) { return $null }
    $v = $value.Trim().TrimEnd("/")
    if ($v -notmatch "^[a-zA-Z][a-zA-Z0-9+.-]*://") { $v = "http://$v" }
    [Uri]$parsed = $null
    if (-not [Uri]::TryCreate($v, [UriKind]::Absolute, [ref]$parsed) -or
        ($parsed.Scheme -ne "http" -and $parsed.Scheme -ne "https")) {
        throw "PublicUrl must be an http(s) URL: $value"
    }
    return $v
}

function Test-Http([string]$url) {
    try {
        $r = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 3
        return ($r.StatusCode -ge 200 -and $r.StatusCode -lt 500)
    } catch {
        return $false
    }
}

function Test-Backend {
    try {
        $h = Invoke-RestMethod -Uri "http://127.0.0.1:8080/api/health" -TimeoutSec 3
        return ($h.status -eq "UP")
    } catch {
        return $false
    }
}

# --- Settings --------------------------------------------------------------
$lanIp = Get-LanIp
$lanUrl = "http://${lanIp}:5173"
$baseUrl = Resolve-BaseUrl $PublicUrl
if (-not $baseUrl) { $baseUrl = $lanUrl }
$publicOrigin = ([Uri]$baseUrl).GetLeftPart([UriPartial]::Authority)

# These environment variables are inherited by the backend process.
$env:APP_RESET_BASE_URL = "$baseUrl/reset-password"
$env:APP_CORS_ALLOWED_ORIGINS = (@(
    "http://localhost:5173",
    "http://127.0.0.1:5173",
    $lanUrl,
    $publicOrigin
) | Select-Object -Unique) -join ","

# --- MySQL -----------------------------------------------------------------
$mysql = Get-Service -Name "MySQL80" -ErrorAction SilentlyContinue
if ($null -eq $mysql) {
    Write-Warning "MySQL80 service not found. Backend may fail to connect."
} elseif ($mysql.Status -ne "Running") {
    Write-Host "Starting MySQL80..." -ForegroundColor Yellow
    try {
        Start-Service "MySQL80"
        $mysql.WaitForStatus("Running", [TimeSpan]::FromSeconds(25))
    } catch {
        Write-Warning "Could not start MySQL80. Run PowerShell as Administrator once."
    }
}

# --- Backend ---------------------------------------------------------------
if (Test-Backend) {
    Write-Host "Backend is already running on port 8080." -ForegroundColor Green
} else {
    $mvn = Get-Command mvn.cmd -ErrorAction SilentlyContinue
    if (-not $mvn) { $mvn = Get-Command mvn -ErrorAction SilentlyContinue }
    if (-not $mvn) { throw "Maven (mvn) was not found in PATH." }

    $backendOut = Join-Path $logDir "backend.log"
    $backendErr = Join-Path $logDir "backend.err.log"
    $argLine = '/c ""' + $mvn.Source + '" spring-boot:run"'
    $backendProc = Start-Process -FilePath "cmd.exe" -ArgumentList $argLine `
        -WorkingDirectory $backendDir -WindowStyle Hidden `
        -RedirectStandardOutput $backendOut -RedirectStandardError $backendErr -PassThru
    Set-Content -Path (Join-Path $logDir "backend.pid") -Value $backendProc.Id

    $ready = $false
    for ($i = 0; $i -lt 70; $i++) {
        Start-Sleep -Seconds 2
        if (Test-Backend) { $ready = $true; break }
    }
    if (-not $ready) {
        throw "Backend did not become healthy. See $backendOut and $backendErr."
    }
    Write-Host "Backend started on port 8080." -ForegroundColor Green
}

# --- Frontend --------------------------------------------------------------
if (Test-Http "http://127.0.0.1:5173/") {
    Write-Host "Frontend is already running on port 5173." -ForegroundColor Green
} else {
    if (-not (Test-Path (Join-Path $frontendDir "node_modules\vite"))) {
        $npmCheck = Get-Command npm.cmd -ErrorAction SilentlyContinue
        if (-not $npmCheck) { throw "Node.js/npm was not found in PATH." }
        Write-Host "Installing frontend dependencies..." -ForegroundColor Yellow
        Push-Location $frontendDir
        try { & $npmCheck.Source install; if ($LASTEXITCODE -ne 0) { throw "npm install failed." } }
        finally { Pop-Location }
    }

    $npm = Get-Command npm.cmd -ErrorAction SilentlyContinue
    if (-not $npm) { throw "Node.js/npm was not found in PATH." }

    $frontendOut = Join-Path $logDir "frontend.log"
    $frontendErr = Join-Path $logDir "frontend.err.log"
    $argLine = '/c ""' + $npm.Source + '" run dev"'
    $frontendProc = Start-Process -FilePath "cmd.exe" -ArgumentList $argLine `
        -WorkingDirectory $frontendDir -WindowStyle Hidden `
        -RedirectStandardOutput $frontendOut -RedirectStandardError $frontendErr -PassThru
    Set-Content -Path (Join-Path $logDir "frontend.pid") -Value $frontendProc.Id

    $ready = $false
    for ($i = 0; $i -lt 30; $i++) {
        Start-Sleep -Seconds 1
        if (Test-Http "http://127.0.0.1:5173/") { $ready = $true; break }
    }
    if (-not $ready) {
        throw "Frontend did not start. See $frontendOut and $frontendErr."
    }
    Write-Host "Frontend started on port 5173 (all interfaces)." -ForegroundColor Green
}

Write-Host ""
Write-Host "Local URL:   http://localhost:5173" -ForegroundColor Cyan
Write-Host "LAN URL:     $lanUrl" -ForegroundColor Cyan
Write-Host "Reset links: $baseUrl/reset-password" -ForegroundColor Cyan
Write-Host "API health:  http://$lanIp`:8080/api/health" -ForegroundColor Cyan
Write-Host ""
Write-Host "Router port forwarding target: $lanIp  TCP 5173 -> 5173" -ForegroundColor Yellow
Write-Host "Allow TCP 5173 through Windows Firewall (Private profile)." -ForegroundColor Yellow
Write-Host "Reserve $lanIp for this PC in the router (DHCP reservation) so forwarding survives reboot." -ForegroundColor Yellow
Write-Host "For public reset links set AMTVM_PUBLIC_URL, e.g. http://YOUR-PUBLIC-IP:5173" -ForegroundColor Yellow
Write-Host "Logs: $logDir" -ForegroundColor DarkGray

if ($OpenBrowser) {
    Start-Process "http://localhost:5173"
}
