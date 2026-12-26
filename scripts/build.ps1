param([switch]$Offline)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\env.ps1"
$flags = @()
if ($Offline) { $flags += '--offline' }
& "$root\gradlew.bat" -p $root :app:assembleDebug @flags
if ($LASTEXITCODE) { throw "Gradle failed ($LASTEXITCODE)" }
$apk = "$root\app\build\outputs\apk\debug\app-debug.apk"
& "$env:ANDROID_HOME\build-tools\35.0.0\apksigner.bat" verify --verbose $apk
if ($LASTEXITCODE) { throw 'APK signature verification failed' }
Write-Output $apk
