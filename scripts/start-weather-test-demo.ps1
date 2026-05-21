$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$frontendDir = Join-Path $root 'frontend'
$logsDir = Join-Path $root 'logs'
$pidDir = Join-Path $logsDir 'pids'

New-Item -ItemType Directory -Force -Path $logsDir | Out-Null
New-Item -ItemType Directory -Force -Path $pidDir | Out-Null

$javaHome = 'C:\Users\admin\.jdks\openjdk-22.0.2'
$javaExe = Join-Path $javaHome 'bin\java.exe'
$mvnCmd = Join-Path $root 'mvnw.cmd'
$npmCmd = 'D:\Program Files\nodejs\npm.cmd'

if (-not (Test-Path -LiteralPath $javaExe)) {
    throw "Java not found: $javaExe"
}
if (-not (Test-Path -LiteralPath $mvnCmd)) {
    throw "Maven wrapper not found: $mvnCmd"
}
if (-not (Test-Path -LiteralPath $npmCmd)) {
    throw "npm not found: $npmCmd"
}

$busyPorts = @()
foreach ($port in @(8081, 5174)) {
    $connections = Get-NetTCPConnection -LocalPort $port -ErrorAction SilentlyContinue
    if ($connections) {
        $busyPorts += $port
    }
}
if ($busyPorts.Count -gt 0) {
    throw "Port in use: $($busyPorts -join ', '). Run scripts\\stop-weather-test-demo.cmd first or free the port manually."
}

$env:JAVA_HOME = $javaHome
$env:Path = "$javaHome\bin;$env:Path"

Push-Location $root
try {
    & $mvnCmd '-s' 'maven-settings.xml' '-DskipTests' 'compile' 'dependency:copy-dependencies' '-DincludeScope=runtime' '-DoutputDirectory=target\dependency'
    if ($LASTEXITCODE -ne 0) {
        throw "Maven build failed with exit code $LASTEXITCODE"
    }
} finally {
    Pop-Location
}

$backendOut = Join-Path $logsDir 'weather-test-demo-backend.out.log'
$backendErr = Join-Path $logsDir 'weather-test-demo-backend.err.log'
$frontendOut = Join-Path $logsDir 'weather-test-demo-frontend.out.log'
$frontendErr = Join-Path $logsDir 'weather-test-demo-frontend.err.log'

$classpath = "$root\target\classes;$root\target\dependency\*"
$backendArgs = @(
    '-Dfile.encoding=UTF-8',
    '--add-opens=java.base/java.lang=ALL-UNNAMED',
    '--add-opens=java.base/java.util=ALL-UNNAMED',
    '-cp',
    $classpath,
    'com.itheima.flinkpro.demo.WeatherTestPipelineLauncher'
)

$backendProc = Start-Process -FilePath $javaExe -ArgumentList $backendArgs -WorkingDirectory $root -RedirectStandardOutput $backendOut -RedirectStandardError $backendErr -WindowStyle Hidden -PassThru
$frontendProc = Start-Process -FilePath $npmCmd -ArgumentList @('run', 'dev:test') -WorkingDirectory $frontendDir -RedirectStandardOutput $frontendOut -RedirectStandardError $frontendErr -WindowStyle Hidden -PassThru

Set-Content -Path (Join-Path $pidDir 'weather-test-demo-backend.pid') -Value $backendProc.Id -Encoding ascii
Set-Content -Path (Join-Path $pidDir 'weather-test-demo-frontend.pid') -Value $frontendProc.Id -Encoding ascii

function Wait-HttpReady {
    param(
        [Parameter(Mandatory = $true)]
        [string] $Url,
        [int] $TimeoutSeconds = 60
    )

    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        try {
            $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 5
            if ($response.StatusCode -ge 200 -and $response.StatusCode -lt 500) {
                return $true
            }
        } catch {
        }
        Start-Sleep -Seconds 2
    }
    return $false
}

$backendReady = Wait-HttpReady -Url 'http://localhost:8081/api/test/weather/province/dashboard?trendLimit=5' -TimeoutSeconds 90
$frontendReady = Wait-HttpReady -Url 'http://localhost:5174/test.html' -TimeoutSeconds 90

Write-Host ''
Write-Host 'Weather test demo started.'
Write-Host "Backend PID : $($backendProc.Id)"
Write-Host "Frontend PID: $($frontendProc.Id)"
Write-Host 'Backend URL : http://localhost:8081/api/test/weather/province/dashboard?trendLimit=5'
Write-Host 'Frontend URL: http://localhost:5174/test.html'
Write-Host "Backend ready : $backendReady"
Write-Host "Frontend ready: $frontendReady"
Write-Host "Backend log   : $backendOut"
Write-Host "Frontend log  : $frontendOut"
