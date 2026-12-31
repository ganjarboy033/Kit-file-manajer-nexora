package com.nexfm.dest

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class OpReport(
    val operation: String,        // "Ekstrak", "Salin", "Pindah", ...
    val source: String,
    val destination: String,
    val ok: Int,
    val skipped: List<String> = emptyList(),
    val failed: List<String>,     // "nama file: alasan"
) {
    fun detail(): String = buildString {
        appendLine("Waktu: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
        appendLine("Operasi: $operation")
        appendLine("Sumber: $source")
        appendLine("Tujuan: $destination")
        appendLine("Berhasil: $ok, Dilewati: ${skipped.size}, Gagal: ${failed.size}")
        failed.forEach { appendLine("GAGAL $it") }
        skipped.forEach { appendLine("LEWAT $it") }
    }
}

object OpNotifier {
    private const val CHANNEL = "nexfm_gagal"

    /** Simpan log lengkap, lalu kirim notifikasi. false = notifikasi diblokir, tampilkan dialog. */
    fun failure(context: Context, report: OpReport): Boolean {
        val detail = report.detail()
        runCatching { File(context.filesDir, "log_operasi.txt").appendText(detail + "\n") }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Operasi gagal", NotificationManager.IMPORTANCE_HIGH),
            )
        }
        if (!nm.areNotificationsEnabled()) return false
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("${report.operation} gagal (${report.failed.size})")
            .setContentText(report.failed.firstOrNull() ?: report.destination)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail.take(4000)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        return try {
            nm.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), n)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
