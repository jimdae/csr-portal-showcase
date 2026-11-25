param([switch]$SkipBuild)
. "$PSScriptRoot\common.ps1"
foreach ($port in @(15433,18081,15174)) {
    if ($port -ne 15433 -and (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue)) {
        throw "Port $port is already in use. If this portal is running, use scripts/stop.ps1 first."
    }
}
if (-not $env:DB_PASSWORD) { throw 'Set DB_PASSWORD in .env before starting.' }
if (-not $env:DEMO_ENABLED) { $env:DEMO_ENABLED = 'true' }
if ($env:DEMO_ENABLED -eq 'true' -and -not $env:DEMO_PASSWORD) {
    throw 'Set DEMO_PASSWORD in .env before enabling sample users.'
}
docker compose up -d --wait db
if ($LASTEXITCODE -ne 0) { throw 'Docker database startup failed.' }
if (-not $SkipBuild) {
    Invoke-Pnpm --dir frontend install --frozen-lockfile
    Invoke-Pnpm --dir frontend build
    Invoke-Maven package '-DskipTests'
}
New-Item -ItemType Directory -Force logs | Out-Null
$java = (Get-Command java -ErrorAction Stop).Source
$backend = Start-Process -FilePath $java -ArgumentList '-jar', ('"' + "$ProjectRoot\backend\target\csr-portal-0.0.1-SNAPSHOT.jar" + '"') -WorkingDirectory $ProjectRoot -WindowStyle Hidden -RedirectStandardOutput "$ProjectRoot\logs\backend.log" -RedirectStandardError "$ProjectRoot\logs\backend-error.log" -PassThru
@{ backend = $backend.Id; frontend = $null } | ConvertTo-Json | Set-Content 'logs\processes.json'
Wait-Url 'http://127.0.0.1:18081/api/auth/csrf'
$frontend = Start-Process -FilePath $NodeExecutable -ArgumentList ('"' + "$ProjectRoot\frontend\node_modules\vite\bin\vite.js" + '"'), 'preview', '--host', '127.0.0.1' -WorkingDirectory "$ProjectRoot\frontend" -WindowStyle Hidden -RedirectStandardOutput "$ProjectRoot\logs\frontend.log" -RedirectStandardError "$ProjectRoot\logs\frontend-error.log" -PassThru
@{ backend = $backend.Id; frontend = $frontend.Id } | ConvertTo-Json | Set-Content 'logs\processes.json'
Wait-Url 'http://127.0.0.1:15174'
Write-Host 'Portal ready: http://127.0.0.1:15174'
Write-Host 'Demo account: demo. Use the DEMO_PASSWORD value in your local .env.'
