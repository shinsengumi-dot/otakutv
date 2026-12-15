# Windows version of otakutv-restore.sh: reset the theme to the launcher's built-in look, give the screensaver back to
# Google's Backdrop (Chromecast ambient), and, with a debloat list, re-enable it and give Home back to the stock
# launcher (it runs restore.ps1 for that).
# The privacy tweaks have their own undo: tools\otakutv-privacy.ps1 -TvHost 192.168.1.50 -Undo
#
# Usage: tools\otakutv-restore.ps1 -TvHost 192.168.1.50 [debloat list]
param(
    [Parameter(Position = 0)][string]$List = '',
    [string]$TvHost = $env:TV_HOST
)
$ErrorActionPreference = 'Stop'
if (-not $TvHost) { throw 'pass -TvHost <box ip> or set $env:TV_HOST. Nothing was sent to the box.' }
$env:TV_HOST = $TvHost
$py = Join-Path $PSScriptRoot 'venv\Scripts\python.exe'
if (-not (Test-Path $py)) { throw 'run: python -m venv tools\venv; tools\venv\Scripts\python.exe -m pip install -r tools\requirements.txt' }
Write-Host '== theme'; & (Join-Path $PSScriptRoot 'theme.ps1') -TvHost $TvHost -Reset
Write-Host '== screensaver'
& $py -I (Join-Path $PSScriptRoot 'tv.py') 'pm list packages -e | grep -q com.google.android.backdrop && settings put secure screensaver_components com.google.android.backdrop/.Backdrop; settings get secure screensaver_components'
if ($List) { Write-Host '== debloat list and Home'; & (Join-Path $PSScriptRoot 'restore.ps1') -TvHost $TvHost $List }
Write-Host 'Done.'
