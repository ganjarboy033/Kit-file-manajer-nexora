package com.filelite.debug;

import android.content.Context;
import android.util.Log;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Log ke Logcat + files/logs/app.log, rotasi otomatis. Jangan catat password/token. */
public final class AppLog {
    private static final long MAX = 512 * 1024;
    private static final int BACKUPS = 2;
    private static File dir;
    private static volatile boolean fileLoggingEnabled = true;

    public static synchronized void init(Context c) {
        dir = new File(c.getFilesDir(), "logs");
    }

    public static void setEnabled(boolean enabled) {
        fileLoggingEnabled = enabled;
    }

    public static boolean isEnabled() {
        return fileLoggingEnabled;
    }

    public static synchronized File[] getLogFiles() {
        if (dir == null) return new File[0];
        java.util.List<File> out = new java.util.ArrayList<>();
        for (int n = BACKUPS; n >= 0; n--) {
            File f = file(n);
            if (f.isFile()) out.add(f);
        }
        return out.toArray(new File[0]);
    }

    public static void d(String tag, String msg) { write('D', tag, msg, null); }
    public static void i(String tag, String msg) { write('I', tag, msg, null); }
    public static void w(String tag, String msg) { write('W', tag, msg, null); }
    public static void w(String tag, String msg, Throwable t) { write('W', tag, msg, t); }
    public static void e(String tag, String msg, Throwable t) { write('E', tag, msg, t); }

    private static synchronized void write(char level, String tag, String msg, Throwable t) {
        try {
            if (!fileLoggingEnabled && level != 'E') return;
            String body = msg + (t == null ? "" : "\n" + Log.getStackTraceString(t));
            if (body.length() > 60000) body = body.substring(0, 60000);
            int priority = level == 'E' ? Log.ERROR : level == 'W' ? Log.WARN
                    : level == 'I' ? Log.INFO : Log.DEBUG;
            Log.println(priority, tag, body);
            if (!fileLoggingEnabled) return;
            if (dir == null || (!dir.isDirectory() && !dir.mkdirs())) return;
            File f = new File(dir, "app.log");
            if (f.length() > MAX) rotate();
            String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(new Date());
            try (Writer out = new OutputStreamWriter(new FileOutputStream(f, true), "UTF-8")) {
                out.write(time + " " + level + "/" + tag + ": " + body + "\n");
            }
        } catch (Throwable ignored) {
            // Logging tidak boleh membuat aplikasi crash (misalnya penyimpanan penuh).
        }
    }

    private static File file(int n) {
        return new File(dir, n == 0 ? "app.log" : "app." + n + ".log");
    }

    private static void rotate() {
        file(BACKUPS).delete();
        for (int n = BACKUPS - 1; n >= 0; n--) file(n).renameTo(file(n + 1));
    }

    /** minLevel: 'D' = semua, 'W' = warn + error, 'E' = error saja. Urut dari yang terlama. */
    public static synchronized String read(char minLevel) {
        if (dir == null) return "";
        StringBuilder out = new StringBuilder();
        boolean keep = true;
        for (int n = BACKUPS; n >= 0; n--) {
            if (!file(n).isFile()) continue;
            try (BufferedReader in = new BufferedReader(
                    new InputStreamReader(new FileInputStream(file(n)), "UTF-8"))) {
                String line;
                while ((line = in.readLine()) != null) {
                    // Baris awal entri: "yyyy-MM-dd HH:mm:ss.SSS L/..."; sisanya stack trace.
                    if (line.length() > 25 && line.charAt(4) == '-' && line.charAt(25) == '/') {
                        keep = rank(line.charAt(24)) >= rank(minLevel);
                    }
                    if (keep) out.append(line).append('\n');
                }
            } catch (IOException e) {
                out.append("(gagal membaca log: ").append(e.getMessage()).append(")\n");
            }
        }
        return out.toString();
    }

    private static int rank(char level) {
        return level == 'E' ? 3 : level == 'W' ? 2 : level == 'I' ? 1 : 0;
    }

    public static synchronized boolean clear() {
        boolean ok = true;
        for (int n = 0; dir != null && n <= BACKUPS; n++) {
            if (file(n).exists() && !file(n).delete()) ok = false;
        }
        return ok;
    }
}
