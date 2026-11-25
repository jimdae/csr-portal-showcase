. "$PSScriptRoot\common.ps1"
if (-not $env:GEMINI_API_KEY) { throw 'Set GEMINI_API_KEY in the project .env first.' }
Wait-Url 'http://127.0.0.1:15174'
$env:LIVE_GEMINI='true'
Push-Location frontend
try { Invoke-Pnpm exec playwright test tests/gemini.spec.js } finally { Pop-Location; Remove-Item Env:LIVE_GEMINI -ErrorAction SilentlyContinue }
