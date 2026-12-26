$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\env.ps1"
$zip = "$root\.cache\x86-26_r01.zip"
$dest = "$root\.cache\sdk\system-images\android-26\default"
New-Item -ItemType Directory -Force $dest | Out-Null
if (Test-Path "$dest\x86\system.img") { return }
# From Google's Android SDK sys-img/android/sys-img2-1.xml, API 26 revision 1.
if (!(Test-Path $zip) -or (Get-Item $zip).Length -lt 350195807) {
    curl.exe -fLsS --retry 3 --connect-timeout 20 --speed-limit 4096 --speed-time 45 -C - https://dl.google.com/android/repository/sys-img/android/x86-26_r01.zip -o $zip
    if ($LASTEXITCODE) { throw 'Image download incomplete' }
}
if ((Get-FileHash $zip -Algorithm SHA1).Hash -ne 'e613d6e0da668e30daf547f3c6627a6352846f90') { throw 'SDK image checksum mismatch' }
tar.exe -xf $zip -C $dest
if ($LASTEXITCODE) { throw 'SDK image extraction failed' }
