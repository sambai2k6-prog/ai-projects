@echo off
setlocal EnableDelayedExpansion

:: ============================================================
:: TalentFlow AI — Windows dev launcher
:: Uses Java 21 + exec:java (runs in Maven JVM, no fork,
:: no Windows CreateProcess classpath-length limit).
::
:: Usage:
::   run.bat           — build (if JAR missing) then run
::   run.bat run       — skip build, run last JAR directly with java -jar
::   run.bat build     — build only, do not start the app
:: ============================================================

:: ── Java 21 JDK (required — app compiled for class file v65) ──────────────
set JAVA21=C:\Program Files\Java\jdk-21.0.11
if not exist "%JAVA21%\bin\java.exe" (
    echo [ERROR] Java 21 not found at %JAVA21%
    echo         Update the JAVA21 variable in run.bat to your JDK 21 path.
    exit /b 1
)
set JAVA_HOME=%JAVA21%
set PATH=%JAVA21%\bin;%PATH%
echo [INFO] Using Java: && "%JAVA21%\bin\java.exe" -version

:: ── Load .env into the current process ───────────────────────────────────
if not exist .env (
    echo [WARN] .env not found. Copy .env.example to .env and fill in your API keys.
) else (
    for /f "usebackq tokens=1,* delims==" %%A in (".env") do (
        set line=%%A
        if not "!line:~0,1!"=="#" if not "%%A"=="" (
            set "%%A=%%B"
        )
    )
    echo [INFO] Loaded environment from .env
)

:: ── Parse argument ────────────────────────────────────────────────────────
set MODE=%1
if "%MODE%"=="build" goto :build_only
if "%MODE%"=="run"   goto :run_jar

:: Default: build if JAR missing, then exec:java
set JAR=talentflow-app\target\talentflow-app-1.0.0-SNAPSHOT.jar
if not exist "%JAR%" (
    echo [INFO] JAR not found, building first...
    goto :build_then_exec
)
goto :exec_java

:build_only
call mvn clean install -DskipTests --no-transfer-progress
if %ERRORLEVEL% neq 0 ( echo [ERROR] Build failed & exit /b 1 )
echo [INFO] Build complete.
goto :eof

:build_then_exec
call mvn clean install -DskipTests --no-transfer-progress
if %ERRORLEVEL% neq 0 ( echo [ERROR] Build failed & exit /b 1 )

:exec_java
echo.
echo [INFO] Starting TalentFlow AI via exec:java (no fork, no classpath limit)...
echo.
call mvn exec:java -pl talentflow-app --no-transfer-progress
goto :eof

:run_jar
:: Fallback: run pre-built fat-JAR directly with java -jar
set JAR=talentflow-app\target\talentflow-app-1.0.0-SNAPSHOT.jar
if not exist "%JAR%" (
    echo [ERROR] JAR not found. Run  run.bat build  first.
    exit /b 1
)
echo.
echo [INFO] Starting TalentFlow AI via java -jar...
echo.
"%JAVA21%\bin\java.exe" ^
    -XX:+UseVirtualThreads ^
    -XX:MaxRAMPercentage=75.0 ^
    -Dspring.profiles.active=dev ^
    -jar "%JAR%"
goto :eof

endlocal
