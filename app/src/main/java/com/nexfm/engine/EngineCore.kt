package com.nexfm.engine

import android.os.Build
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.coroutines.coroutineContext

const val BUF = 256 * 1024
private const val FREE_SPACE_MARGIN = 4L * 1024 * 1024

data class Progress(val done: Long, val total: Long, val bytesPerSec: Long, val name: String) {
    val percent get() = if (total <= 0) 0 else (done * 100 / total).toInt().coerceIn(0, 100)
    val etaSec get() = if (bytesPerSec <= 0) -1L else (total - done).coerceAtLeast(0) / bytesPerSec
}

class Meter(total: Long, private val emit: (Progress) -> Unit) {
    private val safeTotal = maxOf(0L, total)
    private val start = System.nanoTime()
    private var last = 0L
    var done = 0L
        private set

    fun add(n: Long, name: String) {
        if (n > 0L) done += n
        val now = System.nanoTime()
        if (now - last < 200_000_000L && done < safeTotal) return
        last = now
        val sec = (now - start) / 1e9
        emit(Progress(done, safeTotal, if (sec > 0) (done / sec).toLong() else 0, name))
    }

    fun finish(name: String) {
        val now = System.nanoTime()
        val sec = (now - start) / 1e9
        val finalTotal = maxOf(safeTotal, done)
        emit(Progress(finalTotal, finalTotal, if (sec > 0) (done / sec).toLong() else 0, name))
    }
}

suspend fun checkCancel() = coroutineContext.ensureActive()

/** Pastikan ruang penyimpanan bebas mencukupi sebelum menulis file besar. */
fun checkFreeSpace(targetDir: File?, neededBytes: Long) {
    if (neededBytes <= 0L) return
    val dir = generateSequence(targetDir) { it.parentFile }.firstOrNull { it.exists() } ?: return
    val usable = runCatching { dir.usableSpace }.getOrDefault(0L)
    if (usable > 0L && usable < neededBytes + FREE_SPACE_MARGIN) {
        val needMb = (neededBytes + FREE_SPACE_MARGIN) / (1024L * 1024L)
        val freeMb = usable / (1024L * 1024L)
        throw IOException("Ruang penyimpanan tidak cukup (butuh ~${needMb} MB, tersisa ${freeMb} MB)")
    }
}

/** Cek symlink aman untuk API 24+ (memakai Files.isSymbolicLink di API 26+). */
fun isSymbolicLinkCompat(f: File): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    runCatching { Files.isSymbolicLink(f.toPath()) }.getOrDefault(false)
} else {
    runCatching { f.canonicalPath != f.absolutePath }.getOrDefault(false)
}

/** Ganti target secara atomik; tmp harus berada di folder yang sama. */
fun atomicReplace(tmp: File, target: File) {
    if (!tmp.exists()) throw IOException("File sementara hilang")
    target.absoluteFile.parentFile?.let { parent ->
        if (!parent.exists() && !parent.mkdirs()) {
            throw IOException("Folder tujuan tidak bisa dibuat")
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        try {
            Files.move(
                tmp.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(
                tmp.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    } else {
        var backup: File? = null
        try {
            if (target.exists()) {
                val bak = File.createTempFile(".nx-bak-", ".tmp", target.absoluteFile.parentFile)
                bak.delete()
                if (target.renameTo(bak)) {
                    backup = bak
                } else if (!target.delete()) {
                    throw IOException("Gagal mengganti file tujuan")
                }
            }
            if (!tmp.renameTo(target)) {
                backup?.renameTo(target)
                throw IOException("Gagal memindahkan file sementara")
            }
            backup?.delete()
            backup = null
        } finally {
            if (backup != null && !target.exists()) {
                backup.renameTo(target)
            } else {
                backup?.delete()
            }
        }
    }
}

fun tempBeside(target: File): File {
    val parent = target.absoluteFile.parentFile ?: throw IOException("Tanpa folder induk")
    if (!parent.exists() && !parent.mkdirs()) throw IOException("Folder induk tidak bisa dibuat")
    return File.createTempFile(".nx-", ".part", parent)
}
