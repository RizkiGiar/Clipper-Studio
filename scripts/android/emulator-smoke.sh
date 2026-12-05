#!/usr/bin/env bash
# Pasang APK x86_64 di emulator, buka app, lalu jalankan self-test mesin lewat http://127.0.0.1:8765.
set -uo pipefail
DIST="${1:-dist}"
APK="$(ls "$DIST"/*.apk | head -1)"
PKG=id.clipperstudio.app
fail() {
  echo "GAGAL: $*"
  adb logcat -d > emulator-logcat.txt 2>&1
  echo "----- logcat (app/python) -----"
  grep -iE "python|chaquo|ClipperStudio|clipperstudio|AndroidRuntime|FATAL|Traceback|linker|avc:" emulator-logcat.txt | tail -250
  exit 1
}

adb install -r -g "$APK" || fail "install APK"
adb shell am start -n "$PKG/.MainActivity" || fail "buka app"
adb forward tcp:8765 tcp:8765

ok=""
for i in $(seq 1 120); do
  if curl -fs -o /tmp/info.json http://127.0.0.1:8765/web-info; then ok=1; break; fi
  sleep 2
done
[ -n "$ok" ] || fail "mesin tidak merespons dalam 4 menit"
echo "Mesin hidup setelah ~$((i * 2)) detik"

TOKEN=$(python3 -c "import json;print(json.load(open('/tmp/info.json'))['token'])")
curl -fs -H "X-ClipperStudio-Token: $TOKEN" http://127.0.0.1:8765/api/health | tee emulator-health.txt; echo
curl -fs -m 600 -X POST -H "X-ClipperStudio-Token: $TOKEN" http://127.0.0.1:8765/api/selftest > emulator-selftest.txt \
  || fail "selftest tidak bisa dipanggil"
curl -fs -o /dev/null http://127.0.0.1:8765/ || fail "UI tidak tersaji"
adb exec-out screencap -p > emulator-screen.png || true
adb logcat -d > emulator-logcat.txt 2>&1
python3 - <<'PY'
import json, sys
r = json.load(open("emulator-selftest.txt"))
bad = 0
for x in r["results"]:
    print(("OK  " if x["ok"] else "GAGAL"), x["test"], "|", x["detail"])
    bad += not x["ok"]
sys.exit(1 if bad else 0)
PY
