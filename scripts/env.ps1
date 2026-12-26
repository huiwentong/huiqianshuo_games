$root = Split-Path -Parent $PSScriptRoot
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$cacheRoot = $root
if (Test-Path -LiteralPath "$root\.git" -PathType Leaf) {
    # Linked worktrees can reuse the main checkout's downloaded Gradle artifacts.
    $common = git -C $root rev-parse --path-format=absolute --git-common-dir
    if ($LASTEXITCODE -eq 0 -and $common -and (Split-Path $common -Leaf) -eq '.git') {
        $cacheRoot = Split-Path $common -Parent
    }
}
$env:GRADLE_USER_HOME = "$cacheRoot\.cache\gradle"
$env:ANDROID_USER_HOME = "$root\.cache\android"
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:ANDROID_HOME\cmdline-tools\latest\bin;$env:Path"
