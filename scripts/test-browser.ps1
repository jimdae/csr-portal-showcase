. "$PSScriptRoot\common.ps1"
Wait-Url 'http://127.0.0.1:15174'
Push-Location frontend
try { Invoke-Pnpm exec playwright test } finally { Pop-Location }
