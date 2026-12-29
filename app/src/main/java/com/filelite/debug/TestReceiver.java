package com.filelite.debug;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Berjalan di proses utama supaya tes crash benar-benar menguji CrashGuard. */
public class TestReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (i.getBooleanExtra("background", false)) {
            new Thread(() -> { throw new RuntimeException("Tes crash thread latar"); }).start();
        } else {
            throw new RuntimeException("Tes crash thread utama");
        }
    }
}
