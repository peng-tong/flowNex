$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent $PSScriptRoot
$env:JAVA_HOME = Join-Path $repoRoot ".tools\jdk21\jdk-21.0.13.1+2"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

if ([string]::IsNullOrWhiteSpace($env:DOCKER_HOST)) {
    $env:DOCKER_HOST = "npipe:////./pipe/dockerDesktopLinuxEngine"
}

& "D:\apache-maven-3.9.10\bin\mvn.cmd" @args
exit $LASTEXITCODE
