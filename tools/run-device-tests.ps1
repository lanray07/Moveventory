param([Parameter(Mandatory=$true)][string]$Serial, [ValidatePattern('^[a-zA-Z0-9_-]+$')][string]$Label = 'device', [ValidatePattern('^([0-9]{4,8})?$')][string]$DevicePin = '', [switch]$ProductionBillingProbe)
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
$sdkRoot = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adbTool = Join-Path $sdkRoot 'platform-tools\adb.exe'
if($DevicePin -and ((& $adbTool -s $Serial shell getprop ro.hardware).Trim() -ne 'ranchu')) { throw 'Credential injection is restricted to an isolated emulator, never a physical device.' }
$policy = (& $adbTool -s $Serial shell dumpsys window policy) -join "`n"
if ($LASTEXITCODE -ne 0) { throw 'Could not inspect the test device window policy.' }
if ($policy -match '(?m)^\s*(mIsShowing|showing)=true\s*$') { throw 'Test device is locked. Unlock the test device and verify its UI before running activity tests.' }
if ($DevicePin -and $policy -notmatch 'mIsShowing=false') { throw 'Could not verify that the owned QA emulator is unlocked.' }
& $adbTool -s $Serial install -r app/build/outputs/apk/debug/app-debug.apk
if ($LASTEXITCODE -ne 0) { throw 'App installation failed' }
& $adbTool -s $Serial install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
if ($LASTEXITCODE -ne 0) { throw 'Test installation failed' }
$testArguments = @('-s',$Serial,'shell','am','instrument','-w')
if($DevicePin) { $testArguments += @('-e','qa_pin',$DevicePin) }
if($ProductionBillingProbe) { $testArguments += @('-e','production_billing_probe','true') }
$testArguments += 'com.moveventory.app.debug.test/androidx.test.runner.AndroidJUnitRunner'
$testOutput = & $adbTool @testArguments 2>&1
$testOutput | Set-Content -Encoding utf8 "$Label-tests.log"
$testOutput | Write-Output
if (($testOutput -join "`n") -notmatch 'OK \(\d+ tests?\)') { throw 'Device tests did not report success; inspect the log' }
$destination = Join-Path 'deliverables/validation' $Label
New-Item -ItemType Directory -Force $destination | Out-Null
& $adbTool -s $Serial pull /sdcard/Android/data/com.moveventory.app.debug/files/validation "$destination/"
& $adbTool -s $Serial pull /sdcard/Android/data/com.moveventory.app.debug/files/screenshots "$destination/"
& $adbTool -s $Serial pull /sdcard/Android/data/com.moveventory.app.debug/files/premium-screenshots "$destination/"
