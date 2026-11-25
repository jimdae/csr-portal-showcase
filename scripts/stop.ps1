param([switch]$StopDatabase)
$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path $PSScriptRoot -Parent
Set-Location $ProjectRoot
if (Test-Path 'logs\processes.json') {
    $state = Get-Content 'logs\processes.json' -Raw | ConvertFrom-Json
    foreach ($processId in @($state.backend, $state.frontend)) {
        if ($processId) {
            $process = Get-CimInstance Win32_Process -Filter "ProcessId=$processId" -ErrorAction SilentlyContinue
            if ($process -and $process.CommandLine -like "*$ProjectRoot*") {
                Stop-Process -Id $processId -ErrorAction SilentlyContinue
                Write-Host "Stopped portal process $processId"
            }
        }
    }
    Remove-Item -LiteralPath 'logs\processes.json'
}
if ($StopDatabase) { docker compose stop db }
