$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$java = Join-Path $repoRoot ".tools\jdk21\jdk-21.0.13.1+2\bin\java.exe"
$jar = Join-Path $repoRoot "apps\backend\target\flownex-api-0.1.0-SNAPSHOT.jar"

& $java -jar $jar
exit $LASTEXITCODE
