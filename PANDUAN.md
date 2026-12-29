# DebugKit untuk FileLite

## Struktur
app/src/main/java/com/filelite/debug/
- AppLog        log ke Logcat + file, rotasi 3 x 512 KB
- CrashGuard    penangkap crash
- Safe          graceful degradation
- SafeFiles     salin, pindah, hapus, ekstrak ZIP
- SafeUi        konfirmasi, progres bisa dibatalkan, pesan error
- DebugActivity layar debug
- LogProvider   berbagi file log
- TestReceiver  simulator crash

## Pasang
1. Kalau versi CrashGuard sebelumnya sudah dipasang, hapus dulu com/filelite/CrashGuard.java,
   CrashActivity.java, Safe.java, dan <activity .CrashActivity> di manifest.
2. Salin folder app/ ke proyek.
3. Tempel isi AndroidManifest-snippet.xml.
4. Di Application.onCreate(): com.filelite.debug.CrashGuard.install(this);
   Kalau belum punya class Application, buat App.java:

       package com.filelite;
       public class App extends android.app.Application {
           @Override public void onCreate() {
               super.onCreate();
               com.filelite.debug.CrashGuard.install(this);
           }
       }

   dan tambahkan android:name=".App" di <application>.
5. Buka layar debug, misalnya lewat tekan lama judul:
   judul.setOnLongClickListener(v -> { com.filelite.debug.DebugActivity.open(this); return true; });
6. Butuh Java 8 (compileOptions) untuk lambda.

## Contoh operasi file
    SafeUi.confirm(this, "Hapus", "Hapus permanen " + file.getName() + "?", () ->
        SafeUi.task(this, "Menghapus", cancel -> SafeFiles.delete(file, cancel)));

## Batas
- Crash native, ANR, dan proses yang dimatikan sistem tidak tertangkap.
- Hapus permanen tidak bisa di-rollback.
- Daftar activity bisa membuka layar yang butuh extra; errornya akan ditangkap CrashGuard.
- Jangan catat password atau token. Layar debug bisa dibuka siapa pun yang tahu caranya,
  jadi untuk rilis publik pertimbangkan membatasi pemicunya.
