---
description: Terapkan tema/preset Nexora. Contoh - /nexora tab material you
argument-hint: <perintah, mis. theme kosmik dark>
---
Perintah Nexora dari pengguna: `/$ARGUMENTS`

Anda memasang Nexora Theme Kit. Kit berada di folder `.nexora/` (baca .nexora/SKILL.md untuk alur lengkap).

Alur singkat:
1. Perintah slash dari pengguna (mis. `/nexora tab material you`, `/theme kosmik`, `/mori`) divalidasi dulu:
   `node .nexora/scripts/nx.js "/<perintah>"` (exit 1 = nama tidak dikenal/ambigu; jangan menebak). Daftar: `node .nexora/scripts/nx.js --list tab`.
2. Pilih target (native Compose | css | css-first | semi) dari proyek; baca .nexora/registry/manifest.json untuk berkas + langkah.
3. Pasang hanya yang ada di manifest; sesuaikan package/import; jangan ubah dependency/logika bisnis. Native: .nexora/docs/INTEGRATION_NATIVE.md.
4. Terapkan pilihan lewat NxThemeStore.run("<perintah>") (native) atau NX.run("<perintah>") / atribut data-nx-* (web).
5. Build + uji (ThemeGalleryScreen / .nexora/demo/index.html). Kit belum pernah dikompilasi pembuatnya: perbaiki error nyata dan laporkan.
Aturan: 8 tema asli jangan diubah; berkas GENERATED jangan diedit tangan (ubah tools/data_*.py lalu python3 tools/generate.py);
jangan salin kode proyek lain (Mori = GPL-3.0); glass native bukan blur sungguhan; tanpa library baru tanpa izin; hormati reduce-motion dan kontras.

Mulai dengan memvalidasi `/$ARGUMENTS` memakai CLI di atas, lalu terapkan ke proyek.
