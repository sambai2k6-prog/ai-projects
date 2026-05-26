# ============================================================
# TalentFlow AI — Windows dev launcher (PowerShell)
# Overrides JAVA_HOME to Java 21 then uses exec:java so the
# app runs inside the Maven JVM — no child process spawned,
# no Windows CreateProcess classpath-length limit.
#
# Usage:
#   .\start-dev.ps1              # build + run (exec:java)
#   .\start-dev.ps1 -SkipBuild   # skip build, exec:java with existing classes
#   .\start-dev.ps1 -Jar         # run pre-built fat-JAR with java -jar
# ============================================================
param(
    [switch]$SkipBuild,
    [switch]$Jar
)

$ErrorActionPreference = "Stop"
$Root = $PSScriptRoot

# ── Java 21 (required — bytecode compiled for class file v65) ─────────────
$Java21Home = "C:\Program Files\Java\jdk-21.0.11"
if (-not (Test-Path "$Java21Home\bin\java.exe")) {
    throw "Java 21 not found at $Java21Home. Update the Java21Home variable in start-dev.ps1."
}
$env:JAVA_HOME = $Java21Home
$env:PATH = "$Java21Home\bin;$env:PATH"
Write-Host "Using Java: $(&"$Java21Home\bin\java.exe" -version 2>&1 | Select-Object -First 1)" -ForegroundColor Cyan

# ── Load .env into the current process ────────────────────────────────────
$EnvFile = Join-Path $Root ".env"
if (Test-Path $EnvFile) {
    Write-Host "Loading environment from .env ..." -ForegroundColor Cyan
    Get-Content $EnvFile | Where-Object { $_ -match "^\s*[^#]" -and $_ -match "=" } | ForEach-Object {
        $key, $value = $_ -split "=", 2
        [System.Environment]::SetEnvironmentVariable($key.Trim(), $value.Trim(), "Process")
    }
} else {
    Write-Warning ".env not found — copy .env.example to .env and fill in your API keys"
}

# ── Run via fat-JAR (java -jar) ────────────────────────────────────────────
if ($Jar) {
    $AppJar = Join-Path $Root "talentflow-app\target\talentflow-app-1.0.0-SNAPSHOT.jar"
    if (-not (Test-Path $AppJar)) {
        throw "JAR not found at $AppJar. Run without -Jar first to build."
    }
    Write-Host "`nStarting TalentFlow AI via java -jar ...`n" -ForegroundColor Green
    & "$Java21Home\bin\java.exe" `
        "-XX:+UseVirtualThreads" `
        "-XX:MaxRAMPercentage=75.0" `
        "-Dspring.profiles.active=dev" `
        "-jar" $AppJar
    return
}

# ── Build ──────────────────────────────────────────────────────────────────
if (-not $SkipBuild) {
    Write-Host "`nBuilding TalentFlow AI (skipping tests) ..." -ForegroundColor Cyan
    & mvn clean package -DskipTests --no-transfer-progress -f (Join-Path $Root "pom.xml")
    if ($LASTEXITCODE -ne 0) { throw "Maven build failed (exit $LASTEXITCODE)" }
}

# ── Run via exec:java (in-process, no fork, no classpath-length issue) ─────
Write-Host "`nStarting TalentFlow AI via exec:java (no fork) ...`n" -ForegroundColor Green
& mvn exec:java -pl talentflow-app --no-transfer-progress -f (Join-Path $Root "pom.xml")
