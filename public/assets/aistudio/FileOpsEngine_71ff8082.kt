package com.nexfm.engine

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class Conflict { SKIP, OVERWRITE, KEEP_BOTH }

data class OpResult(val ok: Int, val skipped: List<String>, val failed: List<String>)

object FileOpsEngine {
    private fun isLink(f: File) = Files.isSymbolicLink(f.toPath())

    suspend fun copy(sources: List<File>, destDir: File, conflict: Conflict, onProgress: (Progress) -> Unit): OpResult =
        transfer(sources, destDir, conflict, false, onProgress)

    /** Sumber hanya dihapus kalau file itu benar-benar berhasil disalin. */
    suspend fun move(sources: List<File>, destDir: File, conflict: Conflict, onProgress: (Progress) -> Unit): OpResult =
        transfer(sources, destDir, conflict, true, onProgress)

    private suspend fun transfer(
        sources: List<File>, destDir: File, conflict: Conflict, move: Boolean, onProgress: (Progress) -> Unit
    ): OpResult = withContext(Dispatchers.IO) {
        if (!destDir.isDirectory && !destDir.mkdirs()) throw IOException("Folder tujuan tidak bisa dibuat")
        val destPath = destDir.canonicalPath + File.separator
        var total = 0L
        for (s in sources) total += sizeOf(s)
        val meter = Meter(total, onProgress)
        var ok = 0
        val skipped = mutableListOf<String>()
        val failed = mutableListOf<String>()

        suspend fun visit(src: File, wanted: File) {
            checkCancel()
            if (isLink(src)) { skipped += src.path + " (symlink)"; return }
            if (wanted.exists() && wanted.canonicalPath == src.canonicalPath && conflict != Conflict.KEEP_BOTH) {
                skipped += src.path + " (sumber = tujuan)"; return
            }
            if (src.isDirectory) {
                val dir = if (wanted.exists() && conflict == Conflict.KEEP_BOTH) freeName(wanted) else wanted
                if (!dir.isDirectory && !dir.mkdirs()) { failed += src.path; return }
                val children = src.listFiles() ?: run { failed += src.path; return }
                for (c in children) visit(c, File(dir, c.name))
                if (move) src.delete() // hanya berhasil jika sudah kosong
                return
            }
            var target = wanted
            if (target.exists()) when (conflict) {
                Conflict.SKIP -> { skipped += src.path; meter.add(src.length(), src.name); return }
                Conflict.KEEP_BOTH -> target = freeName(target)
                Conflict.OVERWRITE -> if (target.isDirectory) { failed += src.path; return }
            }
            try {
                copyFile(src, target, meter)
                if (move && !src.delete()) failed += src.path + " (tersalin, gagal hapus sumber)" else ok++
            } catch (e: IOException) {
                failed += "${src.path}: ${e.message}"
            }
        }

        for (s in sources) {
            if (s.isDirectory && destPath.startsWith(s.canonicalPath + File.separator)) {
                failed += s.path + " (tujuan ada di dalam sumber)"
                continue
            }
            visit(s, File(destDir, s.name))
        }
        OpResult(ok, skipped, failed)
    }

    private suspend fun copyFile(src: File, target: File, meter: Meter) {
        val tmp = tempBeside(target)
        try {
            src.inputStream().use { input ->
                tmp.outputStream().use { output ->
                    val buf = ByteArray(BUF)
                    while (true) {
                        checkCancel()
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        meter.add(n.toLong(), src.name)
                    }
                    output.fd.sync()
                }
            }
            tmp.setLastModified(src.lastModified())
            atomicReplace(tmp, target)
        } finally {
            tmp.delete()
        }
    }

    suspend fun delete(targets: List<File>): OpResult = withContext(Dispatchers.IO) {
        var ok = 0
        val failed = mutableListOf<String>()
        suspend fun visit(f: File) {
            checkCancel()
            if (!isLink(f) && f.isDirectory) f.listFiles()?.forEach { visit(it) }
            if (f.delete()) ok++ else failed += f.path
        }
        targets.forEach { visit(it) }
        OpResult(ok, emptyList(), failed)
    }

    suspend fun hash(file: File, algorithm: String = "SHA-256"): String = withContext(Dispatchers.IO) {
        val md = MessageDigest.getInstance(algorithm)
        file.inputStream().use { input ->
            val buf = ByteArray(BUF)
            while (true) {
                checkCancel()
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }

    private suspend fun sizeOf(f: File): Long {
        checkCancel()
        if (isLink(f)) return 0
        if (!f.isDirectory) return f.length()
        var sum = 0L
        f.listFiles()?.forEach { sum += sizeOf(it) }
        return sum
    }

    private fun freeName(f: File): File {
        val dot = f.name.lastIndexOf('.').takeIf { it > 0 && !f.isDirectory } ?: f.name.length
        var i = 1
        while (true) {
            val c = File(f.parentFile, "${f.name.substring(0, dot)} ($i)${f.name.substring(dot)}")
            if (!c.exists()) return c
            i++
        }
    }
}
