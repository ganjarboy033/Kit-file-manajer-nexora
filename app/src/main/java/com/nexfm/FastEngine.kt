package com.nexfm

import android.system.Os
import android.system.OsConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Engine I/O paralel & zero-copy terinspirasi MP-Manager:
 * - Listing cepat via Os.lstat + dir.list() tanpa overhead berulang
 * - Penghitungan ukuran, jumlah file & folder multi-thread dengan pembaruan progres live
 * - Penyalinan file lokal memakai FileChannel.transferTo (zero-copy chunk 4 MB) + fallback buffer 256 KB
 * - Penyalinan & penghapusan batch paralel di Dispatchers.IO
 */
object FastEngine {
    private const val CHANNEL_CHUNK = 4L * 1024L * 1024L
    private const val STREAM_BUF = 256 * 1024

    data class MeasureStats(
        val bytes: Long,
        val files: Int,
        val folders: Int,
    )

    data class CopyTask(
        val src: File,
        val dst: File,
        val isDir: Boolean,
        val size: Long,
    )

    fun listDirectoryFast(
        dir: File,
        showHidden: Boolean,
        includeChildCount: Boolean,
        saf: SafBridge,
    ): List<FileItem> {
        val names = dir.list()
        if (names != null) {
            val out = ArrayList<FileItem>(names.size)
            for (name in names) {
                if (!showHidden && name.startsWith(".")) continue
                val f = File(dir, name)
                var isDir = false
                var size = 0L
                var time = 0L
                try {
                    val st = Os.lstat(f.path)
                    val mode = st.st_mode
                    if (OsConstants.S_ISLNK(mode)) {
                        val targetSt = runCatching { Os.stat(f.path) }.getOrNull()
                        if (targetSt != null) {
                            isDir = OsConstants.S_ISDIR(targetSt.st_mode)
                            size = if (isDir) 0L else targetSt.st_size
                            time = targetSt.st_mtime * 1000L
                        } else {
                            isDir = f.isDirectory
                            size = if (isDir) 0L else f.length()
                            time = f.lastModified()
                        }
                    } else {
                        isDir = OsConstants.S_ISDIR(mode)
                        size = if (isDir) 0L else st.st_size
                        time = st.st_mtime * 1000L
                    }
                } catch (_: Throwable) {
                    isDir = f.isDirectory
                    size = if (isDir) 0L else f.length()
                    time = f.lastModified()
                }
                val count = if (isDir && includeChildCount) f.list()?.size ?: -1 else -1
                out += FileItem(
                    name = name,
                    file = f,
                    dir = isDir,
                    size = size,
                    time = time,
                    childCount = count,
                )
            }
            return out
        }
        return saf.listViaSaf(dir, showHidden) ?: emptyList()
    }

    suspend fun measureParallel(
        roots: List<File>,
        cancelFlag: AtomicBoolean,
        onTick: ((MeasureStats) -> Unit)? = null,
    ): MeasureStats = coroutineScope {
        val totalBytes = AtomicLong(0L)
        val totalFiles = AtomicInteger(0)
        val totalFolders = AtomicInteger(0)
        val pending = AtomicInteger(0)
        val visited = ConcurrentHashMap.newKeySet<String>()
        val channel = Channel<File>(Channel.UNLIMITED)

        for (r in roots) {
            if (cancelFlag.get()) throw IOException("Dibatalkan")
            if (r.isDirectory) {
                totalFolders.incrementAndGet()
                pending.incrementAndGet()
                channel.trySend(r)
            } else if (r.exists()) {
                totalFiles.incrementAndGet()
                totalBytes.addAndGet(maxOf(0L, r.length()))
            }
        }
        if (pending.get() == 0) {
            channel.close()
        }

        val ticker = if (onTick != null) {
            launch(Dispatchers.Main) {
                while (isActive && !cancelFlag.get() && pending.get() > 0) {
                    onTick(MeasureStats(totalBytes.get(), totalFiles.get(), totalFolders.get()))
                    delay(110L)
                }
            }
        } else null

        val workers = if (pending.get() > 0) {
            val count = Runtime.getRuntime().availableProcessors().coerceIn(4, 8)
            List(count) {
                launch(Dispatchers.IO) {
                    for (dir in channel) {
                        if (!cancelFlag.get()) {
                            val canon = runCatching { dir.canonicalPath }.getOrElse { dir.absolutePath }
                            if (visited.add(canon)) {
                                val names = dir.list()
                                if (names != null) {
                                    for (name in names) {
                                        if (cancelFlag.get()) break
                                        val child = File(dir, name)
                                        try {
                                            val st = Os.lstat(child.path)
                                            val mode = st.st_mode
                                            if (OsConstants.S_ISLNK(mode)) continue
                                            if (OsConstants.S_ISDIR(mode)) {
                                                totalFolders.incrementAndGet()
                                                pending.incrementAndGet()
                                                channel.trySend(child)
                                            } else {
                                                totalFiles.incrementAndGet()
                                                totalBytes.addAndGet(maxOf(0L, st.st_size))
                                            }
                                        } catch (_: Throwable) {
                                            if (child.isDirectory) {
                                                totalFolders.incrementAndGet()
                                                pending.incrementAndGet()
                                                channel.trySend(child)
                                            } else {
                                                totalFiles.incrementAndGet()
                                                totalBytes.addAndGet(maxOf(0L, child.length()))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (pending.decrementAndGet() <= 0) channel.close()
                    }
                }
            }
        } else emptyList()

        workers.forEach { it.join() }
        ticker?.cancel()
        if (cancelFlag.get()) throw IOException("Dibatalkan")
        MeasureStats(totalBytes.get(), totalFiles.get(), totalFolders.get())
    }

    suspend fun analyzeEntriesParallel(
        children: List<File>,
        cancelFlag: AtomicBoolean,
        onPartial: suspend (entries: List<SizeEntry>, done: Int, total: Int, currentName: String) -> Unit,
    ): List<SizeEntry> = coroutineScope {
        val results = ConcurrentLinkedQueue<SizeEntry>()
        val queue = Channel<File>(Channel.UNLIMITED)
        children.forEach { queue.trySend(it) }
        queue.close()

        val done = AtomicInteger(0)
        val total = children.size
        val activeName = java.util.concurrent.atomic.AtomicReference(children.firstOrNull()?.name ?: "")
        val ticker = launch(Dispatchers.Main) {
            while (isActive && !cancelFlag.get() && done.get() < total) {
                onPartial(results.toList().sortedByDescending { it.bytes }, done.get(), total, activeName.get())
                delay(120L)
            }
        }

        val workerCount = Runtime.getRuntime().availableProcessors().coerceIn(3, 6)
        val workers = List(workerCount) {
            launch(Dispatchers.IO) {
                for (entry in queue) {
                    if (cancelFlag.get()) break
                    activeName.set(entry.name)
                    if (entry.isDirectory) {
                        val st = measureParallel(listOf(entry), cancelFlag)
                        results.add(SizeEntry(entry, st.bytes, st.files, st.folders))
                    } else {
                        results.add(SizeEntry(entry, maxOf(0L, entry.length()), 1, 0))
                    }
                    done.incrementAndGet()
                }
            }
        }
        workers.forEach { it.join() }
        ticker.cancel()
        if (cancelFlag.get()) throw IOException("Dibatalkan")
        results.toList().sortedByDescending { it.bytes }
    }

    fun collectCopyPlan(
        src: File,
        dst: File,
        saf: SafBridge,
        cancelFlag: AtomicBoolean,
        dirsOut: MutableList<File>,
        filesOut: MutableList<CopyTask>,
        onCounted: (Int, Int, Long) -> Unit,
        bytesAcc: AtomicLong,
        foldersAcc: AtomicInteger,
        filesAcc: AtomicInteger,
    ) {
        if (cancelFlag.get()) throw IOException("Dibatalkan")
        if (src.isDirectory) {
            foldersAcc.incrementAndGet()
            dirsOut += dst
            onCounted(filesAcc.get(), foldersAcc.get(), bytesAcc.get())
            val fs = src.listFiles()
            if (fs != null) {
                for (child in fs) {
                    collectCopyPlan(child, File(dst, child.name), saf, cancelFlag, dirsOut, filesOut, onCounted, bytesAcc, foldersAcc, filesAcc)
                }
            } else {
                val safItems = saf.listViaSaf(src, true) ?: throw IOException("Tidak bisa membaca ${src.name}")
                for (item in safItems) {
                    val child = item.file ?: continue
                    collectCopyPlan(child, File(dst, child.name), saf, cancelFlag, dirsOut, filesOut, onCounted, bytesAcc, foldersAcc, filesAcc)
                }
            }
        } else {
            val len = maxOf(0L, src.length())
            filesAcc.incrementAndGet()
            bytesAcc.addAndGet(len)
            filesOut += CopyTask(src, dst, isDir = false, size = len)
            onCounted(filesAcc.get(), foldersAcc.get(), bytesAcc.get())
        }
    }

    fun copySingleFileFast(
        src: File,
        dst: File,
        saf: SafBridge,
        cancelFlag: AtomicBoolean,
        onBytes: (Long) -> Unit,
    ) {
        if (cancelFlag.get()) throw IOException("Dibatalkan")
        dst.parentFile?.let { if (!it.exists()) saf.mkdir(it) }
        var done = false
        try {
            if (src.canRead() && (dst.parentFile?.canWrite() == true || saf.resolveDocument(dst) == null)) {
                try {
                    FileInputStream(src).channel.use { srcCh ->
                        FileOutputStream(dst).channel.use { dstCh ->
                            val size = srcCh.size()
                            var pos = 0L
                            while (pos < size) {
                                if (cancelFlag.get()) throw IOException("Dibatalkan")
                                val count = minOf(CHANNEL_CHUNK, size - pos)
                                val transferred = srcCh.transferTo(pos, count, dstCh)
                                if (transferred <= 0L) break
                                pos += transferred
                                onBytes(transferred)
                            }
                            done = true
                            return
                        }
                    }
                } catch (e: IOException) {
                    if (cancelFlag.get()) throw e
                    // Fallback to SAF / buffered streams
                }
            }

            saf.openInput(src).use { inp ->
                saf.openOutput(dst).use { os ->
                    val buf = ByteArray(STREAM_BUF)
                    while (true) {
                        if (cancelFlag.get()) throw IOException("Dibatalkan")
                        val n = inp.read(buf)
                        if (n <= 0) break
                        os.write(buf, 0, n)
                        onBytes(n.toLong())
                    }
                    done = true
                }
            }
        } finally {
            if (!done) saf.delete(dst)
        }
    }

    fun copyStreamFast(
        inp: java.io.InputStream,
        dst: File,
        saf: SafBridge,
        cancelFlag: AtomicBoolean,
        onBytes: (Long) -> Unit = {},
    ) {
        var done = false
        try {
            saf.openOutput(dst).use { os ->
                val buf = ByteArray(STREAM_BUF)
                while (true) {
                    if (cancelFlag.get()) throw IOException("Dibatalkan")
                    val n = inp.read(buf)
                    if (n <= 0) break
                    os.write(buf, 0, n)
                    onBytes(n.toLong())
                }
                done = true
            }
        } finally {
            if (!done) saf.delete(dst)
        }
    }

    fun readFileMagicAndType(f: File): String {
        if (!f.exists()) return "Tidak ditemukan"
        if (f.isDirectory) return "Direktori"
        val head = ByteArray(16)
        val n = runCatching { FileInputStream(f).use { it.read(head) } }.getOrDefault(0)
        if (n <= 0) return "File kosong (0 B)"
        return when {
            n >= 4 && head[0] == 0x50.toByte() && head[1] == 0x4B.toByte() -> "ZIP / APK / JAR Archive (PK)"
            n >= 4 && head[0] == 0x7F.toByte() && head[1] == 'E'.code.toByte() && head[2] == 'L'.code.toByte() && head[3] == 'F'.code.toByte() -> "ELF Native Binary (.so/executable)"
            n >= 4 && head[0] == 'd'.code.toByte() && head[1] == 'e'.code.toByte() && head[2] == 'x'.code.toByte() -> "Android DEX Bytecode"
            n >= 4 && head[0] == '%'.code.toByte() && head[1] == 'P'.code.toByte() && head[2] == 'D'.code.toByte() && head[3] == 'F'.code.toByte() -> "PDF Document (%PDF)"
            n >= 6 && String(head, 0, 6) == "SQLite" -> "SQLite 3 Database"
            n >= 4 && head[0] == 0x89.toByte() && head[1] == 'P'.code.toByte() && head[2] == 'N'.code.toByte() && head[3] == 'G'.code.toByte() -> "PNG Image"
            n >= 3 && head[0] == 0xFF.toByte() && head[1] == 0xD8.toByte() && head[2] == 0xFF.toByte() -> "JPEG Image"
            n >= 4 && head[0] == 0x52.toByte() && head[1] == 'I'.code.toByte() && head[2] == 'F'.code.toByte() -> "RIFF Media (WEBP/WAV/AVI)"
            n >= 4 && head[0] == 'O'.code.toByte() && head[1] == 'g'.code.toByte() && head[2] == 'g'.code.toByte() -> "Ogg Media"
            n >= 4 && head[0] == 0x03.toByte() && head[1] == 0x00.toByte() && head[2] == 0x08.toByte() -> "Android Binary XML (AXML)"
            n >= 4 && head[0] == 0x02.toByte() && head[1] == 0x00.toByte() && head[2] == 0x0C.toByte() -> "Android Resource Table (ARSC)"
            else -> {
                val printable = head.take(n).count { b ->
                    val c = b.toInt() and 0xFF
                    c == 9 || c == 10 || c == 13 || (c in 32..126) || c >= 0x80
                }
                if (printable * 10 >= n * 8) "Teks / UTF-8 (${Prov.mime(f.name)})"
                else "Biner (${Prov.mime(f.name)})"
            }
        }
    }

    fun formatPerms(f: File): String = try {
        val st = Os.lstat(f.path)
        val m = st.st_mode
        val bits = intArrayOf(
            OsConstants.S_IRUSR, OsConstants.S_IWUSR, OsConstants.S_IXUSR,
            OsConstants.S_IRGRP, OsConstants.S_IWGRP, OsConstants.S_IXGRP,
            OsConstants.S_IROTH, OsConstants.S_IWOTH, OsConstants.S_IXOTH,
        )
        val chars = "rwxrwxrwx"
        val rwx = buildString {
            append(if (OsConstants.S_ISDIR(m)) 'd' else if (OsConstants.S_ISLNK(m)) 'l' else '-')
            for (i in bits.indices) append(if ((m and bits[i]) != 0) chars[i] else '-')
        }
        val octal = Integer.toOctalString(m and 0b111111111).padStart(3, '0')
        "$rwx ($octal)"
    } catch (_: Throwable) {
        buildString {
            append(if (f.canRead()) 'r' else '-')
            append(if (f.canWrite()) 'w' else '-')
            append(if (f.canExecute()) 'x' else '-')
        }
    }
}
