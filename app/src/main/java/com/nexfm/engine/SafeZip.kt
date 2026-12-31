package com.nexfm.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Ekstraksi aman untuk ZIP dari luar (skin): anti Zip Slip dan anti zip bomb. */
object SafeZip {
    private val ID = Regex("[A-Za-z0-9_-]{1,64}")

    fun isSafeId(id: String) = ID.matches(id)

    suspend fun extract(
        source: InputStream,
        outDir: File,
        maxEntries: Int = 2000,
        maxBytes: Long = 100L * 1024 * 1024,
    ) = withContext(Dispatchers.IO) {
        if (outDir.exists()) throw IOException("Folder tujuan sudah ada")
        if (!outDir.mkdirs()) throw IOException("Gagal membuat folder")
        val root = outDir.canonicalPath + File.separator
        var complete = false
        try {
            var entries = 0
            var bytes = 0L
            ZipInputStream(source.buffered(BUF)).use { zip ->
                val buf = ByteArray(BUF)
                while (true) {
                    checkCancel()
                    val e = zip.nextEntry ?: break
                    if (++entries > maxEntries) throw IOException("Entri terlalu banyak")
                    val rawName = e.name.orEmpty().replace('\\', '/')
                    if (rawName.isBlank() || rawName.startsWith("/") || rawName.contains("\u0000")) {
                        throw IOException("Nama entri tidak aman: $rawName")
                    }
                    val out = File(outDir, rawName)
                    if (!out.canonicalPath.startsWith(root)) throw IOException("Path berbahaya: $rawName")
                    if (e.isDirectory) { out.mkdirs(); continue }
                    if (e.size > 0L) {
                        if (bytes + e.size > maxBytes) throw IOException("Ukuran ekstrak melebihi batas")
                        checkFreeSpace(outDir, e.size)
                    }
                    out.parentFile?.mkdirs()
                    out.outputStream().use { os ->
                        while (true) {
                            checkCancel()
                            val n = zip.read(buf)
                            if (n < 0) break
                            bytes += n
                            if (bytes > maxBytes) throw IOException("Ukuran ekstrak melebihi batas")
                            os.write(buf, 0, n)
                        }
                    }
                }
            }
            if (entries == 0) throw IOException("ZIP kosong atau rusak")
            complete = true
        } finally {
            if (!complete) outDir.deleteRecursively()
        }
    }
}
