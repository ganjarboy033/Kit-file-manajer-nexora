package com.nexfm.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.util.TreeMap

/** Baca per jendela; perubahan disimpan sebagai patch sampai commit (timpa byte, ukuran tetap). */
class HexStreamEngine(private val file: File) : Closeable {
    private val raf = RandomAccessFile(file, "r")
    private val patches = TreeMap<Long, Byte>()
    val length = raf.length()
    val dirty get() = synchronized(patches) { patches.isNotEmpty() }
    val patchCount get() = synchronized(patches) { patches.size }

    suspend fun window(offset: Long, size: Int = 4096): ByteArray = withContext(Dispatchers.IO) {
        synchronized(patches) {
            if (size <= 0 || length <= 0L) return@withContext ByteArray(0)
            val from = offset.coerceIn(0, length)
            if (from >= length) return@withContext ByteArray(0)
            val targetLen = minOf(size.toLong(), length - from).toInt()
            val out = ByteArray(targetLen)
            raf.seek(from)
            var totalRead = 0
            while (totalRead < targetLen) {
                val n = raf.read(out, totalRead, targetLen - totalRead)
                if (n <= 0) break
                totalRead += n
            }
            val actual = if (totalRead < targetLen) out.copyOf(totalRead) else out
            for ((o, b) in patches.subMap(from, from + actual.size)) actual[(o - from).toInt()] = b
            actual
        }
    }

    fun patch(offset: Long, value: Byte) = synchronized(patches) {
        require(offset in 0 until length) { "Offset di luar file" }
        patches[offset] = value
    }

    fun revert(offset: Long) = synchronized(patches) { patches.remove(offset); Unit }

    fun clearPatches() = synchronized(patches) { patches.clear() }

    /** Salin ke .part, terapkan patch, lalu ganti file asli. Buka ulang engine sesudahnya. */
    suspend fun commitAndClose() = withContext(Dispatchers.IO) {
        checkFreeSpace(file.parentFile, length)
        val tmp = tempBeside(file)
        try {
            file.inputStream().use { input ->
                tmp.outputStream().use { output ->
                    val buf = ByteArray(BUF)
                    while (true) {
                        checkCancel()
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                    }
                    output.fd.sync()
                }
            }
            val snapshot = synchronized(patches) { TreeMap(patches) }
            RandomAccessFile(tmp, "rw").use { w ->
                for ((o, b) in snapshot) {
                    checkCancel()
                    if (o in 0 until w.length()) {
                        w.seek(o)
                        w.write(b.toInt())
                    }
                }
                w.fd.sync()
            }
            atomicReplace(tmp, file)
            raf.close()
        } finally {
            tmp.delete()
        }
    }

    override fun close() = raf.close()
}
