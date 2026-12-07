param([string]$Serial = '')
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
python tools/localization.py --validate
if ($LASTEXITCODE -ne 0) { throw 'Localization validation failed' }
python tools/validate_store_copy.py
if ($LASTEXITCODE -ne 0) { throw 'Store copy validation failed' }
python -m unittest discover -s tools -p 'test_*.py'
if ($LASTEXITCODE -ne 0) { throw 'Localization unit tests failed' }
node --test server/test/*.test.mjs
if ($LASTEXITCODE -ne 0) { throw 'Receipt verification server tests failed' }
Push-Location server
try {
    $env:WRANGLER_SEND_METRICS = 'false'
    npm ci --ignore-scripts --no-audit --no-fund
    if ($LASTEXITCODE -ne 0) { throw 'Worker tool installation failed' }
    npm run worker:check
    if ($LASTEXITCODE -ne 0) { throw 'Worker compilation failed' }
    npm run worker:test
    if ($LASTEXITCODE -ne 0) { throw 'Worker runtime verification failed' }
} finally { Pop-Location }
./gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:lintDebug --console=plain
if ($LASTEXITCODE -ne 0) { throw 'Build or checks failed' }
if ($Serial) {
    $env:ANDROID_SERIAL = $Serial
    ./gradlew.bat :app:connectedDebugAndroidTest --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'Device tests failed' }
}
