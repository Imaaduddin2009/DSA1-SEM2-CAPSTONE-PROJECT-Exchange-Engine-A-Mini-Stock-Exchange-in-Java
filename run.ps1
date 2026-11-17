$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

if (Test-Path "out") { Remove-Item -Recurse -Force "out" }
New-Item -ItemType Directory -Force -Path "out" | Out-Null

$sources = Get-ChildItem -Path "core" -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac --release 11 -d out $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

java -cp out core.Main
exit $LASTEXITCODE
