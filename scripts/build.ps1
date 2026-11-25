. "$PSScriptRoot\common.ps1"
Invoke-Pnpm --dir frontend install --frozen-lockfile
Invoke-Pnpm --dir frontend build
Invoke-Maven package '-DskipTests'
