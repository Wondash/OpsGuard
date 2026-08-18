# OpsGuard One-Click Starter (PowerShell)  — 推荐方式
# 一次性在后台拉起：Nacos(8848) + Kafka(9092) + gateway/orchestrator/knowledge/alert-simulator
# 用法：powershell -ExecutionPolicy Bypass -File start.ps1
$ErrorActionPreference = 'SilentlyContinue'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$logs = Join-Path $root 'logs'
New-Item -ItemType Directory -Force -Path $logs | Out-Null

function Is-Port([int]$p) { $null -ne (Get-NetTCPConnection -LocalPort $p -State Listen -ErrorAction SilentlyContinue) }
function Start-Bg($name, $cmd, $args, $logName) {
    $out = Join-Path $logs $logName
    if (-not (Test-Path (Join-Path $root ".runtime"))) { }
    Start-Process -FilePath $cmd -ArgumentList $args -WorkingDirectory $root -RedirectStandardOutput $out -RedirectStandardError $out -WindowStyle Hidden
    Write-Host ("  started {0}  -> {1}" -f $name, $logName)
}

Write-Host "[OpsGuard] One-click starter (PowerShell)"

# 1) Nacos
if (Is-Port 8848) { Write-Host "[1/4] Nacos already running (8848), skip" }
else {
    Write-Host "[1/4] Starting Nacos ..."
    $nacosBin = Join-Path $root '.runtime\nacos\bin'
    $nacosOut = Join-Path $logs 'nacos.log'
    Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', "cd /d `"$nacosBin`" && startup.cmd -m standalone > `"$nacosOut`" 2>&1" -WindowStyle Hidden
}

# 2) Kafka (via Git Bash, KRaft; .bat has classpath-too-long issue)
if (Is-Port 9092) { Write-Host "[2/4] Kafka already running (9092), skip" }
else {
    Write-Host "[2/4] Starting Kafka ..."
    $kafkaDir = Join-Path $root '.runtime\kafka'
    $kafkaOut = Join-Path $logs 'kafka.log'
    $bash = 'C:\Program Files\Git\bin\bash.exe'
    if (-not (Test-Path $bash)) { $bash = 'C:\Program Files (x86)\Git\bin\bash.exe' }
    Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', "cd /d `"$kafkaDir`" && `"$bash`" -c `"KAFKA_HEAP_OPTS='-Xmx512m -Xms256m' ./bin/kafka-server-start.sh config/kraft/server.properties`" > `"$kafkaOut`" 2>&1" -WindowStyle Hidden
}

# 3) business services
Write-Host "[3/4] Starting 4 services ..."
$svcs = @(
  @{ name='gateway';         port=8080; jar='gateway\target\gateway-0.1.0-SNAPSHOT.jar' },
  @{ name='orchestrator';    port=8081; jar='orchestrator\target\orchestrator-0.1.0-SNAPSHOT.jar' },
  @{ name='knowledge';       port=8082; jar='knowledge\target\knowledge-0.1.0-SNAPSHOT.jar' },
  @{ name='alert-simulator'; port=8101; jar='alert-simulator\target\alert-simulator-0.1.0-SNAPSHOT.jar' }
)
foreach ($s in $svcs) {
    if (Is-Port $s.port) { Write-Host ("  {0} already running (skip)" -f $s.name); continue }
    $jar = Join-Path $root ($s.jar)
    Start-Bg $s.name 'java' @('-jar', $jar) "$($s.name).log"
}
Write-Host ""
Write-Host "Done. Services:"
Write-Host "  Nacos 8848  Kafka 9092  gateway 8080  orchestrator 8081  knowledge 8082  sim 8101"
Write-Host "  Frontend:  cd frontend && npm run dev  ->  http://localhost:5173"
Write-Host "  Logs: .\logs\"
