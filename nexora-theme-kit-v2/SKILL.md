---
name: nexora-theme-kit
description: Memasang dan menerapkan tema Nexora (39 tema termasuk kosmik/galaxy, cute, Nyi Roro Kidul, Nyi Blorong, buah, transparan, Mori), preset surface/tab/sudut/latar/loader/animasi, dan foto latar ke proyek Android Compose, CSS, CSS-first, atau hybrid. Gunakan saat pengguna mengetik perintah slash bertema seperti "/nexora tab material you", "/theme kosmik", "/3d tab", "/loader ig ring", "/bg photo", "/install native", atau meminta ganti tampilan/tema/loading/tab bar aplikasi.
---

# Nexora Theme Kit (skill)

Folder skill ini = seluruh kit (README.md, registry/, css/, js/, src/ui/, lottie/, scripts/). Semua jalur di bawah relatif terhadap folder ini.

## Alur kerja

1. **Terjemahkan permintaan jadi perintah slash.** Pengguna boleh menulis `/nexora <perintah>`, atau langsung `/<perintah>`.
   Contoh: `/material tab you`, `/theme kosmik dark`, `/galaxy-night`, `/mori`, `/accent #ff4081`.
   Bahasa biasa ("ganti tab jadi gaya material you") juga dipetakan ke perintah yang setara.
2. **Validasi dengan CLI** (jangan menebak nama preset):
   `node scripts/nx.js "/theme kosmik /tab material you"`
   - Keluaran: hasil per perintah, atribut CSS, dan ekspor native. Exit code 1 + pesan "GAGAL" bila nama tidak dikenal/ambigu.
   - `node scripts/nx.js --list tab` melihat pilihan; `--json` untuk keluaran mesin; `--reset` menghapus state.
   - Tanpa Node: baca `registry/registry.json` (id + alias) dan `docs/SLASH_COMMANDS.md`, cocokkan manual.
3. **Tentukan target** dari proyek pengguna: Android Compose → `native`; situs/WebView → `css` atau `css-first`; campuran → `semi`.
   Jika tak jelas, tanya satu kali. Baca `registry/manifest.json` (atau `node scripts/nx.js "/install native"`) untuk daftar berkas dan langkah target itu.
4. **Pasang** hanya yang ada di manifest. Sesuaikan `package`/import. Jangan ubah versi dependency, logika bisnis, database, atau API.
   Native: ikuti `docs/INTEGRATION_NATIVE.md` (NxThemeStore, NexoraTheme, NexoraBackground, lottie ke assets).
5. **Terapkan pilihan** pengguna: native lewat `store.run("<perintah>")`; web lewat `NX.run("<perintah>")` atau atribut `data-nx-*` hasil CLI.
   Foto latar: `/bg photo` memakai Photo Picker (native) / input file (web); jangan meminta izin storage.
6. **Verifikasi**: build/jalankan proyek; buka `ThemeGalleryScreen` (native) atau `demo/index.html` (web). Kit ini belum pernah dikompilasi
   oleh pembuatnya, jadi perbaiki error kompilasi nyata seperlunya dan laporkan apa yang diubah.
7. **Laporan akhir**: berkas ditambah/diubah, perintah slash yang diterapkan, hasil build, dan yang belum bisa diuji.

## Aturan

- 8 tema asli (liquid, photos, material3, aurora, sakura, midnight, forest, sunset) bernilai persis seperti `src/ui/theme/Themes.kt`. Jangan mengubahnya.
- Berkas bertanda GENERATED jangan diedit tangan: ubah `tools/data_*.py` lalu `python3 tools/generate.py`.
- Jangan salin kode dari proyek lain (mis. Mori, GPL-3.0). Hanya nilai desain yang sudah ada di kit.
- Glass native sengaja bukan blur sungguhan (performa). Jangan menambah library (Lottie, Coil) tanpa izin pengguna.
- Hormati motion Off / reduce-motion, kontras teks, dan font besar. Nama merek pada loader hanya gaya, bukan afiliasi.
- Perintah ambigu atau tak dikenal: tampilkan pesan parser kepada pengguna, jangan memilihkan diam-diam.

## Rujukan cepat

| Perlu | Buka |
|---|---|
| semua perintah & aturan baca | `docs/SLASH_COMMANDS.md` |
| semua tema/preset | `docs/CATALOG.md`, `registry/registry.json` |
| pasang native / hybrid | `docs/INTEGRATION_NATIVE.md` |
| animasi mirip Lottie | `docs/NXMOTION_FORMAT.md` |
| tambah tema/preset sendiri | `README.md` bagian "Menambah tema sendiri" |
| tema Mori & lisensi | `docs/MORI_IMPORT.md`, `NOTICE.md` |
