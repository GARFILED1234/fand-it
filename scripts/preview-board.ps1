param([switch]$BuildOnly, [switch]$OpenBrowser)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/toolchain.ps1"
# Fixed snapshots for the UI review. No checkout, merge or writes into backend/.
$dest=Join-Path $root 'target/board-preview'
$java='backend/src/main/java/cn/fandit'
New-Item -ItemType Directory -Force -Path $dest | Out-Null
function Export-BoardSnapshot([string]$commit,[string[]]$paths){
    $zip=Join-Path $dest "$commit.zip"
    git archive --format=zip -o $zip $commit -- @paths
    if($LASTEXITCODE){throw 'Missing preview objects. Fetch the project branches before running this script.'}
    Expand-Archive -LiteralPath $zip -DestinationPath $dest -Force
}
Export-BoardSnapshot 'fec22a9e443aed284d01799023d40e6075a8a9f6' @('backend','database')
Export-BoardSnapshot 'ec44ff58569186e8da3a047c17db7ef48c9d61b7' @("$java/item")
Export-BoardSnapshot '929af3a8a2b2624fe52df0a2cc056172f98b76d6' @("$java/common/AuditLog.java")
node scripts/prepare-board.mjs
if($LASTEXITCODE){throw 'Preview preparation failed'}
mvn.cmd -ntp -f "$dest/backend/pom.xml" -DskipTests package
if($LASTEXITCODE){throw 'Preview build failed'}
if($BuildOnly){return}
if(!(Test-Path frontend/node_modules/vite/bin/vite.js)){
    npm.cmd --prefix frontend ci --no-audit --no-fund
    if($LASTEXITCODE){throw 'Dependency installation failed'}
}
if([Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners() |
    Where-Object { $_.Port -in 5173,8080 }){throw 'Stop the previous local server on ports 5173 and 8080 first.'}
if(!$env:FANDIT_PREVIEW_PASSWORD){$env:FANDIT_PREVIEW_PASSWORD=[guid]::NewGuid().ToString('N'); Write-Host "board_admin / $env:FANDIT_PREVIEW_PASSWORD"}
if($OpenBrowser){node scripts/dev.mjs --board --open}
else{node scripts/dev.mjs --board}
