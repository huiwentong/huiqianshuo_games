# Local interactive preview with this PC's Android Studio Layoutlib.
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\env.ps1"
Push-Location $root
try {
    if (!(Test-Path 'games/balloon/build/tmp/kotlin-classes/debug/dev/local/balloons/Card.class')) {
        & "$PSScriptRoot\build.ps1" -Offline
    }
    $studio = 'C:/Program Files/Android/Android Studio'
    $design = "$studio/plugins/design-tools"
    $data = "$design/resources/layoutlib/data"
    $modules = "$env:GRADLE_USER_HOME/caches/modules-2/files-2.1"
    $api = (Get-ChildItem "$modules/com.android.tools.layoutlib" -Recurse -Filter 'layoutlib-api*.jar' | Select-Object -First 1).FullName
    $xml = (Get-ChildItem $modules -Recurse -Filter 'kxml2*.jar' | Select-Object -First 1).FullName
    $kt = (Get-ChildItem "$env:GRADLE_USER_HOME/wrapper" -Recurse -Filter 'kotlin-stdlib-2*.jar' | Select-Object -First 1).FullName
    $cp = "$kt;$design/lib/layoutlib.jar;$api;$studio/lib/*;$design/lib/*;games/balloon/build/tmp/kotlin-classes/debug;.cache;$xml"
    javac -proc:none -encoding UTF-8 -cp $cp -d .cache games/balloon/desktop/Play.java
    if ($LASTEXITCODE) { throw 'Preview compilation failed' }
    New-Item -ItemType Directory -Path .cache/audio -Force | Out-Null
    foreach ($sound in 'music','pop','win','fever','story0','story1','story2','story3','story4','story5') {
        if (!(Test-Path ".cache/audio/$sound.wav") -and (Get-Command ffmpeg -ErrorAction SilentlyContinue)) {
            ffmpeg -loglevel error -i "games/balloon/src/main/res/raw/balloon_$sound.ogg" -ac 1 -ar 16000 ".cache/audio/$sound.wav"
        }
    }
    & "$studio/jbr/bin/java.exe" -cp $cp Play $data
} finally {
    Pop-Location
}

