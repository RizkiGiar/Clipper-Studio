# Clipper Studio untuk Android (.apk)

App Android yang berdiri sendiri: Python, ffmpeg, deteksi wajah, dan yt-dlp sudah dibundel di dalam APK.
Semua proses jalan di HP, tanpa PC dan tanpa Termux.

## Pasang

1. Download `ClipperStudio-<versi>-android-arm64.apk` dari halaman **Releases** (atau dari artifact
   GitHub Actions `ClipperStudio-android-arm64-v8a`).
2. Buka file APK di HP. Kalau diminta, izinkan "Instal aplikasi tidak dikenal" untuk browser/file manager.
3. Buka **Clipper Studio**. Pertama kali buka butuh 10-30 detik untuk menyiapkan mesin.

Butuh HP Android 7+ 64-bit (arm64). Saran: RAM 6 GB ke atas.

## Pakai

- Isi API key di **Pengaturan → AI & Transkrip** (Groq untuk transkrip online, Gemini/Groq/OpenRouter untuk AI).
  Mode transkrip **Offline** belum tersedia di APK.
- Tempel link, atau **Share** video dari app YouTube/TikTok ke Clipper Studio: link-nya langsung terisi.
- Tombol **Unduh MP4** menyimpan klip ke Galeri (`Movies/ClipperStudio`).
- Selama app jalan ada notifikasi "Clipper Studio jalan" supaya render tidak dimatikan Android.
  Tap **Stop** di notifikasi untuk mematikan mesin.

## Cara build (developer)

Workflow `.github/workflows/android.yml`:

1. `scripts/android/build-natives.sh <abi>` mengompilasi ffmpeg/ffprobe (libx264, libmp3lame, libass) dan
   QuickJS (JS runtime yt-dlp) dengan NDK, lalu menaruhnya di `android/app/src/main/jniLibs/<abi>/lib*.so`.
2. Gradle + [Chaquopy](https://chaquo.com/chaquopy/) membundel Python 3.13 dan paket dari
   `android/app/requirements-android.txt` (wheel Android pydantic-core/numpy/opencv dari `pypi.flet.dev`).
   Folder `backend/`, `ui/`, font, dan model YuNet ikut sebagai assets.
3. APK x86_64 dites di emulator: app dibuka lalu self-test mesin dipanggil lewat `adb forward`.
4. Tag `v*` meng-upload APK arm64 ke GitHub Release.

Keystore `android/app/clipperstudio-release.jks` disimpan di repo (repo privat). Kalau repo dibuka publik,
pindahkan password ke secret `CLIPPERSTUDIO_KEYSTORE_PASSWORD` dan buat keystore baru.
