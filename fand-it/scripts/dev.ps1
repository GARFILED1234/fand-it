. "$PSScriptRoot/toolchain.ps1"
if (!(Test-Path frontend/node_modules/vite/bin/vite.js)) {
    npm.cmd --prefix frontend ci --no-audit --no-fund
    if ($LASTEXITCODE) { throw 'Dependency installation failed' }
}
mvn.cmd -ntp -f backend/pom.xml package
if ($LASTEXITCODE) { throw 'Backend build failed' }
node scripts/dev.mjs
exit $LASTEXITCODE
