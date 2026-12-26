$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\env.ps1"
$compiler = Get-ChildItem "$env:GRADLE_USER_HOME\wrapper\dists\gradle-8.11.1-bin" -Recurse -Filter kotlin-compiler-embeddable-*.jar | Select-Object -First 1
if (!$compiler) { throw 'Run build.ps1 first' }
$lib = $compiler.DirectoryName
$stdlib = (Get-ChildItem "$lib\kotlin-stdlib-2*.jar" | Select-Object -First 1).FullName
$jar = "$root\.cache\lobby-tests.jar"
$src = "$root\app\src"
java -cp "$lib\*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath $stdlib "$src\main\java\dev\local\balloons\lobby\ShuffleBag.kt" "$src\test\java\dev\local\balloons\lobby\ShuffleBagTest.kt" -d $jar
if ($LASTEXITCODE) { throw 'Lobby test compilation failed' }
java -cp "$jar;$stdlib" dev.local.balloons.lobby.ShuffleBagTestKt
if ($LASTEXITCODE) { throw 'Lobby shuffle test failed' }
