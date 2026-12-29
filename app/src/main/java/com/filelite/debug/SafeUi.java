package com.filelite.debug;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;

import java.util.concurrent.atomic.AtomicBoolean;

/** Konfirmasi, lalu jalankan pekerjaan berat yang bisa dibatalkan, lalu laporkan hasilnya. */
public final class SafeUi {
    public interface Job {
        void run(AtomicBoolean cancel) throws Exception;
    }

    public static void confirm(Activity a, String title, String message, Runnable yes) {
        new AlertDialog.Builder(a).setTitle(title).setMessage(message)
                .setNegativeButton("Batal", null)
                .setPositiveButton("Lanjut", (d, w) -> yes.run())
                .show();
    }

    public static void message(Activity a, String title, String message) {
        if (a.isFinishing() || a.isDestroyed()) return;
        new AlertDialog.Builder(a).setTitle(title).setMessage(message)
                .setPositiveButton("OK", null).show();
    }

    @SuppressWarnings("deprecation")
    public static void task(Activity a, String label, Job job) {
        AtomicBoolean cancel = new AtomicBoolean();
        ProgressDialog p = new ProgressDialog(a);
        p.setMessage(label);
        p.setCancelable(false);
        p.setButton(AlertDialog.BUTTON_NEGATIVE, "Batalkan", (d, w) -> cancel.set(true));
        p.show();
        new Thread(() -> {
            String error = null;
            try {
                job.run(cancel);
            } catch (Throwable t) {
                AppLog.e("Task", label + " gagal", t);
                error = t.getMessage() == null ? t.toString() : t.getMessage();
            }
            final String result = error;
            a.runOnUiThread(() -> {
                Safe.run("tutup progres", p::dismiss);
                message(a, result == null ? "Selesai" : "Gagal", result == null ? label : result);
            });
        }, "safe-task").start();
    }
}
