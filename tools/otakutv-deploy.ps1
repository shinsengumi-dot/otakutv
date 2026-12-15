# Windows version of otakutv-deploy.sh: build the launcher (and, with -Weather, the Weather add-on), install it on the
# box over ADB through tools\tv.py, push a theme, then take a screenshot to check. Undo: tools\otakutv-restore.ps1.
#
# Usage: tools\otakutv-deploy.ps1 -TvHost 192.168.1.50 <theme folder> [-Weather] [-NoBuild]
param(
    [Parameter(Mandatory = $true, Position = 0)][string]$Theme,
    [string]$TvHost = $env:TV_HOST,
    [switch]$Weather,
    [switch]$NoBuild
)
$ErrorActionPreference = 'Stop'
if (-not $TvHost) { throw 'pass -TvHost <box ip> or set $env:TV_HOST. Nothing was sent to the box.' }
if (-not (Test-Path -LiteralPath (Join-Path $Theme 'config.json'))) { throw "no config.json in $Theme. Nothing was sent to the box." }
$env:TV_HOST = $TvHost
$repo = Split-Path $PSScriptRoot -Parent
$py = Join-Path $PSScriptRoot 'venv\Scripts\python.exe'
if (-not (Test-Path $py)) { throw 'run: python -m venv tools\venv; tools\venv\Scripts\python.exe -m pip install -r tools\requirements.txt' }
$tv = Join-Path $PSScriptRoot 'tv.py'

function Install-Apk([string]$apk) {
    & $py -I (Join-Path $PSScriptRoot 'b64push.py') $apk /data/local/tmp/otakutv.apk | Select-Object -Last 1
    & $py -I $tv 'pm install -r /data/local/tmp/otakutv.apk; rm -f /data/local/tmp/otakutv.apk'
}

& $py -I $tv --probe | Select-String 'model|release'
if (-not $NoBuild) {
    Push-Location (Join-Path $repo 'launcher'); & .\gradlew.bat --no-daemon assembleRelease -q --console=plain; Pop-Location
    if ($Weather) { Push-Location (Join-Path $repo 'addons\weather'); & .\gradlew.bat --no-daemon assembleRelease -q --console=plain; Pop-Location }
}
Write-Host '== launcher'; Install-Apk (Join-Path $repo 'launcher\app\build\outputs\apk\release\app-release.apk')
if ($Weather) { Write-Host '== weather add-on'; Install-Apk (Join-Path $repo 'addons\weather\app\build\outputs\apk\release\app-release.apk') }
Write-Host '== theme'; & (Join-Path $PSScriptRoot 'theme.ps1') -TvHost $TvHost $Theme
$shots = Join-Path $repo 'shots'; New-Item -ItemType Directory -Force $shots | Out-Null
& $py -I $tv --screenshot (Join-Path $shots 'otakutv-deploy.png') HOME --wait 3
& $py -I $tv 'dumpsys package com.gathin.tvhome | grep -m1 versionName'
Write-Host 'Done. Check shots\otakutv-deploy.png; undo with tools\otakutv-restore.ps1'
