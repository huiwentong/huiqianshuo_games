param(
    [Parameter(Mandatory)][ValidateScript({ $_ -cmatch '\A[a-z][a-z0-9]{1,29}\z' })][string]$Id,
    [string]$Base = 'main'
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
if (!(Test-Path -LiteralPath "$root/games/$Id/build.gradle.kts")) { throw "Unknown game: $Id" }
$baseCommit = git -C $root rev-parse --verify --end-of-options "$Base^{commit}"
if ($LASTEXITCODE) { throw "Invalid base: $Base" }
$fork = git -C $root merge-base $baseCommit HEAD
if ($LASTEXITCODE) { throw 'Missing common ancestor' }

# Inspect committed changes, index, working tree and untracked files separately.
$outside = ":(exclude,top)games/$Id/**"
$paths = foreach ($range in @("$fork..HEAD", '--cached', 'HEAD')) {
    git -C $root diff --no-renames --name-only $range -- . $outside
    if ($LASTEXITCODE) { throw 'Cannot inspect Git diff' }
}
$untracked = git -C $root ls-files --others --exclude-standard -- . $outside
if ($LASTEXITCODE) { throw 'Cannot inspect untracked files' }
$issues = @($paths; $untracked) | Where-Object { $_ } | Sort-Object -Unique
if ($issues) { throw ("Changes outside games/$Id/ " + ($issues -join ', ')) }
Write-Output "PASS games/$Id/"
