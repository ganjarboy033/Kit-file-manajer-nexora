package com.nexfm

import android.content.Context
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Penjaga konfirmasi tombol Kembali 2x untuk membatalkan semua proses berjalan.
 * Tekan Kembali pertama memunculkan toast peringatan; tekan kedua dalam [windowMs]
 * memanggil [onCancel] dan menampilkan toast konfirmasi pembatalan.
 */
class DoubleBackCancelGuard(private val windowMs: Long = 2500L) {
    private var lastPressAtMs: Long = 0L

    fun onBackPress(
        context: Context,
        onToast: ((String) -> Unit)? = null,
        onCancel: () -> Unit,
    ): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (lastPressAtMs != 0L && now - lastPressAtMs <= windowMs) {
            lastPressAtMs = 0L
            onCancel()
            val msg = "Proses dibatalkan"
            if (onToast != null) onToast(msg)
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            return true
        }
        lastPressAtMs = now
        val prompt = "Silahkan pencet kembali 2x untuk membatalkan"
        if (onToast != null) onToast(prompt)
        Toast.makeText(context, prompt, Toast.LENGTH_SHORT).show()
        return false
    }

    fun reset() {
        lastPressAtMs = 0L
    }
}

@Composable
fun rememberDoubleBackGuard(windowMs: Long = 2500L): DoubleBackCancelGuard =
    remember(windowMs) { DoubleBackCancelGuard(windowMs) }
