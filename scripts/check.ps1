. "$PSScriptRoot/toolchain.ps1"
mvn.cmd -ntp -f backend/pom.xml package
if ($LASTEXITCODE) { throw 'Backend build failed' }
npm.cmd --prefix frontend ci --no-fund --no-audit
if ($LASTEXITCODE) { throw 'Dependency installation failed' }
npm.cmd --prefix frontend test
if ($LASTEXITCODE) { throw 'Web tests failed' }
npm.cmd --prefix frontend run build
if ($LASTEXITCODE) { throw 'Web build failed' }
