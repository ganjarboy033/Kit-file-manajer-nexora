package com.nexfm.archive

import kotlinx.coroutines.ensureActive
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.CompressorStreamFactory
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel
import com.nexfm.engine.atomicReplace
import com.nexfm.engine.checkFreeSpace
import com.nexfm.engine.tempBeside
import java.util.Locale
import kotlin.coroutines.coroutineContext

/**
 * InputStream gabungan untuk membaca split archive (.001, .002, ...) secara LAZY
 * tanpa menyalin ulang atau menggabungkan file fisik ke cache.
 */
class MultiVolumeInputStream(private val parts: List<File>) : InputStream() {
    private var idx = 0
    private var cur: FileInputStream? = null

    private fun currentStream(): InputStream? {
        while (idx < parts.size) {
            if (cur == null) cur = FileInputStream(parts[idx])
            return cur
        }
        return null
    }

    override fun read(): Int {
        while (true) {
            val s = currentStream() ?: return -1
            val b = s.read()
            if (b != -1) return b
            cur?.close()
            cur = null
            idx++
        }
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        while (true) {
            val s = currentStream() ?: return -1
            val r = s.read(b, off, len)
            if (r != -1) return r
            cur?.close()
            cur = null
            idx++
        }
    }

    override fun close() {
        cur?.close()
        cur = null
    }
}

/**
 * SeekableByteChannel virtual untuk membaca arsip split (.001, .002, ...) langsung di tempat
 * (khususnya format zip/7z yang membutuhkan random-access ke Central Directory).
 */
class MultiVolumeSeekableChannel(private val parts: List<File>) : SeekableByteChannel {
    private val sizes = LongArray(parts.size) { parts[it].length() }
    private val offsets = LongArray(parts.size).also { arr ->
        var sum = 0L
        for (i in sizes.indices) {
            arr[i] = sum
            sum += sizes[i]
        }
    }
    private val totalSize = if (sizes.isEmpty()) 0L else offsets.last() + sizes.last()
    private var pos = 0L
    private var open = true

    private var activeIndex = -1
    private var activeRaf: RandomAccessFile? = null

    private fun rafFor(index: Int): RandomAccessFile {
        if (activeIndex != index || activeRaf == null) {
            activeRaf?.close()
            activeRaf = RandomAccessFile(parts[index], "r")
            activeIndex = index
        }
        return activeRaf!!
    }

    private fun partIndexAt(globalPos: Long): Int {
        var lo = 0
        var hi = parts.size - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val start = offsets[mid]
            val end = start + sizes[mid]
            when {
                globalPos < start -> hi = mid - 1
                globalPos >= end -> lo = mid + 1
                else -> return mid
            }
        }
        return parts.size
    }

    override fun read(dst: ByteBuffer): Int {
        if (!open) throw IOException("Channel closed")
        if (pos >= totalSize) return -1
        var totalRead = 0
        while (dst.hasRemaining() && pos < totalSize) {
            val idx = partIndexAt(pos)
            if (idx >= parts.size) break
            val localPos = pos - offsets[idx]
            val avail = (sizes[idx] - localPos).coerceAtMost(dst.remaining().toLong()).toInt()
            if (avail <= 0) break
            val buf = ByteArray(avail)
            val raf = rafFor(idx)
            raf.seek(localPos)
            val r = raf.read(buf, 0, avail)
            if (r <= 0) break
            dst.put(buf, 0, r)
            pos += r
            totalRead += r
        }
        return if (totalRead == 0) -1 else totalRead
    }

    override fun write(src: ByteBuffer): Int = throw UnsupportedOperationException("Read-only")
    override fun position(): Long = pos
    override fun position(newPosition: Long): SeekableByteChannel {
        pos = newPosition.coerceIn(0L, totalSize)
        return this
    }

    override fun size(): Long = totalSize
    override fun truncate(size: Long): SeekableByteChannel = throw UnsupportedOperationException("Read-only")
    override fun isOpen(): Boolean = open

    override fun close() {
        open = false
        activeRaf?.close()
        activeRaf = null
        activeIndex = -1
    }
}

object ArchiveEngine {
    private val rawPart = Regex("""(.+)\.(\d{3})""")

    data class ResolvedParts(
        val parts: List<File>,
        val baseName: String,
        val missing: List<String>,
    )

    fun isSupportedArchive(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        val base = rawPart.matchEntire(lower)?.groupValues?.get(1) ?: lower
        return base.endsWith(".zip") ||
            base.endsWith(".apk") ||
            base.endsWith(".apks") ||
            base.endsWith(".apkm") ||
            base.endsWith(".xapk") ||
            base.endsWith(".jar") ||
            base.endsWith(".aar") ||
            base.endsWith(".epub") ||
            base.endsWith(".docx") ||
            base.endsWith(".cbz") ||
            base.endsWith(".zip.mp4") ||
            base.endsWith(".7z") ||
            base.endsWith(".tar") ||
            base.endsWith(".tar.gz") ||
            base.endsWith(".tgz") ||
            base.endsWith(".tar.bz2") ||
            base.endsWith(".tbz2") ||
            base.endsWith(".tar.xz") ||
            base.endsWith(".txz") ||
            base.endsWith(".tar.lz4") ||
            base.endsWith(".tar.zstd")
    }

    fun isRawSplitPart(name: String): Boolean {
        val m = rawPart.matchEntire(name) ?: return false
        return isSupportedArchive(m.groupValues[1])
    }

    fun isPasswordRequiredError(ex: Throwable): Boolean {
        val msg = ex.message.orEmpty().lowercase(Locale.ROOT)
        return (ex is ZipException && (
            ex.type == ZipException.Type.WRONG_PASSWORD ||
                msg.contains("password") ||
                msg.contains("wrong")
            )) ||
            msg.contains("password") ||
            msg.contains("encrypted") ||
            msg.contains("cannot read encrypted")
    }

    private fun isSafeChild(child: File, root: File): Boolean = runCatching {
        val rootPath = root.canonicalPath
        val childPath = child.canonicalPath
        childPath == rootPath || childPath.startsWith(rootPath + File.separator)
    }.getOrDefault(false)

    /** Deteksi seluruh urutan part .001, .002, ... di folder yang sama (LAZY, tanpa copy ke cache). */
    fun resolveParts(src: File): ResolvedParts {
        val m = rawPart.matchEntire(src.name) ?: return ResolvedParts(listOf(src), src.name, emptyList())
        val base = m.groupValues[1]
        val found = src.parentFile?.listFiles().orEmpty().mapNotNull { f ->
            rawPart.matchEntire(f.name)
                ?.takeIf { it.groupValues[1].equals(base, ignoreCase = true) }
                ?.let { it.groupValues[2].toInt() to f }
        }.toMap()
        if (found.isEmpty()) return ResolvedParts(listOf(src), base, emptyList())
        val max = found.keys.maxOrNull() ?: 1
        val missing = (1..max).filter { it !in found }.map { String.format(Locale.ROOT, "%s.%03d", base, it) }
        val ordered = (1..max).mapNotNull { found[it] }
        return ResolvedParts(ordered, base, missing)
    }

    private fun isZipLike(nameLower: String): Boolean =
        nameLower.endsWith(".zip") ||
            nameLower.endsWith(".apk") ||
            nameLower.endsWith(".apks") ||
            nameLower.endsWith(".apkm") ||
            nameLower.endsWith(".xapk") ||
            nameLower.endsWith(".jar") ||
            nameLower.endsWith(".aar") ||
            nameLower.endsWith(".epub") ||
            nameLower.endsWith(".docx") ||
            nameLower.endsWith(".cbz") ||
            nameLower.endsWith(".zip.mp4")

    /**
     * Lazy walk isi arsip: hanya membaca header/index terlebih dahulu;
     * stream dibuka saat dibutuhkan. Mendukung ZIP, split .zip.001, 7z, dan TAR(.gz/.bz2/.xz/.lz4/.zstd).
     */
    fun walk(src: File, password: CharArray?, visit: (ArcEntry, () -> InputStream) -> Unit) {
        val resolved = resolveParts(src)
        if (resolved.missing.isNotEmpty()) {
            throw IOException("Volume hilang: ${resolved.missing.joinToString(", ")}")
        }
        val n = resolved.baseName.lowercase(Locale.ROOT)
        val isSplitRaw = resolved.parts.size > 1 || rawPart.matches(src.name)

        when {
            isZipLike(n) && isSplitRaw -> {
                // Lazy read split .zip.001 tanpa menyalin/menggabung file fisik ke cache
                MultiVolumeSeekableChannel(resolved.parts).use { channel ->
                    org.apache.commons.compress.archivers.zip.ZipFile.builder()
                        .setSeekableByteChannel(channel)
                        .get()
                        .use { z ->
                            val en = z.entries
                            while (en.hasMoreElements()) {
                                val e = en.nextElement()
                                val encrypted = e.generalPurposeBit.usesEncryption()
                                visit(ArcEntry(e.name, e.isDirectory, maxOf(0L, e.size), encrypted)) {
                                    z.getInputStream(e)
                                }
                            }
                        }
                }
            }
            isZipLike(n) -> {
                val targetFile = resolved.parts.firstOrNull() ?: src
                val cleanPass = password?.takeIf { it.isNotEmpty() }
                ZipFile(targetFile, cleanPass).use { z ->
                    z.fileHeaders.forEach { h ->
                        visit(ArcEntry(h.fileName, h.isDirectory, maxOf(0L, h.uncompressedSize), h.isEncrypted)) {
                            z.getInputStream(h)
                        }
                    }
                }
            }
            n.endsWith(".7z") -> {
                val channel: SeekableByteChannel = if (resolved.parts.size > 1) {
                    MultiVolumeSeekableChannel(resolved.parts)
                } else {
                    RandomAccessFile(resolved.parts.firstOrNull() ?: src, "r").channel
                }
                channel.use { ch ->
                    val b = SevenZFile.builder().setSeekableByteChannel(ch)
                    if (password != null && password.isNotEmpty()) b.setPassword(password)
                    b.get().use { z ->
                        z.entries.forEach { e ->
                            visit(ArcEntry(e.name, e.isDirectory, maxOf(0L, e.size))) {
                                if (e.hasStream()) z.getInputStream(e) else ByteArrayInputStream(ByteArray(0))
                            }
                        }
                    }
                }
            }
            else -> {
                val raw = BufferedInputStream(MultiVolumeInputStream(resolved.parts))
                val factory = CompressorStreamFactory()
                val codec = when {
                    n.endsWith(".tar") -> null
                    n.endsWith(".tar.gz") || n.endsWith(".tgz") -> "gz"
                    n.endsWith(".tar.bz2") || n.endsWith(".tbz2") -> "bzip2"
                    n.endsWith(".tar.xz") || n.endsWith(".txz") -> "xz"
                    n.endsWith(".tar.lz4") -> "lz4-framed"
                    n.endsWith(".tar.zstd") -> "zstd"
                    else -> throw IOException("Format arsip belum didukung: ${resolved.baseName}")
                }
                val decompressed = if (codec != null) factory.createCompressorInputStream(codec, raw) else raw
                TarArchiveInputStream(decompressed).use { tar ->
                    while (true) {
                        val e = tar.nextEntry ?: break
                        visit(ArcEntry(e.name, e.isDirectory, maxOf(0L, e.size))) { tar }
                    }
                }
            }
        }
    }

    /** Daftar seluruh entri tanpa mengekstrak isi (untuk lazy browsing di tab). */
    fun listEntries(src: File, password: CharArray? = null): List<ArcEntry> {
        val list = mutableListOf<ArcEntry>()
        walk(src, password) { entry, _ -> list.add(entry) }
        return list
    }

    /** Baca sebagian atau seluruh byte satu entri ke memori (untuk pratinjau cepat teks/gambar). */
    fun readEntryBytes(src: File, entryPath: String, password: CharArray? = null, maxBytes: Int = 512 * 1024): ByteArray {
        val norm = entryPath.trimStart('/')
        var result: ByteArray? = null
        walk(src, password) { entry, openStream ->
            if (result != null || entry.isDir) return@walk
            if (entry.path.trimStart('/') == norm) {
                val bos = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                openStream().use { ins ->
                    while (total < maxBytes) {
                        val toRead = minOf(buf.size, maxBytes - total)
                        val r = ins.read(buf, 0, toRead)
                        if (r <= 0) break
                        bos.write(buf, 0, r)
                        total += r
                    }
                }
                result = bos.toByteArray()
            }
        }
        return result ?: throw IOException("Entri tidak ditemukan: $entryPath")
    }

    /** Ekstrak satu file/folder dari arsip ke tujuan dengan proteksi Zip Slip dan tulis atomik. */
    fun extractEntryTo(src: File, entryPath: String, outFile: File, password: CharArray? = null) {
        val normBase = entryPath.replace('\\', '/').trimStart('/')
        if (normBase.contains("\u0000") || normBase.split('/').any { it == ".." }) {
            throw SecurityException("Path arsip tidak aman: $entryPath")
        }
        val isPrefix = normBase.isEmpty() || normBase.endsWith('/')
        var foundAny = false
        walk(src, password) { entry, openStream ->
            val eNorm = entry.path.replace('\\', '/').trimStart('/')
            if (isPrefix) {
                if (!eNorm.startsWith(normBase)) return@walk
                val rel = eNorm.removePrefix(normBase)
                if (rel.isEmpty()) return@walk
                val dest = File(outFile, rel)
                if (!isSafeChild(dest, outFile)) {
                    throw SecurityException("Path arsip tidak aman: ${entry.path}")
                }
                if (entry.isDir) {
                    dest.mkdirs()
                } else {
                    if (entry.size > 0L) checkFreeSpace(dest.parentFile, entry.size)
                    val tmp = tempBeside(dest)
                    try {
                        openStream().use { ins ->
                            FileOutputStream(tmp).use { fos ->
                                ins.copyTo(fos, 64 * 1024)
                                fos.fd.sync()
                            }
                        }
                        atomicReplace(tmp, dest)
                    } finally {
                        tmp.delete()
                    }
                }
                foundAny = true
            } else if (eNorm == normBase && !entry.isDir) {
                if (entry.size > 0L) checkFreeSpace(outFile.parentFile, entry.size)
                val tmp = tempBeside(outFile)
                try {
                    openStream().use { ins ->
                        FileOutputStream(tmp).use { fos ->
                            ins.copyTo(fos, 64 * 1024)
                            fos.fd.sync()
                        }
                    }
                    atomicReplace(tmp, outFile)
                } finally {
                    tmp.delete()
                }
                foundAny = true
            }
        }
        if (!foundAny) throw IOException("Entri tidak ditemukan: $entryPath")
    }

    /** Uji integritas arsip dengan dukungan pembatalan real-time dan progres per byte. */
    suspend fun testArchive(src: File, password: CharArray?, onProgress: (Int) -> Unit): TestReport {
        val resolved = resolveParts(src)
        val errors = mutableListOf<String>()
        if (resolved.missing.isNotEmpty()) {
            resolved.missing.forEach { errors.add("Volume hilang: $it") }
            return TestReport(resolved.baseName.substringAfterLast('.'), 0, resolved.parts.size, 0L, errors)
        }
        var files = 0
        var totalBytes = 0L
        val estimatedTotal = resolved.parts.sumOf { it.length() }.coerceAtLeast(1L)
        var readSoFar = 0L
        val buf = ByteArray(64 * 1024)

        val jobContext = coroutineContext
        runCatching {
            walk(src, password) { entry, openStream ->
                jobContext.ensureActive()
                if (!entry.isDir) {
                    files++
                    totalBytes += maxOf(0L, entry.size)
                    runCatching {
                        openStream().use { ins ->
                            while (true) {
                                jobContext.ensureActive()
                                val r = ins.read(buf)
                                if (r == -1) break
                                readSoFar += r
                                onProgress(((readSoFar * 100L) / estimatedTotal).toInt().coerceIn(0, 99))
                            }
                        }
                    }.onFailure { ex ->
                        if (ex is kotlinx.coroutines.CancellationException) throw ex
                        errors.add("${entry.path}: ${ex.message ?: "Korup / CRC mismatch"}")
                    }
                }
            }
        }.onFailure { ex ->
            if (ex is kotlinx.coroutines.CancellationException) throw ex
            errors.add(ex.message ?: "Gagal membaca struktur arsip")
        }
        onProgress(100)
        return TestReport(
            type = resolved.baseName.substringAfterLast('.'),
            files = files,
            volumes = resolved.parts.size,
            bytes = totalBytes,
            errors = errors,
        )
    }
}
