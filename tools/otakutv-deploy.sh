#!/usr/bin/env bash
# OtakuTV: build the launcher (and, with --weather, the Weather add-on), install it on the box over ADB, push a theme,
# then take a screenshot to check. Uses tools/tv.py, so no adb binary is needed. Windows twin: otakutv-deploy.ps1.
#
# Usage: TV_HOST=192.168.1.50 tools/otakutv-deploy.sh <theme folder> [--weather] [--no-build]
#   <theme folder>  your theme, outside this checkout (docs/otakutv/theme-example is the starting point)
#   --weather       also build and install addons/weather
#   --no-build      install the APKs already built
# Undo: tools/otakutv-restore.sh
set -euo pipefail
export LC_ALL=C MSYS_NO_PATHCONV=1
[ -n "${TV_HOST:-}" ] || { echo "set TV_HOST=<box ip>. Nothing was sent to the box." >&2; exit 2; }
THEME="${1:?usage: otakutv-deploy.sh <theme folder> [--weather] [--no-build]}"
shift
WEATHER=0; BUILD=1
for a in "$@"; do
  case "$a" in --weather) WEATHER=1 ;; --no-build) BUILD=0 ;; *) echo "unknown option: $a" >&2; exit 2 ;; esac
done
[ -f "$THEME/config.json" ] || { echo "no config.json in $THEME. Nothing was sent to the box." >&2; exit 2; }
cd "$(dirname "$0")/.."
PY=tools/venv/bin/python
[ -x "$PY" ] || PY=tools/venv/Scripts/python.exe
[ -x "$PY" ] || { echo "run: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt" >&2; exit 2; }
GRADLEW=./gradlew
if [ "${OS:-}" = "Windows_NT" ]; then GRADLEW=./gradlew.bat; fi

install_apk() {   # $1 = local APK
  "$PY" -I tools/b64push.py "$1" /data/local/tmp/otakutv.apk | tail -1
  "$PY" -I tools/tv.py "pm install -r /data/local/tmp/otakutv.apk; rm -f /data/local/tmp/otakutv.apk"
}

"$PY" -I tools/tv.py --probe | grep -E "model|release" || { echo "the box does not answer on $TV_HOST" >&2; exit 1; }
if [ "$BUILD" = 1 ]; then
  (cd launcher && $GRADLEW --no-daemon assembleRelease -q --console=plain)
  if [ "$WEATHER" = 1 ]; then (cd addons/weather && $GRADLEW --no-daemon assembleRelease -q --console=plain); fi
fi
echo "== launcher"; install_apk launcher/app/build/outputs/apk/release/app-release.apk
if [ "$WEATHER" = 1 ]; then echo "== weather add-on"; install_apk addons/weather/app/build/outputs/apk/release/app-release.apk; fi
echo "== theme"; tools/theme.sh "$THEME"
mkdir -p shots
"$PY" -I tools/tv.py --screenshot shots/otakutv-deploy.png HOME --wait 3
"$PY" -I tools/tv.py "dumpsys package com.gathin.tvhome | grep -m1 versionName"
echo "Done. Check shots/otakutv-deploy.png; undo with tools/otakutv-restore.sh"
