# Clipper Studio di HP Android (Termux)

Semua proses (download, transkrip, AI, render) jalan langsung di HP. Tidak butuh PC.
Tampilannya dibuka di browser HP, dengan menu di bawah layar.

## Yang perlu disiapkan

- HP Android 7+ 64-bit (arm64), RAM minimal 4 GB, ruang kosong ±3 GB.
- **Termux dari F-Droid atau GitHub** (<https://f-droid.org/packages/com.termux/>).
  Versi Play Store sudah lama dan paketnya sering gagal.
- API key gratis: **Groq** (transkrip online) + **Gemini** atau Groq (AI pemilih momen).
  Di HP pakai **Mode Transkrip: Online**. Transkrip offline (Whisper lokal) tidak dipasang di Termux.

## Pasang (sekali aja)

1. Download `clipper-studio-termux.zip` ke HP (masuk ke folder **Download**).
2. Buka Termux, ketik baris per baris:

   ```bash
   termux-setup-storage
   pkg install -y unzip
   unzip -o ~/storage/downloads/clipper-studio-termux.zip -d ~/clipper-studio
   bash ~/clipper-studio/scripts/termux-install.sh
   ```

   Kalau muncul pop-up izin penyimpanan, tap **Izinkan**. Kalau ditanya `[Y/n]`, tekan Enter.
   Install pertama butuh 20-40 menit (bagian `pydantic-core` dikompilasi di HP). Colok charger ya.

3. Di akhir muncul hasil cek mesin. Semua baris harus `OK`.

## Pakai

```bash
clipper
```

Browser kebuka sendiri ke `http://127.0.0.1:8765`. Biarkan Termux tetap jalan di belakang
(ada notifikasi Termux). Buat berhenti: buka Termux, tekan **Ctrl+C**.

- Isi API key di **Pengaturan → AI & Transkrip**. Key disimpan di HP (`~/.clipperstudio/keys.json`),
  jadi tidak perlu isi ulang.
- Klip jadi tersimpan di **Movies/ClipperStudio** (kelihatan di Galeri), dan bisa diunduh dari tombol **Unduh MP4**.
- Upload video dari HP: tap **Pilih file** di Buat klip.

## Update

Download zip versi baru, lalu ulangi langkah `unzip` dan `bash ... termux-install.sh`
(yang sudah terpasang dilewati, jadi cepat).

## Kalau ada masalah

| Masalah | Solusi |
| --- | --- |
| `pydantic-core` gagal compile | Jalankan ulang script. Kalau masih gagal, `pkg upgrade` dulu lalu ulangi. |
| Proses berhenti saat layar mati | Pengaturan HP → Aplikasi → Termux → Baterai → **Tidak dibatasi**. |
| Render lama / HP panas | Pakai resolusi **720p**, durasi pendek, jumlah klip lebih sedikit. |
| YouTube minta login | Pengaturan → YouTube → upload `cookies.txt`. |
| Browser bilang tidak bisa terhubung | Termux sudah ditutup. Buka Termux, ketik `clipper` lagi. |
