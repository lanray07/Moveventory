param([Parameter(Mandatory=$true)][string]$Serial, [ValidatePattern('^[a-zA-Z0-9_-]+$')][string]$Label = 'device')
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
$sdkRoot = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adbTool = Join-Path $sdkRoot 'platform-tools\adb.exe'
& $adbTool -s $Serial install -r app/build/outputs/apk/debug/app-debug.apk
if ($LASTEXITCODE -ne 0) { throw 'App installation failed' }
& $adbTool -s $Serial install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
if ($LASTEXITCODE -ne 0) { throw 'Test installation failed' }
$testOutput = & $adbTool -s $Serial shell am instrument -w com.moveventory.app.debug.test/androidx.test.runner.AndroidJUnitRunner 2>&1
$testOutput | Set-Content -Encoding utf8 "$Label-tests.log"
$testOutput | Write-Output
if (($testOutput -join "`n") -notmatch 'OK \(\d+ tests?\)') { throw 'Device tests did not report success; inspect the log' }
$destination = Join-Path 'deliverables/validation' $Label
New-Item -ItemType Directory -Force $destination | Out-Null
& $adbTool -s $Serial pull /sdcard/Android/data/com.moveventory.app.debug/files/validation "$destination/"
& $adbTool -s $Serial pull /sdcard/Android/data/com.moveventory.app.debug/files/screenshots "$destination/"
