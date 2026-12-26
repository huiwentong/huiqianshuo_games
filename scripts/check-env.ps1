. "$PSScriptRoot\env.ps1"
foreach ($file in @(
    "$env:JAVA_HOME\bin\javac.exe",
    "$env:ANDROID_HOME\platforms\android-35\android.jar",
    "$env:ANDROID_HOME\build-tools\35.0.0\aapt2.exe",
    "$env:ANDROID_HOME\build-tools\35.0.0\apksigner.bat",
    "$env:ANDROID_HOME\platform-tools\adb.exe",
    "$root\gradle\wrapper\gradle-wrapper.jar"
)) {
    if (!(Test-Path -LiteralPath $file)) { throw "Missing $file" }
    Write-Output "[OK] $file"
}
javac -version
adb version
& "$root\gradlew.bat" --version
if ($LASTEXITCODE) { throw 'Gradle unavailable' }
