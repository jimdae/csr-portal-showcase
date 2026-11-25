. "$PSScriptRoot\common.ps1"
docker compose up -d --wait db
if ($LASTEXITCODE -ne 0) { throw 'Database is not ready.' }
$dbUser = if ($env:DB_USER) { $env:DB_USER } else { 'csrportal' }
if (-not $env:TEST_DB_USER) { $env:TEST_DB_USER = $dbUser }
if (-not $env:TEST_DB_PASSWORD -and $env:DB_PASSWORD) { $env:TEST_DB_PASSWORD = $env:DB_PASSWORD }
if (-not $env:TEST_DB_URL) {
    $exists = docker compose exec -T db psql -U $dbUser -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname='csrportal_test'"
    if ($LASTEXITCODE -ne 0) { throw 'Cannot inspect the test database.' }
    if (($exists | Out-String).Trim() -ne '1') { docker compose exec -T db createdb -U $dbUser csrportal_test; if ($LASTEXITCODE -ne 0) { throw 'Cannot create test database.' } }
}
Invoke-Maven test
Invoke-Pnpm --dir frontend install --frozen-lockfile
Invoke-Pnpm --dir frontend build
Write-Host 'Backend tests and frontend production build passed.'
Write-Host 'With the portal running: .\scripts\test-browser.ps1'
