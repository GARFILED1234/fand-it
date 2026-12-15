param([switch]$OpenBrowser)
$ErrorActionPreference = 'Stop'
$url = 'http://127.0.0.1:5173/'
$ports = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners() |
    Where-Object { $_.Address.ToString() -in '127.0.0.1','0.0.0.0','::' } |
    Select-Object -ExpandProperty Port
if ($ports -contains 5173) {
    try {
        $index = Invoke-WebRequest -UseBasicParsing -Uri $url -TimeoutSec 4
        $health = Invoke-RestMethod -Uri "${url}api/health" -TimeoutSec 4
        if ($index.Content -notmatch '<title>[^<]*FandIt' -or $health.status -ne 'UP') {
            throw 'Unexpected service'
        }
    } catch {
        throw 'Port 5173 is busy or the FandIt API is unavailable. Check the existing server.'
    }
    Write-Host "FandIt is already running at $url"
    if ($OpenBrowser) { Start-Process -FilePath $url }
    exit 0
}
if ($ports -contains 8080) { throw 'Port 8080 is busy. Check the existing backend before starting.' }
. "$PSScriptRoot/toolchain.ps1"
if (!(Test-Path frontend/node_modules/vite/bin/vite.js)) {
    npm.cmd --prefix frontend ci --no-audit --no-fund
    if ($LASTEXITCODE) { throw 'Dependency installation failed' }
}
mvn.cmd -ntp -f backend/pom.xml package
if ($LASTEXITCODE) { throw 'Backend build failed' }
if ($OpenBrowser) { node scripts/dev.mjs --open }
else { node scripts/dev.mjs }
exit $LASTEXITCODE
