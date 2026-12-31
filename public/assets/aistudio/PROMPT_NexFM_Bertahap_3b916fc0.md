# Prompt Bertahap NexFM (GZ Manager)

Kirim SATU tahap per pesan. Lampirkan kode yang disebut. Lanjut hanya setelah build berhasil.

## Pembuka (tempel di atas setiap tahap)
NexFM adalah file manager Android Jetpack Compose dual-pane. Sudah ada NexoraTheme (t.palette.surface, t.palette.text, t.accent, t.onAccent, t.palette.muted, t.error, t.onError, t.scrim), SharedPreferences (tiap fitur utama punya Switch ON/OFF di Pengaturan), TaskQueueManager, dan Skin Loader ZIP.
Aturan: pakai nama kelas/fungsi dari kode yang saya lampirkan, jangan mengarang. Jika ada file yang kurang, minta dulu. Tulis lengkap file yang berubah, tanpa placeholder. Kerjakan hanya tahap ini lalu tunggu hasil build saya.

## Tahap 1: Tombol Tukar Panel / Pencarian
Lampirkan: file toolbar.
Tap selalu Tukar Panel. Tahan lama = Pencarian (combinedClickable + haptic). Animasi ikon tidak boleh mengganggu gesture. Beri onClickLabel dan onLongClickLabel.

## Tahap 2: Ikon SVG skin
Lampirkan: SkinLoader, item daftar file, toolbar, build.gradle.
Buat SkinIconProvider: SVG dari filesDir/skins/<skin_id>/icons/ (ic_folder, ic_folder_open, ic_file_zip, ic_file_doc, ic_file_code, ic_file_image, ic_file_apk) lewat Coil + coil-svg tanpa tint. APK pakai ikon PackageManager dulu. Fallback Icons.Default.

## Tahap 3: Pasang skin dari Buka/Bagikan
Lampirkan: AndroidManifest.xml, MainActivity, SkinLoader, ThemeScreen, SafeZip.kt.
activity-alias .ApplySkinAlias ke .MainActivity (VIEW dan SEND; zip, x-zip-compressed, octet-stream). MainActivity launchMode singleTop, handleIncomingSkinIntent di onCreate dan onNewIntent, jangan diproses ulang saat rotasi. Valid jika ada skin_manifest.json. Ekstrak pakai SafeZip, validasi skin_id dengan SafeZip.isSafeId. Switch "Terapkan skin otomatis" default false; jika mati tampilkan dialog (Terapkan / Buka sebagai Arsip). ZIP biasa dibuka sebagai folder virtual.

## Tahap 4: Operasi file
Lampirkan: EngineCore.kt, FileOpsEngine.kt, TaskQueueManager, pemanggil copy/move/delete.
Sambungkan engine ke TaskQueueManager (%, MB/s, ETA, Batal), dialog konflik (Lewati / Timpa / Simpan keduanya), tampilkan daftar gagal.

## Tahap 5: Editor teks dan Hex
Lampirkan: LargeTextEngine.kt, HexStreamEngine.kt, layar editor.
UI LazyColumn memuat jendela baris/byte yang terlihat. Baris truncated hanya baca. Highlight hanya baris terlihat. Konfirmasi simpan, lalu buka ulang engine.

## Tahap 6: Pencarian dan arsip
Lampirkan: SearchEngine.kt, ArchiveEngine, ArchiveCreator.
Hasil pencarian tampil bertahap dan bisa dibatalkan. Pertahankan MultiVolumeSeekableChannel; semua kompres/ekstrak/tes streaming, dengan cek path traversal.

## Tahap 7: Tujuan tambahan dan notifikasi gagal
Pakai pembuka di atas. Lampirkan folder dest/ dan ikuti isi berikut.


Tambahkan fitur berikut ke NexFM. JANGAN mengubah atau menghapus menu, tombol, dan perilaku bawaan.

1. Dialog Ekstrak, Salin, Pindah, Buat arsip: tombol tambahan "Ke panel ini" (tujuan = folder panel sumber). Perilaku lama (panel sebelah) tetap.
2. Tombol tambahan "Pilih tujuan…" membuka DestinationPicker(thisPane, otherPane, t.palette.surface, t.palette.text, t.accent, ...).
3. Di akhir tiap operasi, jika ada yang gagal atau muncul exception, panggil OpNotifier.failure(context, OpReport(...)). Jika hasilnya false, tampilkan dialog berisi report.detail(). Pembatalan oleh pengguna bukan kegagalan.
4. AndroidManifest: <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />, dan minta izinnya saat runtime di Android 13+.
5. Switch di Pengaturan (SharedPreferences): "Pilihan tujuan tambahan" dan "Notifikasi operasi gagal".
6. Salin ke panel yang sama tidak boleh menimpa sumber: simpan sebagai "nama (1)".

Lampirkan juga file dialog dan TaskQueueManager kamu.
