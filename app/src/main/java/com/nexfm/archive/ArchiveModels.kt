package com.nexfm.archive

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexfm.TaskKind
import com.nexfm.TaskQueueManager
import com.nexfm.ui.theme.NexoraTokens
import com.nexfm.ui.theme.NxThemeStore
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class Format(val ext: String) {
    ZIP("zip"),
    SEVEN_Z("7z"),
    TAR("tar"),
    TAR_BZ2("tar.bz2"),
    TAR_GZ("tar.gz"),
    TAR_XZ("tar.xz"),
    TAR_LZ4("tar.lz4"),
    TAR_ZSTD("tar.zstd"),
}

enum class Level(val label: String) {
    STORE("Tanpa kompresi (Store)"),
    FASTEST("Tercepat"),
    FAST("Cepat"),
    NORMAL("Normal"),
    MAX("Maksimum"),
    ULTRA("Ultra"),
    APK("Mode APK"),
}

enum class Crypto(val label: String) {
    ZIPCRYPTO("Data (ZipCrypto)"),
    AES128("Data (AES-128)"),
    AES192("Data (AES-192)"),
    AES256("Data (AES-256)"),
}

enum class SplitMode(val label: String) {
    RAW("Split Standar (.001)"),
    INDEPENDENT("Arsip Mandiri (partN.zip)"),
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
    val testAfter: Boolean = false,
) {
    fun wipePassword() {
        password.fill('\u0000')
    }
}

data class ArcEntry(
    val path: String,
    val isDir: Boolean,
    val size: Long,
    val encrypted: Boolean = false,
)

data class TestReport(
    val type: String,
    val files: Int,
    val volumes: Int,
    val bytes: Long,
    val errors: List<String>,
) {
    val ok: Boolean get() = errors.isEmpty()

    fun text(): String = buildString {
        appendLine(if (ok) "Arsip tidak mengandung kesalahan" else "Ditemukan kesalahan pada arsip")
        appendLine("Tipe: $type")
        appendLine("Berkas: $files")
        appendLine("Volume: $volumes")
        appendLine("Ukuran isi: ${sizeText(bytes)} ($bytes B)")
        errors.forEach { appendLine("- $it") }
    }
}

fun sizeText(b: Long): String = when {
    b >= 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.2f GB", b / (1024.0 * 1024.0 * 1024.0))
    b >= 1024L * 1024L -> String.format(Locale.ROOT, "%.2f MB", b / (1024.0 * 1024.0))
    b >= 1024L -> String.format(Locale.ROOT, "%.2f KB", b / 1024.0)
    else -> "$b B"
}

/** Token gaya terpusat untuk semua dialog modul arsip, dipetakan dari NexoraTheme. */
data class ArcStyle(
    val surface: Color,
    val text: Color,
    val accent: Color,
    val onAccent: Color,
    val muted: Color,
    val error: Color,
    val onError: Color,
    val scrim: Color,
    val corner: Dp,
    val dialogAlpha: Float,
    val fineBorder: Boolean = true,
)

fun nexoraArcStyle(t: NexoraTokens, store: NxThemeStore? = null): ArcStyle = ArcStyle(
    surface = t.palette.surface,
    text = t.palette.text,
    accent = t.accent,
    onAccent = t.onAccent,
    muted = t.palette.muted,
    error = t.error,
    onError = t.onError,
    scrim = t.scrim.copy(alpha = store?.dialogScrimOpacity ?: 0.48f),
    corner = (store?.dialogCornerRadius ?: 16).dp,
    dialogAlpha = (store?.dialogBgOpacity ?: if (t.isDark) 0.94f else 0.96f).coerceIn(0.65f, 1f),
    fineBorder = store?.dialogFineBorder ?: true,
)

/** Adapter ke TaskQueueManager. progress: 0..100 */
interface ArchiveTaskRunner {
    fun submit(title: String, block: suspend (progress: (Int) -> Unit) -> Unit)
}

object NexFmArchiveTaskRunner : ArchiveTaskRunner {
    override fun submit(title: String, block: suspend (progress: (Int) -> Unit) -> Unit) {
        TaskQueueManager.enqueue(
            kind = TaskKind.COMPRESS,
            title = title,
            totalItems = 100,
        ) { update, checkCancel ->
            block { pct ->
                if (checkCancel()) throw IllegalStateException("Dibatalkan")
                val clamped = pct.coerceIn(0, 100)
                update(clamped, "$clamped%", clamped / 100f)
            }
        }
    }
}

/** Penyimpanan password sesi aman berbasis CharArray (bisa di-wipe). */
object SessionPasswords {
    private val map = ConcurrentHashMap<String, CharArray>()

    fun get(f: File): CharArray? = map[f.absolutePath]?.copyOf()

    fun put(f: File, p: CharArray) {
        map[f.absolutePath]?.fill('\u0000')
        map[f.absolutePath] = p.copyOf()
    }

    fun remove(f: File) {
        map.remove(f.absolutePath)?.fill('\u0000')
    }

    fun hasAny(): Boolean = map.isNotEmpty()

    fun count(): Int = map.size

    fun clearAll() {
        map.values.forEach { it.fill('\u0000') }
        map.clear()
    }
}

class ArchiveSettings(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("archive_prefs", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = sp.getBoolean("enabled", true)
        set(v) { sp.edit().putBoolean("enabled", v).apply() }

    var confirmOversize: Boolean
        get() = sp.getBoolean("confirm_oversize", true)
        set(v) { sp.edit().putBoolean("confirm_oversize", v).apply() }

    var splitMode: SplitMode
        get() = SplitMode.entries[sp.getInt("split_mode", 0).coerceIn(0, SplitMode.entries.lastIndex)]
        set(v) { sp.edit().putInt("split_mode", v.ordinal).apply() }

    var defaultTestAfter: Boolean
        get() = sp.getBoolean("default_test_after", true)
        set(v) { sp.edit().putBoolean("default_test_after", v).apply() }

    var defaultExtractSubfolder: Boolean
        get() = sp.getBoolean("default_extract_subfolder", true)
        set(v) { sp.edit().putBoolean("default_extract_subfolder", v).apply() }
}
