param(
    [ValidateScript({ $_ -cmatch '\A[a-z][a-z0-9]{1,29}\z' })][string]$Id = 'balloon',
    [switch]$Offline
)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\env.ps1"
if (!(Test-Path -LiteralPath "$root\games\$Id\build.gradle.kts")) { throw "Unknown game: $Id" }
if ($PSBoundParameters.ContainsKey('Id')) {
    $flags = @()
    if ($Offline) { $flags += '--offline' }
    & "$root\gradlew.bat" -p $root ":games:${Id}:testDebugUnitTest" :app:assembleDebug @flags
    if ($LASTEXITCODE) { throw "Module test or integration build failed: $Id" }
    # These games ship deterministic Kotlin simulations outside JUnit.
    $checks = @{
        match3 = 'tests/check.ps1'
        brick = 'test-rules.ps1'
    }
    if ($checks.ContainsKey($Id)) {
        & (Join-Path "$root/games/$Id" $checks[$Id])
    }
    if ($Id -ne 'balloon') { return }
}
$compiler = Get-ChildItem "$env:GRADLE_USER_HOME\wrapper\dists\gradle-8.11.1-bin" -Recurse -Filter kotlin-compiler-embeddable-*.jar | Select-Object -First 1
if (!$compiler) { throw 'Run build.ps1 first' }
$lib = $compiler.DirectoryName
$stdlib = (Get-ChildItem "$lib\kotlin-stdlib-2*.jar" | Select-Object -First 1).FullName
$jar = "$root\.cache\round-tests.jar"
java -cp "$lib\*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath $stdlib "$root\core\game-api\src\main\java\dev\local\gameapi\Checkpoint.kt" "$root\games\balloon\src\main\java\dev\local\balloons\Round.kt" "$root\games\balloon\src\test\java\dev\local\balloons\RoundTest.kt" -d $jar
if ($LASTEXITCODE) { throw 'Test compilation failed' }
java -cp "$jar;$stdlib" dev.local.balloons.RoundTestKt
if ($LASTEXITCODE) { throw 'Test failed' }
