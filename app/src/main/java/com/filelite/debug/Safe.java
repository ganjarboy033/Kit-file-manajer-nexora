package com.filelite.debug;

import java.util.concurrent.Callable;

/** Graceful degradation: bagian yang gagal mati sendiri, sisanya tetap jalan.
 *  Jangan dipakai untuk menelan error operasi file yang destruktif. */
public final class Safe {
    public static boolean run(String fitur, Runnable aksi) {
        try {
            aksi.run();
            return true;
        } catch (Exception | LinkageError | OutOfMemoryError e) {
            AppLog.e("Degradasi", fitur + " gagal", e);
            return false;
        }
    }

    public static <T> T get(String fitur, Callable<T> aksi, T cadangan) {
        try {
            return aksi.call();
        } catch (Exception | LinkageError | OutOfMemoryError e) {
            AppLog.e("Degradasi", fitur + " gagal, pakai cadangan", e);
            return cadangan;
        }
    }
}
