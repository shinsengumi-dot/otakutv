#!/usr/bin/env bash
# OtakuTV: undo what otakutv-deploy.sh and the OtakuTV extras changed on the box. Resets the theme to the launcher's
# built-in look, gives the screensaver back to Google's Backdrop (Chromecast ambient), and, with a debloat list,
# re-enables it and gives Home back to the stock launcher through tools/restore.sh. Windows twin: otakutv-restore.ps1.
#
# Usage: TV_HOST=192.168.1.50 tools/otakutv-restore.sh [debloat list]
#   e.g.  tools/otakutv-restore.sh docs/otakutv/xiaomi-mi-box-3-debloat.txt
# The privacy tweaks have their own undo (PowerShell): otakutv-privacy.ps1 with -Undo.
set -euo pipefail
export LC_ALL=C MSYS_NO_PATHCONV=1
[ -n "${TV_HOST:-}" ] || { echo "set TV_HOST=<box ip>. Nothing was sent to the box." >&2; exit 2; }
LIST="${1:-}"
if [ -n "$LIST" ]; then
  LIST="$(cd "$(dirname "$LIST")" && { pwd -W 2>/dev/null || pwd; })/$(basename "$LIST")"
fi
cd "$(dirname "$0")/.."
PY=tools/venv/bin/python
[ -x "$PY" ] || PY=tools/venv/Scripts/python.exe
[ -x "$PY" ] || { echo "run: python3 -m venv tools/venv && tools/venv/bin/pip install -r tools/requirements.txt" >&2; exit 2; }
echo "== theme"; tools/theme.sh --reset
echo "== screensaver"
"$PY" -I tools/tv.py "pm list packages -e | grep -q com.google.android.backdrop && settings put secure screensaver_components com.google.android.backdrop/.Backdrop; settings get secure screensaver_components"
if [ -n "$LIST" ]; then echo "== debloat list and Home"; tools/restore.sh "$LIST"; fi
echo "Done."
