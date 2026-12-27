$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\..\..\scripts\env.ps1"
$compiler = Get-ChildItem "$env:GRADLE_USER_HOME\wrapper\dists\gradle-8.11.1-bin" -Recurse -Filter kotlin-compiler-embeddable-*.jar | Select-Object -First 1
if (!$compiler) { throw 'Run build.ps1 first' }
$lib = $compiler.DirectoryName
$stdlib = (Get-ChildItem "$lib\kotlin-stdlib-2*.jar" | Select-Object -First 1).FullName
New-Item -ItemType Directory -Force "$PSScriptRoot\build" | Out-Null
$jar = "$PSScriptRoot\build\brick-test.jar"
java -cp "$lib\*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath $stdlib "$root\core\game-api\src\main\java\dev\local\gameapi\Checkpoint.kt" "$PSScriptRoot\src\main\java\dev\local\games\gbrick\Arcade.kt" "$PSScriptRoot\src\main\java\dev\local\games\gbrick\CandyLevel.kt" "$PSScriptRoot\src\test\java\dev\local\games\gbrick\Rules.kt" -d $jar
if ($LASTEXITCODE) { throw 'Brick test compilation failed' }
java -cp "$jar;$stdlib" dev.local.games.gbrick.RulesKt
if ($LASTEXITCODE) { throw 'Brick test failed' }
