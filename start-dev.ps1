# ============================================================
# TalentFlow AI — Windows dev launcher
# Builds the fat-JAR then runs it; the classpath lives inside
# the JAR manifest so Windows CreateProcess error=206 can't occur.
#
# Usage:
#   .\start-dev.ps1              # build + run
#   .\start-dev.ps1 -SkipBuild   # run previously built JAR
# ============================================================
param(
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$Root   = $PSScriptRoot
$AppJar = Join-Path $Root "talentflow-app\target\talentflow-app-1.0.0-SNAPSHOT.jar"
$EnvFile = Join-Path $Root ".env"

# ── Load .env into the current process ────────────────────────────────────────
if (Test-Path $EnvFile) {
    Write-Host "Loading environment from .env ..." -ForegroundColor Cyan
    Get-Content $EnvFile | Where-Object { $_ -match "^\s*[^#]" -and $_ -match "=" } | ForEach-Object {
        $key, $value = $_ -split "=", 2
        [System.Environment]::SetEnvironmentVariable($key.Trim(), $value.Trim(), "Process")
    }
} else {
    Write-Warning ".env not found — copy .env.example to .env and fill in your API keys"
}

# ── Build ──────────────────────────────────────────────────────────────────────
if (-not $SkipBuild) {
    Write-Host "`nBuilding TalentFlow AI (skipping tests) ..." -ForegroundColor Cyan
    & mvn clean package -DskipTests --no-transfer-progress -f (Join-Path $Root "pom.xml")
    if ($LASTEXITCODE -ne 0) { throw "Maven build failed (exit $LASTEXITCODE)" }
}

if (-not (Test-Path $AppJar)) {
    throw "JAR not found at $AppJar — run without -SkipBuild first"
}

# ── Run ────────────────────────────────────────────────────────────────────────
Write-Host "`nStarting TalentFlow AI ...`n" -ForegroundColor Green

& java `
    "-XX:+UseVirtualThreads" `
    "-XX:MaxRAMPercentage=75.0" `
    "-Dspring.profiles.active=dev" `
    "-Dserver.port=8080" `
    "-jar" `
    $AppJar
