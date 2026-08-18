@echo off
rem =====================================================================
rem OpsGuard One-Click Starter -- single CMD window launcher
rem Starts (in background, no extra windows):
rem   Nacos(8848) + Kafka(9092) + gateway(8080) + orchestrator(8081)
rem   + knowledge(8082) + alert-simulator(8101)
rem Logs: .\logs\. This window stays open as the only console.
rem Prereq: DB 'opsguard' created (db\setup.sql) + modules packed
rem        (mvn clean package -DskipTests).
rem Stop: Ctrl+C on this window, then kill remaining java processes.
rem =====================================================================
setlocal
cd /d "%~dp0"

if not exist logs mkdir logs

rem ------------------------------------------------------------------
rem 0. verify prerequisites
rem ------------------------------------------------------------------
if not exist gateway\target\gateway-0.1.0-SNAPSHOT.jar             goto :build-first
if not exist orchestrator\target\orchestrator-0.1.0-SNAPSHOT.jar   goto :build-first
if not exist knowledge\target\knowledge-0.1.0-SNAPSHOT.jar         goto :build-first
if not exist alert-simulator\target\alert-simulator-0.1.0-SNAPSHOT.jar goto :build-first
if not exist .runtime\nacos\bin\startup.cmd                          goto :no-runtime
if not exist .runtime\kafka\bin\kafka-server-start.sh               goto :no-runtime

set "GIT_BASH=%ProgramFiles%\Git\bin\bash.exe"
if not exist "%GIT_BASH%" set "GIT_BASH=%ProgramFiles(x86)%\Git\bin\bash.exe"
if not exist "%GIT_BASH%" goto :no-git-bash

echo [OpsGuard] One-click starter: Nacos + Kafka + 4 services ...
echo [OpsGuard] Logs in .\logs\
echo.

rem ------------------------------------------------------------------
rem 1. Nacos (8848) if not already running
rem    Port-detect via PowerShell (Git for Windows pollutes PATH with unix
rem    find/findstr; PowerShell avoids that). exit 0 = already listening.
rem ------------------------------------------------------------------
powershell -NoProfile -Command "$c=Get-NetTCPConnection -LocalPort 8848 -State Listen -ErrorAction SilentlyContinue; exit ($null -eq $c)"
if errorlevel 1 (
  echo [1/4] Starting Nacos ...
  start "opsguard-nacos" /b cmd /c ""%~dp0.runtime\start-nacos.cmd""
) else (
  echo [1/4] Nacos already running (8848), skip.
)
echo.

rem ------------------------------------------------------------------
rem 2. Kafka (9092) if not already running
rem    Uses helper start-kafka.cmd -> Git Bash -> kafka-server-start.sh
rem    (kafka-server-start.bat has classpath-too-long issue on Windows).
rem ------------------------------------------------------------------
powershell -NoProfile -Command "$c=Get-NetTCPConnection -LocalPort 9092 -State Listen -ErrorAction SilentlyContinue; exit ($null -eq $c)"
if errorlevel 1 (
  echo [2/4] Starting Kafka (KRaft) ...
  start "opsguard-kafka" /b cmd /c ""%~dp0.runtime\start-kafka.cmd""
) else (
  echo [2/4] Kafka already running (9092), skip.
)
echo.

rem ------------------------------------------------------------------
rem 3. business services
rem ------------------------------------------------------------------
echo [3/4] Starting 4 services ...
start "opsguard-gateway"          /b java -jar "%~dp0gateway\target\gateway-0.1.0-SNAPSHOT.jar"            > "%~dp0logs\gateway.log"          2>&1
start "opsguard-orchestrator"     /b java -jar "%~dp0orchestrator\target\orchestrator-0.1.0-SNAPSHOT.jar" > "%~dp0logs\orchestrator.log"     2>&1
start "opsguard-knowledge"        /b java -jar "%~dp0knowledge\target\knowledge-0.1.0-SNAPSHOT.jar"        > "%~dp0logs\knowledge.log"        2>&1
start "opsguard-alert-simulator"  /b java -jar "%~dp0alert-simulator\target\alert-simulator-0.1.0-SNAPSHOT.jar" > "%~dp0logs\alert-simulator.log" 2>&1
echo.

echo ------------------------------------------------------------------
echo    Wait ~25s for components to come up ...
echo    Nacos(8848) Kafka(9092) gateway(8080) orchestrator(8081)
echo    knowledge(8082) alert-simulator(8101)   Logs: .\logs\
echo    Frontend: cd frontend ^&^& npm run dev   ->  http://localhost:5173
echo ------------------------------------------------------------------
timeout /t 25 /nobreak >nul
echo    Done. All services launched in background.

rem keep this window alive so background procs stay running
ping 127.0.0.1 -n 999999 >nul
exit /b 0

:build-first
echo [ERROR] Missing SNAPSHOT jars. Build first:  mvn clean package -DskipTests
pause
exit /b 1

:no-runtime
echo [ERROR] Missing .runtime components (nacos / kafka). Please unpack them first.
pause
exit /b 1

:no-git-bash
echo [ERROR] Git Bash not found (needed to start Kafka). Install Git for Windows.
pause
exit /b 1
