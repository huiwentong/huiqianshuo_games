param([string]$Studio = 'C:/Program Files/Android/Android Studio', [switch]$Record)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot/../../scripts/env.ps1"
$design = "$Studio/plugins/design-tools"
$modules = "$env:GRADLE_USER_HOME/caches/modules-2/files-2.1"
$api = (Get-ChildItem "$modules/com.android.tools.layoutlib" -Recurse -Filter 'layoutlib-api*.jar' -Exclude '*-sources.jar','*-javadoc.jar' | Select-Object -First 1).FullName
$xml = (Get-ChildItem $modules -Recurse -Filter 'kxml2*.jar' -Exclude '*-sources.jar','*-javadoc.jar' | Select-Object -First 1).FullName
$kt = (Get-ChildItem "$env:GRADLE_USER_HOME/wrapper" -Recurse -Filter 'kotlin-stdlib-2*.jar' -Exclude '*-sources.jar','*-javadoc.jar' | Select-Object -First 1).FullName
Push-Location $PSScriptRoot
try {
    $cp = "$kt;$design/lib/layoutlib.jar;$api;$Studio/lib/*;$design/lib/*;build/tmp/kotlin-classes/debug;../../core/game-api/build/tmp/kotlin-classes/debug;build/preview;$xml"
    New-Item -ItemType Directory -Force build/preview | Out-Null
    javac -proc:none -encoding UTF-8 -cp $cp -d build/preview desktop/CheckCandy.java
    if ($LASTEXITCODE) { throw 'Build brick debug classes before running preview tests' }
    & "$Studio/jbr/bin/java.exe" -ea "-Dbrick.record=$($Record.IsPresent)" -cp $cp CheckCandy "$design/resources/layoutlib/data"
    if ($LASTEXITCODE) { throw 'Preview test failed' }
} finally { Pop-Location }
