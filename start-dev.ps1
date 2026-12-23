# ---------------------------------------------------------------------------
# AMTVM - manual launcher.
#
# Right-click this file -> "Run with PowerShell", or:
#   powershell -ExecutionPolicy Bypass -File .\start-dev.ps1
#   powershell -ExecutionPolicy Bypass -File .\start-dev.ps1 -PublicUrl "http://PUBLIC-IP:5173"
#
# Both servers run in the background with logs in .\logs and listen on all
# interfaces so LAN access and router port forwarding work.
# ---------------------------------------------------------------------------

[CmdletBinding()]
param(
    [string]$PublicUrl = $env:AMTVM_PUBLIC_URL
)

& "$PSScriptRoot\start-amtvm.ps1" -PublicUrl $PublicUrl -OpenBrowser
