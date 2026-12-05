#!/data/data/com.termux/files/usr/bin/bash
# Pasang Clipper Studio di HP Android lewat Termux (semua proses jalan di HP).
#
# Pakai:   bash scripts/termux-install.sh
# Setelah selesai, ketik:  clipper
#
# Bisa dijalankan ulang kapan saja (mis. setelah update kode): yang sudah terpasang dilewati.
set -euo pipefail

if [ -z "${PREFIX:-}" ] || [ ! -d "$PREFIX" ] || ! command -v pkg >/dev/null 2>&1; then
  echo "Script ini khusus Termux di Android. Install Termux dari F-Droid / GitHub (bukan Play Store)." >&2
  exit 1
fi

APP="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENGINE="$HOME/.clipperstudio-engine"
DATA="$HOME/.clipperstudio"
step() { printf '\n\033[1;33m[%s] %s\033[0m\n' "$1" "$2"; }

step 1/6 "Paket sistem (python, ffmpeg, opencv, deno)… bisa 5-15 menit"
yes | pkg update -y || true
pkg install -y x11-repo  # opencv-python ada di repo x11
# paket Python yang butuh kompilasi diambil versi jadi dari Termux biar cepat
pkg install -y python python-pip python-numpy opencv-python python-cryptography python-brotli \
  python-pycryptodomex ffmpeg deno rust binutils clang make pkg-config ttf-dejavu fontconfig curl

step 2/6 "Library Python… (pydantic-core dikompilasi, sabar ya bisa 10-20 menit sekali aja)"
# maturin (build pydantic-core) wajib tahu level API Android.
export ANDROID_API_LEVEL="${ANDROID_API_LEVEL:-$(getprop ro.build.version.sdk 2>/dev/null || echo 24)}"
export CARGO_BUILD_JOBS="${CARGO_BUILD_JOBS:-2}"  # biar HP gak kepanasan / kehabisan RAM
# numpy & opencv dari pkg; sisanya dari PyPI. faster-whisper (transkrip offline) tidak dipasang:
# di HP pakai transkrip Online (Groq, gratis).
python -m pip install --upgrade \
  "fastapi==0.115.6" "uvicorn==0.34.0" "httpx==0.28.1" "keyring==25.5.0" "yt-dlp[default]"

step 3/6 "Mesin: ffmpeg, deno, model deteksi wajah, font"
mkdir -p "$ENGINE/bin" "$ENGINE/models" "$ENGINE/fonts" "$DATA"
for b in ffmpeg ffprobe deno; do ln -sf "$PREFIX/bin/$b" "$ENGINE/bin/$b"; done
YUNET="$ENGINE/models/face_detection_yunet_2023mar.onnx"
if [ ! -s "$YUNET" ] || [ "$(wc -c < "$YUNET")" -lt 100000 ]; then
  curl -fL --retry 3 -o "$YUNET" \
    https://media.githubusercontent.com/media/opencv/opencv_zoo/main/models/face_detection_yunet/face_detection_yunet_2023mar.onnx
fi
cp -f "$APP"/ui/fonts/*.ttf "$ENGINE/fonts/" 2>/dev/null || true
for font in poppins/Poppins-ExtraBold.ttf anton/Anton-Regular.ttf bebasneue/BebasNeue-Regular.ttf archivoblack/ArchivoBlack-Regular.ttf; do
  [ -s "$ENGINE/fonts/${font##*/}" ] || curl -fsSL --retry 3 -o "$ENGINE/fonts/${font##*/}" \
    "https://raw.githubusercontent.com/google/fonts/main/ofl/$font"
done

step 4/6 "Akses penyimpanan (biar klip masuk ke Galeri > Movies)"
if [ ! -d "$HOME/storage/movies" ]; then
  echo "Kalau muncul pop-up izin, tap IZINKAN / ALLOW."
  termux-setup-storage || true
  sleep 4
fi

step 5/6 "Perintah 'clipper'"
cat > "$PREFIX/bin/clipper" <<EOF
#!$PREFIX/bin/bash
# Jalankan Clipper Studio di HP lalu buka di browser. Ctrl+C (Volume Bawah + C) untuk berhenti.
APP="$APP"
PORT="\${CLIPPERSTUDIO_PORT:-8765}"
export CLIPPERSTUDIO_ENGINE="$ENGINE"
export CLIPPERSTUDIO_DATA="$DATA"
export CLIPPERSTUDIO_KEYS_FILE="$DATA/keys.json"
if [ -d "\$HOME/storage/movies" ]; then
  export CLIPPERSTUDIO_OUTPUT="\$HOME/storage/movies/ClipperStudio"
else
  export CLIPPERSTUDIO_OUTPUT="$DATA/output"
fi
mkdir -p "\$CLIPPERSTUDIO_OUTPUT"
command -v termux-wake-lock >/dev/null && termux-wake-lock  # proses tetap jalan walau layar mati
URL="http://127.0.0.1:\$PORT/"
(
  for _ in \$(seq 1 60); do
    sleep 1
    if curl -fs -o /dev/null "\$URL"; then termux-open-url "\$URL"; break; fi
  done
) &
echo "Clipper Studio jalan di \$URL  (biarin Termux kebuka, tekan Ctrl+C buat berhenti)"
echo "Klip tersimpan di: \$CLIPPERSTUDIO_OUTPUT"
cd "\$APP/backend"
trap 'command -v termux-wake-unlock >/dev/null && termux-wake-unlock' EXIT
python -m uvicorn web:app --host 127.0.0.1 --port "\$PORT" --no-access-log
EOF
chmod 755 "$PREFIX/bin/clipper"

step 6/6 "Cek mesin"
cd "$APP/backend"
CLIPPERSTUDIO_ENGINE="$ENGINE" CLIPPERSTUDIO_DATA="$DATA" CLIPPERSTUDIO_KEYS_FILE="$DATA/keys.json" \
  CLIPPERSTUDIO_OUTPUT="$DATA/selftest-out" python - <<'PY' || true
import sys
sys.argv = ["x"]
from fastapi.testclient import TestClient
import web
with TestClient(web.app, base_url="http://127.0.0.1") as c:
    tok = c.get("/web-info").json()["token"]
    r = c.post("/api/selftest", headers={"X-ClipperStudio-Token": tok}).json()
for x in r["results"]:
    print(("OK  " if x["ok"] else "GAGAL"), x["test"], "|", x["detail"])
PY

printf '\n\033[1;32mBeres! Ketik  clipper  lalu Enter buat mulai.\033[0m\n'
echo "Tips: di Pengaturan pilih Mode Transkrip 'Online' dan isi key Groq + Gemini (gratis)."
