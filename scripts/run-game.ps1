param([switch]$StartOnly, [switch]$SoftwareGraphics)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\env.ps1"
$env:ANDROID_AVD_HOME = "$env:ANDROID_USER_HOME\avd"
$name = 'Balloon_API26'
$dir = "$env:ANDROID_AVD_HOME\$name.avd"
$images = "$root\.cache\sdk\system-images\android-26\default\x86"
$emu = "$env:ANDROID_HOME\emulator\emulator.exe"
$apk = "$root\app\build\outputs\apk\debug\app-debug.apk"
$serial = 'emulator-5560'
if (!(Test-Path "$images\system.img")) { throw "Missing Android 26 image in $images" }
if (!(Test-Path $apk)) { & "$PSScriptRoot\build.ps1" -Offline }
New-Item -ItemType Directory -Force $dir | Out-Null
$devices = adb devices
if (!($devices -match "^$serial\s")) {
    @"
avd.ini.encoding=UTF-8
path=$dir
target=android-26
"@ | Set-Content "$env:ANDROID_AVD_HOME\$name.ini" -Encoding ascii
    @"
AvdId=$name
avd.ini.displayname=Balloon API 26
abi.type=x86
hw.cpu.arch=x86
hw.cpu.ncore=1
hw.ramSize=1536
vm.heapSize=192
disk.dataPartition.size=2048M
hw.lcd.width=480
hw.lcd.height=854
hw.lcd.density=200
hw.keyboard=yes
hw.mainKeys=no
hw.camera.back=none
hw.camera.front=none
hw.audioInput=no
hw.audioOutput=yes
hw.gpu.enabled=yes
hw.gpu.mode=auto
hw.sdCard=no
showDeviceFrame=no
skin.dynamic=yes
skin.name=480x854
skin.path=_no_skin
image.sysdir.1=$images\
tag.id=default
tag.display=Default
target=android-26
"@ | Set-Content "$dir\config.ini" -Encoding ascii
    $gpu = if ($SoftwareGraphics) { 'swiftshader_indirect' } else { 'host' }
    $argsList = @('-avd',$name,'-port','5560','-accel','off','-cores','1','-gpu',$gpu,
        '-no-boot-anim','-no-metrics','-no-snapshot','-verbose','-show-kernel','-feature','-Vulkan,-QuickbootFileBacked')
    $proc = Start-Process -FilePath $emu -ArgumentList $argsList -PassThru -RedirectStandardOutput "$root\.cache\emulator.log" -RedirectStandardError "$root\.cache\emulator.err"
    Write-Output "Starting $name (PID $($proc.Id))"
}
if ($StartOnly) { return }
$deadline = (Get-Date).AddMinutes(15)
do {
    Start-Sleep -Seconds 3
    if ($proc -and $proc.HasExited -and $proc.ExitCode -ne 0) { throw "Emulator exited. Check .cache/emulator.err" }
    if ((Get-Date) -gt $deadline) { throw 'Android startup timed out' }
} until ((adb devices) -match "^$serial\s+device" -and (adb -s $serial shell getprop sys.boot_completed) -eq '1')
if ((adb -s $serial emu avd name | Select-Object -First 1) -ne $name) { throw 'Port 5560 belongs to another AVD' }
adb -s $serial shell wm dismiss-keyguard
adb -s $serial install -r $apk
if ($LASTEXITCODE) { throw 'APK installation failed' }
adb -s $serial shell am start -W -n dev.local.balloons/.MainActivity


