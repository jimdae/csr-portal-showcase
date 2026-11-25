$ErrorActionPreference = 'Stop'
$ProjectRoot = Split-Path $PSScriptRoot -Parent
Set-Location $ProjectRoot
if (Test-Path '.env') {
    foreach ($line in Get-Content '.env') {
        if ($line -match '^\s*([A-Z_][A-Z0-9_]*)=(.*)$') {
            $key = $Matches[1]
            $value = $Matches[2].Trim().Trim('"').Trim("'")
            [Environment]::SetEnvironmentVariable($key, $value, 'Process')
        }
    }
}
$NodeExecutable = (Get-Command node -ErrorAction Stop).Source
$PnpmCommand = Get-Command pnpm.cmd -ErrorAction SilentlyContinue
function Invoke-Pnpm {
    if ($PnpmCommand) { & $PnpmCommand.Source @args }
    else { throw 'pnpm is required. Install Node.js 22.12+ and run: npm install -g pnpm@11.19.0' }
    if ($LASTEXITCODE -ne 0) { throw "pnpm failed ($LASTEXITCODE)" }
}
function Invoke-Maven {
    & "$ProjectRoot\backend\mvnw.cmd" -B -ntp -f "$ProjectRoot\backend\pom.xml" @args
    if ($LASTEXITCODE -ne 0) { throw "Maven failed ($LASTEXITCODE)" }
}
function Wait-Url([string]$Url) {
    for ($attempt = 0; $attempt -lt 60; $attempt++) {
        try { $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 2; if ($response.StatusCode -eq 200) { return } } catch {}
        Start-Sleep -Seconds 1
    }
    throw "Server not ready: $Url. Check logs in $ProjectRoot\logs."
}

