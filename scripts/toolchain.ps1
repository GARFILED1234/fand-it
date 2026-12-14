$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
Set-Location -LiteralPath $root
$candidates = @($env:JAVA_HOME)
$candidates += @(Get-ChildItem -Path "$env:ProgramFiles\Java\*","$env:ProgramFiles\Eclipse Adoptium\*","$env:ProgramFiles\JetBrains\IntelliJ*\jbr","$HOME\.jdks\*" -Directory -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName })
foreach ($jdk in $candidates) {
    if ($jdk -and (Test-Path "$jdk\bin\javac.exe") -and (Test-Path "$jdk\release")) {
        if (Select-String -Path "$jdk\release" -Pattern '^JAVA_VERSION="(17|21)[."]' -Quiet) {
            $env:JAVA_HOME = $jdk
            $env:Path = "$jdk\bin;$env:Path"
            Write-Host "Using $jdk"
            return
        }
    }
}
throw 'Set JAVA_HOME to a JDK 17 or 21 directory.'
