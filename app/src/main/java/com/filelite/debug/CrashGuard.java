package com.filelite.debug;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.*;

import java.lang.ref.WeakReference;

/** Panggil CrashGuard.install(this) di Application.onCreate(). */
public final class CrashGuard {
    private static WeakReference<Activity> current = new WeakReference<>(null);
    private static boolean installed;
    private static long windowStart;
    private static int count;

    public static void install(final Application app) {
        AppLog.init(app);
        if (installed || isDebugProcess()) return;
        installed = true;

        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            public void onActivityCreated(Activity a, Bundle b) {
                current = new WeakReference<>(a);
                AppLog.i("Activity", "buka " + a.getClass().getSimpleName());
            }
            public void onActivityResumed(Activity a) { current = new WeakReference<>(a); }
            public void onActivityStarted(Activity a) {}
            public void onActivityPaused(Activity a) {}
            public void onActivityStopped(Activity a) {}
            public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            public void onActivityDestroyed(Activity a) {}
        });

        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            report(app, thread, error);
            // Thread latar cukup mati sendiri. Thread utama tidak bisa diselamatkan di sini.
            if (thread == Looper.getMainLooper().getThread()) kill();
        });

        new Handler(Looper.getMainLooper()).post(() -> {
            while (true) {
                try {
                    Looper.loop();
                    return;
                } catch (Throwable error) {
                    report(app, Thread.currentThread(), error);
                    if (tooMany()) kill();
                    closeBrokenScreen(error);
                }
            }
        });
    }

    private static boolean tooMany() {
        long now = SystemClock.elapsedRealtime();
        if (now - windowStart > 3000) {
            windowStart = now;
            count = 0;
        }
        return ++count > 5;
    }

    private static void closeBrokenScreen(Throwable error) {
        Activity a = current.get();
        if (a == null) return;
        for (Throwable t = error; t != null; t = t.getCause()) {
            for (StackTraceElement e : t.getStackTrace()) {
                String m = e.getMethodName();
                if (m.equals("handleLaunchActivity") || m.equals("handleResumeActivity")
                        || m.equals("performTraversals")) {
                    try {
                        a.finish();
                    } catch (Throwable ignored) {
                    }
                    return;
                }
            }
        }
    }

    private static void report(Application app, Thread thread, Throwable error) {
        try {
            AppLog.e("Crash", "thread " + thread.getName(), error);
            if (!AppLog.isEnabled()) return;
            String trace = android.util.Log.getStackTraceString(error);
            if (trace.length() > 30000) trace = trace.substring(0, 30000);
            app.startActivity(new Intent(app, DebugActivity.class)
                    .putExtra("crash", trace)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        } catch (Throwable ignored) {
        }
    }

    private static boolean isDebugProcess() {
        try (java.io.FileInputStream in = new java.io.FileInputStream("/proc/self/cmdline")) {
            byte[] b = new byte[256];
            int n = in.read(b);
            return n > 0 && new String(b, 0, n).trim().endsWith(":debug");
        } catch (Throwable t) {
            return false;
        }
    }

    private static void kill() {
        android.os.Process.killProcess(android.os.Process.myPid());
        System.exit(10);
    }
}
