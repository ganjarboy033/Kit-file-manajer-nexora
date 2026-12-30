package com.filelite.debug;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.View;
import android.widget.*;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class DebugActivity extends Activity {
    private int bgColor;
    private int cardColor;
    private int accentColor;
    private int textColor;
    private int mutedColor;
    private int btnBgColor;
    private int strokeColor;
    private int onAccentColor;

    private LinearLayout body;
    private char level = 'D';

    public static void open(Context c) {
        c.startActivity(new Intent(c, DebugActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private boolean isDarkTheme() {
        String mode = getSharedPreferences("nexora_theme_v2", MODE_PRIVATE).getString("dark", "SYSTEM");
        if ("DARK".equals(mode)) return true;
        if ("LIGHT".equals(mode)) return false;
        int uiMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return uiMode == Configuration.UI_MODE_NIGHT_YES;
    }

    private void loadThemeColors() {
        boolean dark = isDarkTheme();
        bgColor = dark ? Color.parseColor("#0D1118") : Color.parseColor("#CFD6E2");
        cardColor = dark ? Color.parseColor("#EB1A2130") : Color.parseColor("#F5F4F7FC");
        accentColor = dark ? Color.parseColor("#8FA3F6") : Color.parseColor("#4F6BED");
        textColor = dark ? Color.parseColor("#EEF2FB") : Color.parseColor("#141A26");
        mutedColor = dark ? Color.parseColor("#9AA6BF") : Color.parseColor("#566178");
        btnBgColor = dark ? Color.parseColor("#232C3F") : Color.parseColor("#E3E9F3");
        strokeColor = dark ? Color.parseColor("#33FFFFFF") : Color.parseColor("#26141A26");
        SharedPreferences sp = getSharedPreferences("nexora_theme_v2", MODE_PRIVATE);
        if (sp.contains("accent")) {
            long custom = sp.getLong("accent", 0x4F6BEDL) & 0xFFFFFFL;
            accentColor = (int) (0xFF000000L | custom);
        }
        double lum = (0.299 * Color.red(accentColor) + 0.587 * Color.green(accentColor) + 0.114 * Color.blue(accentColor)) / 255.0;
        onAccentColor = lum > 0.55 ? Color.parseColor("#101018") : Color.WHITE;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        loadThemeColors();
        AppLog.init(this);
        setTitle("GZ Manager Debug Panel");

        LinearLayout root = column();
        root.setBackgroundColor(bgColor);
        root.setFitsSystemWindows(true);
        root.setPadding(24, 18, 24, 18);

        TextView header = new TextView(this);
        header.setText("GZ Manager Debug Panel");
        header.setTextColor(textColor);
        header.setTextSize(18);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setPadding(4, 4, 4, 12);
        root.addView(header);

        LinearLayout quick = new LinearLayout(this);
        quick.setOrientation(LinearLayout.HORIZONTAL);
        styledButton(quick, "Export Log ke ZIP", true, this::exportLogToZip);
        styledButton(quick, "Copy Log", false, () -> copy(AppLog.read(level)));
        styledButton(quick, "Restart App", false, () ->
                SafeUi.confirm(this, "Restart App", "Tutup paksa lalu buka ulang GZ Manager?", this::restart));
        HorizontalScrollView quickBar = new HorizontalScrollView(this);
        quickBar.setHorizontalScrollBarEnabled(false);
        quickBar.addView(quick);
        root.addView(quickBar);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setPadding(0, 10, 0, 10);
        styledButton(tabs, "Log", false, this::showLog);
        styledButton(tabs, "Info", false, this::showInfo);
        styledButton(tabs, "Launch Manifest Activities", false, this::showActivities);
        styledButton(tabs, "Storage", false, this::showStorage);
        styledButton(tabs, "Tes", false, this::showTests);
        HorizontalScrollView bar = new HorizontalScrollView(this);
        bar.setHorizontalScrollBarEnabled(false);
        bar.addView(tabs);
        root.addView(bar);

        body = column();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(roundBox(cardColor, 28));
        scroll.setPadding(18, 18, 18, 18);
        scroll.addView(body);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(scroll, lp);
        setContentView(root);

        String crash = getIntent().getStringExtra("crash");
        if (crash == null) {
            showLog();
        } else {
            body.removeAllViews();
            text("Aplikasi mengalami error. Detail lengkap ada di tab Log.");
            styledButton(body, "Salin error", true, () -> copy(crash));
            text(crash);
        }
    }

    // ---------- Export Log ke ZIP (Download/) ----------
    private void exportLogToZip() {
        SafeUi.task(this, "Mengompres log ke ZIP…", cancel -> {
            String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
            String fileName = "gzmanager_debug_" + stamp + ".zip";
            String infoText = info();
            String savedPath = writeZipToDownloads(fileName, infoText);
            runOnUiThread(() -> {
                toast("Tersimpan: " + savedPath);
                SafeUi.message(this, "Export ZIP Berhasil", "File log berhasil disimpan ke:\n" + savedPath);
            });
        });
    }

    private String writeZipToDownloads(String fileName, String deviceInfo) throws IOException {
        File[] logFiles = AppLog.getLogFiles();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            zos.putNextEntry(new ZipEntry("device-info.txt"));
            zos.write(deviceInfo.getBytes("UTF-8"));
            zos.closeEntry();

            if (logFiles.length == 0) {
                zos.putNextEntry(new ZipEntry("app.log"));
                String fallback = AppLog.read('D');
                zos.write((fallback.isEmpty() ? "(log kosong)\n" : fallback).getBytes("UTF-8"));
                zos.closeEntry();
            } else {
                byte[] buf = new byte[16 * 1024];
                for (File lf : logFiles) {
                    zos.putNextEntry(new ZipEntry("logs/" + lf.getName()));
                    try (FileInputStream fis = new FileInputStream(lf)) {
                        int n;
                        while ((n = fis.read(buf)) > 0) zos.write(buf, 0, n);
                    }
                    zos.closeEntry();
                }
            }
        }
        byte[] zipBytes = baos.toByteArray();

        // Utamakan tulis langsung ke folder Download/ bila diizinkan
        File dlDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        if (dlDir != null && (dlDir.isDirectory() || dlDir.mkdirs())) {
            File target = new File(dlDir, fileName);
            try (FileOutputStream fos = new FileOutputStream(target)) {
                fos.write(zipBytes);
                fos.getFD().sync();
                return target.getAbsolutePath();
            } catch (IOException directErr) {
                AppLog.w("Debug", "Tulis langsung ke Download gagal, coba MediaStore", directErr);
            }
        }

        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
            cv.put(MediaStore.Downloads.MIME_TYPE, "application/zip");
            cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new IOException("Gagal membuat entri ZIP di folder Download");
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os == null) throw new IOException("Stream Download tidak tersedia");
                os.write(zipBytes);
                os.flush();
            }
            return "Download/" + fileName;
        }
        throw new IOException("Tidak memiliki izin menulis ke folder Download");
    }

    // ---------- Log ----------
    private void showLog() {
        body.removeAllViews();
        LinearLayout filter = new LinearLayout(this);
        filter.setOrientation(LinearLayout.HORIZONTAL);
        styledButton(filter, "ALL", level == 'D', () -> { level = 'D'; showLog(); });
        styledButton(filter, "WARN", level == 'W', () -> { level = 'W'; showLog(); });
        styledButton(filter, "ERROR", level == 'E', () -> { level = 'E'; showLog(); });
        body.addView(filter);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        styledButton(actions, "Bagikan .txt", false, this::share);
        styledButton(actions, "Hapus log", false, () -> SafeUi.confirm(this, "Hapus log", "Semua log lokal akan hilang.", () -> {
            if (!AppLog.clear()) toast("Sebagian log gagal dihapus");
            showLog();
        }));
        body.addView(actions);

        text("Status logging file: " + (AppLog.isEnabled() ? "AKTIF" : "NONAKTIF"));
        String log = AppLog.read(level);
        text(log.isEmpty() ? "(kosong)" : tail(log, 50000));
    }

    private void share() {
        try (Writer out = new OutputStreamWriter(
                new FileOutputStream(new File(getCacheDir(), LogProvider.NAME)), "UTF-8")) {
            out.write(AppLog.read('D'));
        } catch (IOException e) {
            fail("Export gagal", e);
            return;
        }
        Safe.run("bagikan", () -> {
            Uri uri = Uri.parse("content://" + getPackageName() + ".debuglog/" + LogProvider.NAME);
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            send.setClipData(ClipData.newRawUri("log", uri));
            startActivity(Intent.createChooser(send, "Bagikan log"));
        });
    }

    // ---------- Info ----------
    private void showInfo() {
        body.removeAllViews();
        String info = Safe.get("info", this::info, "Info tidak tersedia, cek log.");
        styledButton(body, "Salin info", true, () -> copy(info));
        text(info);
    }

    @SuppressWarnings("deprecation")
    private String info() throws Exception {
        PackageInfo p = getPackageManager().getPackageInfo(getPackageName(), PackageManager.GET_PERMISSIONS);
        ActivityManager.MemoryInfo ram = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(ram);
        StringBuilder s = new StringBuilder()
                .append("Android: ").append(Build.VERSION.RELEASE).append(" (SDK ")
                .append(Build.VERSION.SDK_INT).append(")\nPerangkat: ").append(Build.MANUFACTURER)
                .append(' ').append(Build.MODEL)
                .append("\nAplikasi: ").append(p.versionName).append(" (").append(p.versionCode).append(')')
                .append("\nABI: ").append(android.text.TextUtils.join(", ", Build.SUPPORTED_ABIS))
                .append("\nRAM tersedia: ").append(mb(ram.availMem)).append(" / ").append(mb(ram.totalMem))
                .append("\nStorage internal kosong: ").append(mb(getFilesDir().getUsableSpace()))
                .append("\n\nIzin:\n");
        if (p.requestedPermissions != null) {
            for (int i = 0; i < p.requestedPermissions.length; i++) {
                boolean ok = (p.requestedPermissionsFlags[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0;
                s.append(ok ? "[ya] " : "[tidak] ").append(p.requestedPermissions[i]).append('\n');
            }
        }
        if (Build.VERSION.SDK_INT >= 30) {
            s.append("Akses semua file: ").append(Environment.isExternalStorageManager() ? "ya" : "tidak");
        }
        return s.toString();
    }

    // ---------- Activity ----------
    private void showActivities() {
        body.removeAllViews();
        text("Launch Manifest Activities:");
        Safe.run("daftar activity", () -> {
            try {
                ActivityInfo[] all = getPackageManager()
                        .getPackageInfo(getPackageName(), PackageManager.GET_ACTIVITIES).activities;
                if (all == null || all.length == 0) {
                    text("(tidak ada activity)");
                    return;
                }
                for (ActivityInfo a : all) {
                    styledButton(body, a.name, false, () -> {
                        try {
                            startActivity(new Intent().setClassName(getPackageName(), a.name)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                        } catch (Exception e) {
                            fail("Tidak bisa dibuka", e);
                        }
                    });
                }
            } catch (PackageManager.NameNotFoundException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    // ---------- Storage ----------
    private void showStorage() {
        body.removeAllViews();
        text("Cache: " + mb(size(getCacheDir())) + "\nFiles: " + mb(size(getFilesDir())));
        styledButton(body, "Bersihkan cache", false, () -> SafeUi.confirm(this, "Bersihkan cache",
                "Hapus isi cache internal?", () -> SafeUi.task(this, "Membersihkan cache", cancel -> {
                    File[] items = getCacheDir().listFiles();
                    if (items == null) throw new IOException("Cache tidak bisa dibaca");
                    for (File f : items) SafeFiles.delete(f, cancel);
                })));
        text("\nSharedPreferences (tap untuk reset):");
        String[] prefs = new File(getApplicationInfo().dataDir, "shared_prefs").list();
        if (prefs == null) return;
        for (String file : prefs) {
            if (!file.endsWith(".xml")) continue;
            String name = file.substring(0, file.length() - 4);
            styledButton(body, name, false, () -> SafeUi.confirm(this, "Reset " + name,
                    "Pengaturan ini akan hilang dan aplikasi di-restart.", () -> {
                        killOthers();
                        if (getSharedPreferences(name, MODE_PRIVATE).edit().clear().commit()) restart();
                        else SafeUi.message(this, "Gagal", "Reset " + name + " gagal disimpan");
                    }));
        }
    }

    // ---------- Tes ----------
    private void showTests() {
        body.removeAllViews();
        styledButton(body, "Test crash (thread utama)", false, () -> testCrash(false));
        styledButton(body, "Test crash (thread latar)", false, () -> testCrash(true));
        styledButton(body, "Test I/O error", false, () -> SafeUi.confirm(this, "Tes", "Jalankan operasi yang pasti gagal?",
                () -> SafeUi.task(this, "Tes I/O", cancel -> SafeFiles.copy(
                        new File(getCacheDir(), "tidak-ada"), new File(getCacheDir(), "hasil"),
                        false, cancel))));
    }

    private void testCrash(boolean background) {
        SafeUi.confirm(this, "Tes crash", "Sengaja membuat error di proses utama?", () ->
                sendBroadcast(new Intent(this, TestReceiver.class).putExtra("background", background)));
    }

    // ---------- Bantuan ----------
    private void killOthers() {
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        java.util.List<ActivityManager.RunningAppProcessInfo> list = am.getRunningAppProcesses();
        if (list == null) return;
        for (ActivityManager.RunningAppProcessInfo p : list) {
            if (p.uid == android.os.Process.myUid() && p.pid != android.os.Process.myPid()) {
                android.os.Process.killProcess(p.pid);
            }
        }
    }

    private void restart() {
        Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
        if (launch == null) {
            SafeUi.message(this, "Gagal", "Launcher Activity tidak ditemukan");
            return;
        }
        killOthers();
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(launch);
        finishAndRemoveTask();
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    private static long size(File f) {
        if (f.isFile()) return f.length();
        long total = 0;
        File[] children = f.listFiles();
        if (children != null) for (File c : children) total += size(c);
        return total;
    }

    private static String mb(long bytes) {
        return String.format(Locale.US, "%.1f MB", bytes / 1048576.0);
    }

    private static String tail(String s, int max) {
        return s.length() <= max ? s : "...\n" + s.substring(s.length() - max);
    }

    private void copy(String s) {
        Safe.run("salin", () -> {
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                    .setPrimaryClip(ClipData.newPlainText("debug", tail(s, 100000)));
            toast(s.length() > 100000 ? "Disalin bagian terbaru. Pakai Export ZIP untuk semua." : "Log disalin ke clipboard");
        });
    }

    private void fail(String title, Exception e) {
        AppLog.e("Debug", title, e);
        SafeUi.message(this, title, String.valueOf(e.getMessage()));
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private GradientDrawable roundBox(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        d.setStroke(2, strokeColor);
        return d;
    }

    private void styledButton(LinearLayout parent, String label, boolean accent, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTextColor(accent ? onAccentColor : textColor);
        b.setBackground(roundBox(accent ? accentColor : btnBgColor, 22));
        b.setPadding(28, 12, 28, 12);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 6, 12, 6);
        b.setOnClickListener((View v) -> action.run());
        parent.addView(b, lp);
    }

    private void text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(s.startsWith("Status") || s.startsWith("Launch") ? accentColor : mutedColor);
        t.setTextIsSelectable(true);
        t.setTextSize(11.5f);
        t.setTypeface(Typeface.MONOSPACE);
        t.setPadding(8, 12, 8, 12);
        body.addView(t);
    }
}
