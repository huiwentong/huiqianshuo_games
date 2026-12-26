$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\..\..\..\scripts\env.ps1"
$compiler = Get-ChildItem "$env:GRADLE_USER_HOME\wrapper\dists\gradle-8.11.1-bin" -Recurse -Filter kotlin-compiler-embeddable-*.jar | Select-Object -First 1
$lib = $compiler.DirectoryName
$stdlib = (Get-ChildItem "$lib\kotlin-stdlib-2*.jar" | Select-Object -First 1).FullName
$jar = "$root\.cache\snake-tests.jar"
New-Item -ItemType Directory -Force "$root\.cache" | Out-Null
java -cp "$lib\*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -classpath $stdlib "$PSScriptRoot\..\src\main\java\dev\local\games\gsnake\Orchard.kt" "$PSScriptRoot\OrchardTest.kt" -d $jar
if ($LASTEXITCODE) { throw 'Test compilation failed' }
java -cp "$jar;$stdlib" dev.local.games.gsnake.OrchardTestKt
if ($LASTEXITCODE) { throw 'Test failed' }
