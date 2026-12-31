package com.nexfm.engine

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

const val BUF = 256 * 1024

data class Progress(val done: Long, val total: Long, val bytesPerSec: Long, val name: String) {
    val percent get() = if (total <= 0) 0 else (done * 100 / total).toInt().coerceIn(0, 100)
    val etaSec get() = if (bytesPerSec <= 0) -1L else (total - done).coerceAtLeast(0) / bytesPerSec
}

class Meter(private val total: Long, private val emit: (Progress) -> Unit) {
    private val start = System.nanoTime()
    private var last = 0L
    var done = 0L
        private set

    fun add(n: Long, name: String) {
        done += n
        val now = System.nanoTime()
        if (now - last < 200_000_000L && done < total) return
        last = now
        val sec = (now - start) / 1e9
        emit(Progress(done, total, if (sec > 0) (done / sec).toLong() else 0, name))
    }
}

suspend fun checkCancel() = coroutineContext.ensureActive()

/** Ganti target secara atomik; tmp harus berada di folder yang sama. */
fun atomicReplace(tmp: File, target: File) {
    Files.move(
        tmp.toPath(), target.toPath(),
        StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE
    )
}

fun tempBeside(target: File): File =
    File.createTempFile(".nx-", ".part", target.absoluteFile.parentFile ?: throw IOException("Tanpa folder induk"))
