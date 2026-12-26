$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\env.ps1"
$compiler = Get-ChildItem "$env:GRADLE_USER_HOME\wrapper\dists\gradle-8.11.1-bin" -Recurse -Filter kotlin-compiler-embeddable-*.jar | Select-Object -First 1
if (!$compiler) { throw 'Run build.ps1 first' }
$lib = $compiler.DirectoryName
$stdlib = (Get-ChildItem "$lib\kotlin-stdlib-2*.jar" | Select-Object -First 1).FullName
$jar = "$root\.cache\round-tests.jar"
java -cp "$lib\*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath $stdlib "$root\games\balloon\src\main\java\dev\local\balloons\Round.kt" "$root\games\balloon\src\test\java\dev\local\balloons\RoundTest.kt" -d $jar
if ($LASTEXITCODE) { throw 'Test compilation failed' }
java -cp "$jar;$stdlib" dev.local.balloons.RoundTestKt
if ($LASTEXITCODE) { throw 'Test failed' }
