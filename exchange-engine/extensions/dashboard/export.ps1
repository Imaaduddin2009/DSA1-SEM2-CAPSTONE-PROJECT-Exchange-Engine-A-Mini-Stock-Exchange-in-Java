$ErrorActionPreference = "Stop"
$root = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$out = Join-Path $root "out-export"

if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory -Force -Path $out | Out-Null

$sources = @()
$sources += Get-ChildItem -Path (Join-Path $root "core") -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$sources += Get-ChildItem -Path (Join-Path $root "extensions\dashboard") -Filter *.java | ForEach-Object { $_.FullName }

javac --release 11 -d $out $sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

java -cp $out extensions.dashboard.Export @args
exit $LASTEXITCODE
