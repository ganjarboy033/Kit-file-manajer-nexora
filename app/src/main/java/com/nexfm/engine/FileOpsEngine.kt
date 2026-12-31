package com.nexfm.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest

enum class Conflict { SKIP, OVERWRITE, KEEP_BOTH }

data class OpResult(val ok: Int, val skipped: List<String>, val failed: List<String>)

object FileOpsEngine {
    private fun isLink(f: File) = isSymbolicLinkCompat(f)

    suspend fun copy(sources: List<File>, destDir: File, conflict: Conflict, onProgress: (Progress) -> Unit): OpResult =
        transfer(sources, destDir, conflict, false, onProgress)

    /** Sumber hanya dihapus kalau file itu benar-benar berhasil disalin. */
    suspend fun move(sources: List<File>, destDir: File, conflict: Conflict, onProgress: (Progress) -> Unit): OpResult =
        transfer(sources, destDir, conflict, true, onProgress)

    private suspend fun transfer(
        sources: List<File>,
        destDir: File,
        conflict: Conflict,
        move: Boolean,
        onProgress: (Progress) -> Unit,
    ): OpResult = withContext(Dispatchers.IO) {
        if (!destDir.isDirectory && !destDir.mkdirs()) throw IOException("Folder tujuan tidak bisa dibuat")
        val destPath = runCatching { destDir.canonicalPath }.getOrDefault(destDir.absolutePath) + File.separator
        val sizeVisited = HashSet<String>()
        var total = 0L
        for (s in sources) total += sizeOf(s, sizeVisited)
        val meter = Meter(total, onProgress)
        val visited = HashSet<String>()
        var ok = 0
        val skipped = mutableListOf<String>()
        val failed = mutableListOf<String>()

        suspend fun visit(src: File, wanted: File) {
            checkCancel()
            if (isLink(src)) { skipped += src.path + " (symlink)"; return }
            val canon = runCatching { src.canonicalPath }.getOrDefault(src.absolutePath)
            if (!visited.add(canon)) { skipped += src.path + " (siklus)"; return }
            val wantedCanon = runCatching { wanted.canonicalPath }.getOrDefault(wanted.absolutePath)
            if (wanted.exists() && wantedCanon == canon && conflict != Conflict.KEEP_BOTH) {
                skipped += src.path + " (sumber = tujuan)"; return
            }
            if (src.isDirectory) {
                val dir = if (wanted.exists() && conflict == Conflict.KEEP_BOTH) freeName(wanted) else wanted
                if (!dir.isDirectory && !dir.mkdirs()) { failed += "${src.path}: gagal buat folder"; return }
                val children = src.listFiles() ?: run { failed += "${src.path}: tidak bisa dibaca"; return }
                for (c in children) visit(c, File(dir, c.name))
                if (move) src.delete() // hanya berhasil jika sudah kosong
                return
            }
            var target = wanted
            if (target.exists()) when (conflict) {
                Conflict.SKIP -> { skipped += src.path; meter.add(src.length(), src.name); return }
                Conflict.KEEP_BOTH -> target = freeName(target)
                Conflict.OVERWRITE -> if (target.isDirectory) { failed += "${src.path}: tujuan adalah folder"; return }
            }
            try {
                if (move && tryFastRename(src, target, conflict)) {
                    meter.add(src.length(), src.name)
                    ok++
                } else {
                    copyFile(src, target, meter)
                    if (move && !src.delete()) failed += src.path + " (tersalin, gagal hapus sumber)" else ok++
                }
            } catch (e: IOException) {
                failed += "${src.path}: ${e.message}"
            } catch (e: SecurityException) {
                failed += "${src.path}: izin ditolak (${e.message})"
            }
        }

        for (s in sources) {
            checkCancel()
            val sCanon = runCatching { s.canonicalPath }.getOrDefault(s.absolutePath)
            if (s.isDirectory && destPath.startsWith(sCanon + File.separator)) {
                failed += s.path + " (tujuan ada di dalam sumber)"
                continue
            }
            visit(s, File(destDir, s.name))
        }
        meter.finish(sources.lastOrNull()?.name ?: "")
        OpResult(ok, skipped, failed)
    }

    private fun tryFastRename(src: File, target: File, conflict: Conflict): Boolean {
        if (target.exists()) {
            if (conflict != Conflict.OVERWRITE || target.isDirectory) return false
            // Gunakan salin+atomicReplace agar file lama tidak hilang jika renameTo gagal lintas partisi
            return false
        }
        return runCatching { src.renameTo(target) }.getOrDefault(false)
    }

    private suspend fun copyFile(src: File, target: File, meter: Meter) {
        checkFreeSpace(target.parentFile, src.length())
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
        val visited = HashSet<String>()
        suspend fun visit(f: File) {
            checkCancel()
            val isSym = isLink(f)
            if (!isSym && f.isDirectory) {
                val canon = runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
                if (visited.add(canon)) {
                    f.listFiles()?.forEach { visit(it) }
                }
            }
            val deleted = runCatching { f.delete() }.getOrDefault(false)
            if (deleted) ok++ else failed += "${f.path} (tidak bisa dihapus, cek izin/SAF)"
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

    private suspend fun sizeOf(f: File, visited: MutableSet<String>): Long {
        checkCancel()
        if (isLink(f)) return 0
        if (!f.isDirectory) return maxOf(0L, f.length())
        val canon = runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
        if (!visited.add(canon)) return 0
        var sum = 0L
        f.listFiles()?.forEach { sum += sizeOf(it, visited) }
        return sum
    }

    private fun freeName(f: File): File {
        val dot = f.name.lastIndexOf('.').takeIf { it > 0 && !f.isDirectory } ?: f.name.length
        val base = f.name.substring(0, dot)
        val ext = f.name.substring(dot)
        for (i in 1..100_000) {
            val c = File(f.parentFile, "$base ($i)$ext")
            if (!c.exists()) return c
        }
        return File(f.parentFile, "$base (${System.currentTimeMillis()})$ext")
    }
}
