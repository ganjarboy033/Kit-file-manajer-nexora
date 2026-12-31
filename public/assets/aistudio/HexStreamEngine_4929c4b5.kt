package com.nexfm.engine

import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile
import java.util.TreeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Baca per jendela; perubahan disimpan sebagai patch sampai commit (timpa byte, ukuran tetap). */
class HexStreamEngine(private val file: File) : Closeable {
    private val raf = RandomAccessFile(file, "r")
    private val patches = TreeMap<Long, Byte>()
    val length = raf.length()
    val dirty get() = synchronized(patches) { patches.isNotEmpty() }

    suspend fun window(offset: Long, size: Int = 4096): ByteArray = withContext(Dispatchers.IO) {
        synchronized(patches) {
            val from = offset.coerceIn(0, length)
            val out = ByteArray(minOf(size.toLong(), length - from).toInt())
            raf.seek(from)
            raf.readFully(out)
            for ((o, b) in patches.subMap(from, from + out.size)) out[(o - from).toInt()] = b
            out
        }
    }

    fun patch(offset: Long, value: Byte) = synchronized(patches) {
        require(offset in 0 until length) { "Offset di luar file" }
        patches[offset] = value
    }

    fun revert(offset: Long) = synchronized(patches) { patches.remove(offset); Unit }

    /** Salin ke .part, terapkan patch, lalu ganti file asli. Buka ulang engine sesudahnya. */
    suspend fun commitAndClose() = withContext(Dispatchers.IO) {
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
                }
            }
            val snapshot = synchronized(patches) { TreeMap(patches) }
            RandomAccessFile(tmp, "rw").use { w ->
                for ((o, b) in snapshot) { w.seek(o); w.write(b.toInt()) }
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
