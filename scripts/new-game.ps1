[CmdletBinding(SupportsShouldProcess)]
param(
    [Parameter(Mandatory)][ValidateScript({ $_ -cmatch '\A[a-z][a-z0-9]{1,29}\z' })][string]$Id,
    [Parameter(Mandatory)][string]$Name
)
$ErrorActionPreference = 'Stop'
$Name = $Name.Trim()
if (!$Name -or $Name.Length -gt 32 -or $Name -match '[\p{C}]') { throw 'Invalid game name' }
if ($Id -match '^(con|prn|aux|nul|com[1-9]|lpt[1-9])$') { throw 'Reserved Windows name' }
$root = Split-Path $PSScriptRoot -Parent
$template = Join-Path $root 'templates/game-template'
$target = Join-Path $root "games/$Id"
if (Test-Path -LiteralPath $target) { throw "Game already exists: $Id" }
$utf8 = [Text.UTF8Encoding]::new($false)
$before = @{}
$after = @{}
function Add-Registration([string]$Path, [string]$Anchor, [string]$Line) {
    $file = Join-Path $root $Path
    $content = [IO.File]::ReadAllText($file)
    if ($content.Contains($Line.Trim()) -or $content.IndexOf($Anchor) -lt 0 -or
        $content.IndexOf($Anchor) -ne $content.LastIndexOf($Anchor)) {
        throw "Duplicate registration or invalid anchor in $Path"
    }
    $newline = if ($content.Contains("`r`n")) { "`r`n" } else { "`n" }
    $before[$file] = $content
    $after[$file] = $content.Replace($Anchor, $Line + $newline + $Anchor)
}
Add-Registration 'settings.gradle.kts' '// game-module-anchor' "include("":games:$Id"")"
Add-Registration 'app/build.gradle.kts' '    // game-dependency-anchor' "    implementation(project("":games:$Id""))"
Add-Registration 'app/src/main/java/dev/local/balloons/registry/GameRegistry.kt' '        // game-entry-anchor' "        dev.local.games.g$Id.Entry,"

$files = Get-ChildItem -LiteralPath $template -Filter '*.tpl' -File -Recurse
if (!$files) { throw 'Missing game template' }
if (!$PSCmdlet.ShouldProcess($target, 'Generate and register a hidden game module')) { return }
$created = $false
$changed = @()
try {
    New-Item -ItemType Directory -Path $target | Out-Null
    $created = $true
    foreach ($file in $files) {
        $relative = $file.FullName.Substring($template.Length + 1) -replace '\.tpl$', ''
        $dest = Join-Path $target $relative.Replace('__ID__', $Id)
        [IO.Directory]::CreateDirectory((Split-Path $dest -Parent)) | Out-Null
        $title = $Name
        if ($dest.EndsWith('.kt')) { $title = $Name.Replace('\','\\').Replace('"','\"').Replace('$','\$') }
        $body = [IO.File]::ReadAllText($file.FullName).Replace('__ID__',$Id).Replace('__NAME__',$title)
        [IO.File]::WriteAllText($dest, $body, $utf8)
    }
    foreach ($file in $after.Keys) {
        $changed += $file
        [IO.File]::WriteAllText($file, $after[$file], $utf8)
    }
} catch {
    foreach ($file in $changed) { [IO.File]::WriteAllText($file, $before[$file], $utf8) }
    if ($created -and (Resolve-Path -LiteralPath $target).Path -eq [IO.Path]::GetFullPath("$root\games\$Id")) {
        Remove-Item -LiteralPath $target -Recurse -Force
    }
    throw
}
Write-Output "Registered :games:$Id (hidden). Enable Entry.enabled in the game worktree."
