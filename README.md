<div align="center">
  <img src="build/icon.png" alt="Clipper Studio" width="110" height="110" />
  <h1>Clipper Studio</h1>
  <p><strong>Ubah video panjang jadi klip pendek siap upload (TikTok, Reels, YouTube Shorts) otomatis dengan AI.</strong><br/>
  Jalan lokal di Windows atau macOS, pakai API key gratis milikmu sendiri.</p>
</div>

> Clipper Studio adalah turunan (fork) dari **[Klipku](https://github.com/creative273/klipku)** karya **Ray S**, dirilis di bawah lisensi MIT.
> Terima kasih untuk pembuat aslinya. Lihat [LICENSE](LICENSE).

---

## Fitur

- **Satu link, multi-link (maks 10 video), atau file lokal** (`MP4`, `MOV`, `MKV`, `WEBM`, `AVI`).
- **AI pemilih momen + heatmap "Most Replayed" YouTube** (Gemini, Groq, OpenRouter) dengan skor Hook · Flow · Value dan judul hook.
- **Terjemahan subtitle otomatis** (Indonesia, Inggris, Melayu, Jepang, Korea) dengan highlight per kata.
- **Fokus momen AI, mode kompilasi, dan hook 5 detik di depan.**
- **Timeline editor** (tarik awal/akhir, potong jeda, zoom, framing Otomatis/Fit/Fill, area aman) dan ekspor multi-format.
- **Mode Gaming**: facecam otomatis atau crop manual dengan live preview.
- **Transkrip online (Groq Whisper) atau 100% offline (faster-whisper).**
- **3 tema UI**: Obsidian Dark, Liquid Glass, Studio Light.

| Format | Rasio | Cocok untuk |
| :--- | :---: | :--- |
| Face 9:16 | 9:16 | Podcast, talking head, wawancara |
| Gaming | 9:16 | Live stream / gameplay dengan facecam |
| Blur BG | 9:16 | Video utuh dengan latar blur |
| Square | 1:1 | Feed Instagram / Facebook / LinkedIn |
| Landscape | 16:9 | Highlight YouTube biasa |

Resolusi output 720p sampai 4K.

---

## Cara pakai

1. Install dari halaman **Releases** repo ini (atau build sendiri, lihat bawah).
2. Buka **Pengaturan → AI & Transkrip**, tempel API key gratis:
   [Groq](https://console.groq.com/keys) (transkrip + AI sekaligus), [Gemini](https://aistudio.google.com/apikey), atau [OpenRouter](https://openrouter.ai/keys).
   Mau transkrip tanpa key? Ganti mode ke **Offline** dan unduh model Whisper dari Pengaturan.
3. Di **Buat klip**, tempel link atau tarik file video, pilih format & gaya caption, lalu klik **Buat klip →**.
4. Klik **Edit** di kartu klip untuk masuk Editor Studio, lalu **Simpan & render**.

**Di HP Android?** Pasang APK dari halaman Releases: lihat [docs/android-apk.md](docs/android-apk.md).
Alternatif lewat Termux: [docs/android-termux.md](docs/android-termux.md).

Kalau YouTube minta verifikasi login, atur `cookies.txt` atau baca cookies dari browser di Pengaturan. Kalau download tiba-tiba gagal, pakai **Pengaturan → Mesin aplikasi → Update yt-dlp**.

---

## Untuk developer

- **`electron/`**: proses utama Electron + bridge IPC (`contextIsolation: true`).
- **`backend/`**: server lokal FastAPI (`127.0.0.1` + token acak per sesi), SQLite (`clipperstudio.db`), pipeline `fetch → transcribe → detect → tracking → render` dengan yt-dlp, faster-whisper, OpenCV YuNet, FFmpeg/libass.
- **`ui/`**: antarmuka vanilla HTML/CSS/JS.
- **`scripts/fetch-engine.ps1`** / **`scripts/fetch-engine.sh`** + **`.github/workflows/build.yml`**: siapkan bundle Python, FFmpeg, Deno, model YuNet, font, lalu bangun installer.

```powershell
# Windows (PowerShell)
./scripts/fetch-engine.ps1
npm ci
npm run dist
# Hasil: dist/ClipperStudio-Setup-<versi>-win-x64.exe
```

```bash
# macOS (Apple Silicon)
./scripts/make-icon.sh
./scripts/fetch-engine.sh
npm ci
npm run dist:mac:arm64
# Intel: CLIPPERSTUDIO_ARCH=x64 ./scripts/fetch-engine.sh && npm run dist:mac:x64
```

### Rilis & auto-update

App mengecek update dari GitHub Releases repo yang diatur di `backend/config.py` (`GITHUB_REPO`).
Push tag `vX.Y.Z` (sesuaikan juga `version` di `package.json` dan `VERSION` di `backend/server.py`) untuk memicu workflow build dan membuat rilis.
Catatan: kalau repo ini **private**, pengecekan update dari dalam app tidak bisa melihat rilisnya (API GitHub tanpa login). Buat repo public, atau pasang manual dari installer.

### Link "Dukung Kreator"

Isi `CREATOR` di bagian atas `ui/app.js` dengan link YouTube / Saweria milikmu. Kalau dibiarkan kosong, layar sambutan dan tombol Dukung otomatis disembunyikan.

### Docker (mode web)

```bash
docker compose up -d --build
```

Buka http://127.0.0.1:8765. API key bisa diisi lewat Pengaturan atau env `CLIPPERSTUDIO_GROQ_API_KEY`, `CLIPPERSTUDIO_GEMINI_API_KEY`, `CLIPPERSTUDIO_OPENROUTER_API_KEY`.

---

## Lisensi

MIT. Kode asli © 2026 Ray S ([Klipku](https://github.com/creative273/klipku)); modifikasi © 2026 Rizki Giar.
