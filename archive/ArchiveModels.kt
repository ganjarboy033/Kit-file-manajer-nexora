package com.nexfm.archive

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import java.io.File
import java.util.concurrent.ConcurrentHashMap

enum class Format(val ext: String) {
    ZIP("zip"), SEVEN_Z("7z"), TAR("tar"), TAR_BZ2("tar.bz2"), TAR_GZ("tar.gz"),
    TAR_XZ("tar.xz"), TAR_LZ4("tar.lz4"), TAR_ZSTD("tar.zstd")
}

enum class Level(val label: String) {
    STORE("Tanpa kompresi (Store)"), FASTEST("Tercepat"), FAST("Cepat"), NORMAL("Normal"),
    MAX("Maksimum"), ULTRA("Ultra"), APK("Mode APK")
}

enum class Crypto(val label: String) {
    ZIPCRYPTO("Data (ZipCrypto)"), AES128("Data (AES-128)"),
    AES192("Data (AES-192)"), AES256("Data (AES-256)")
}

enum class SplitMode(val label: String) {
    RAW("Split Standar (.001)"),
    INDEPENDENT("Arsip Mandiri (partN.zip)")
}

data class CreateOptions(
    val sources: List<File>,
    val outDir: File,
    val name: String,
    val format: Format = Format.ZIP,
    val level: Level = Level.NORMAL,
    val crypto: Crypto = Crypto.AES256,
    val password: CharArray = CharArray(0),
    val volumeBytes: Long = 0,
    val splitMode: SplitMode = SplitMode.RAW,
    val solid: Boolean = false,
    val deleteSources: Boolean = false,
    val separate: Boolean = false,
    val testAfter: Boolean = false
)

data class ArcEntry(
    val path: String,
    val isDir: Boolean,
    val size: Long,
    val encrypted: Boolean = false
)

data class TestReport(
    val type: String,
    val files: Int,
    val volumes: Int,
    val bytes: Long,
    val errors: List<String>
) {
    val ok get() = errors.isEmpty()
    fun text() = buildString {
        appendLine(if (ok) "Arsip tidak mengandung kesalahan" else "Ditemukan kesalahan pada arsip")
        appendLine("Tipe: $type")
        appendLine("Berkas: $files")
        appendLine("Volume: $volumes")
        appendLine("Ukuran isi: ${sizeText(bytes)} ($bytes B)")
        errors.forEach { appendLine("- $it") }
    }
}

fun sizeText(b: Long): String = when {
    b >= 1024L * 1024L * 1024L -> "%.2f GB".format(b / (1024.0 * 1024.0 * 1024.0))
    b >= 1024L * 1024L -> "%.2f MB".format(b / (1024.0 * 1024.0))
    b >= 1024L -> "%.2f KB".format(b / 1024.0)
    else -> "$b B"
}

/** Petakan sekali dari token NexoraTheme Anda. */
data class ArcStyle(
    val surface: Color,
    val text: Color,
    val accent: Color,
    val onAccent: Color,
    val muted: Color,
    val error: Color,
    val onError: Color,
    val corner: Dp,
    val dialogAlpha: Float
)

/** Adapter ke TaskQueueManager. progress: 0..100 */
interface ArchiveTaskRunner {
    fun submit(title: String, block: suspend (progress: (Int) -> Unit) -> Unit)
}

/** Penyimpanan password sesi aman berbasis CharArray (bisa di-wipe). */
object SessionPasswords {
    private val map = ConcurrentHashMap<String, CharArray>()

    fun get(f: File): CharArray? = map[f.absolutePath]?.copyOf()

    fun put(f: File, p: CharArray) {
        map[f.absolutePath]?.fill('\u0000')
        map[f.absolutePath] = p.copyOf()
    }

    fun clearAll() {
        map.values.forEach { it.fill('\u0000') }
        map.clear()
    }
}

class ArchiveSettings(context: Context) {
    private val sp = context.getSharedPreferences("archive_prefs", Context.MODE_PRIVATE)
    var enabled: Boolean
        get() = sp.getBoolean("enabled", true)
        set(v) { sp.edit().putBoolean("enabled", v).apply() }
    var confirmOversize: Boolean
        get() = sp.getBoolean("confirm_oversize", true)
        set(v) { sp.edit().putBoolean("confirm_oversize", v).apply() }
    var splitMode: SplitMode
        get() = SplitMode.values()[sp.getInt("split_mode", 0).coerceIn(0, 1)]
        set(v) { sp.edit().putInt("split_mode", v.ordinal).apply() }
}
