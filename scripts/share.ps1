$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
Set-Location -LiteralPath $root
node scripts/verify-docs.mjs
if ($LASTEXITCODE) { throw 'Documentation checks failed' }
Add-Type -AssemblyName System.IO.Compression.FileSystem
$dest = Join-Path $root 'FandIt-v0.1-source.zip'
if (Test-Path -LiteralPath $dest) { throw 'Archive exists. Rename it before creating another.' }
$items = @('启动寻迹.bat','README.md','.editorconfig','.gitignore','backend/pom.xml','backend/src','database','docs',
    'frontend/package.json','frontend/package-lock.json','frontend/index.html','frontend/vite.config.js',
    'frontend/playwright.config.js','frontend/MAP.md','frontend/INTEGRATION.md','frontend/public','frontend/src','frontend/test','frontend/e2e','frontend/tools','scripts')
$archive = [IO.Compression.ZipFile]::Open($dest,[IO.Compression.ZipArchiveMode]::Create)
try {
    foreach ($part in $items) {
        $files = Get-ChildItem -LiteralPath $part -File -Force -Recurse
        foreach ($file in $files) {
            $name = $file.FullName.Substring($root.Length+1).Replace('\','/')
            if ($name -match '(^|/)(\.env|node_modules/|target/|dist/|__pycache__/)|\.(log|local\.yml|pem|key)$') { continue }
            [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive,$file.FullName,"FandIt/$name")
        }
    }
} finally { $archive.Dispose() }
Get-Item -LiteralPath $dest | Select-Object FullName,Length
