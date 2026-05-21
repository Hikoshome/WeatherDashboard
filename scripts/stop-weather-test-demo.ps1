$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$pidDir = Join-Path $root 'logs\pids'

function Stop-ByPidFile {
    param(
        [Parameter(Mandatory = $true)]
        [string] $Name
    )

    $pidFile = Join-Path $pidDir "$Name.pid"
    if (-not (Test-Path -LiteralPath $pidFile)) {
        Write-Host "$Name pid file not found."
        return
    }

    $pidValue = Get-Content -Path $pidFile -ErrorAction Stop | Select-Object -First 1
    if ($pidValue -match '^\d+$') {
        $proc = Get-Process -Id ([int] $pidValue) -ErrorAction SilentlyContinue
        if ($proc) {
            Stop-Process -Id $proc.Id -Force
            Write-Host "Stopped $Name (PID $($proc.Id))."
        } else {
            Write-Host "$Name process already stopped."
        }
    }
    Remove-Item -LiteralPath $pidFile -Force
}

Stop-ByPidFile -Name 'weather-test-demo-backend'
Stop-ByPidFile -Name 'weather-test-demo-frontend'
