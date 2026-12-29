package com.nexfm.archive

import kotlinx.coroutines.ensureActive
import net.lingala.zip4j.ZipFile
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.CompressorStreamFactory
import java.io.*
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel
import kotlin.coroutines.coroutineContext

/**
 * InputStream gabungan untuk membaca split archive (.001, .002, ...) secara LAZY
 * tanpa pernah menyalin ulang atau menggabungkan file fisik ke cache.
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
            cur?.close(); cur = null; idx++
        }
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        while (true) {
            val s = currentStream() ?: return -1
            val r = s.read(b, off, len)
            if (r != -1) return r
            cur?.close(); cur = null; idx++
        }
    }

    override fun close() {
        cur?.close(); cur = null
    }
}

/**
 * SeekableByteChannel virtual untuk membaca arsip split (.001, .002, ...) langsung di tempat
 * (khususnya format zip/7z yang butuh random-access ke Central Directory).
 */
class MultiVolumeSeekableChannel(private val parts: List<File>) : SeekableByteChannel {
    private val sizes = LongArray(parts.size) { parts[it].length() }
    private val offsets = LongArray(parts.size).also { arr ->
        var sum = 0L
        for (i in sizes.indices) { arr[i] = sum; sum += sizes[i] }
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
        var lo = 0; var hi = parts.size - 1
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
        pos = newPosition.coerceIn(0L, totalSize); return this
    }
    override fun size(): Long = totalSize
    override fun truncate(size: Long): SeekableByteChannel = throw UnsupportedOperationException("Read-only")
    override fun isOpen(): Boolean = open
    override fun close() {
        open = false
        activeRaf?.close(); activeRaf = null; activeIndex = -1
    }
}

object ArchiveEngine {
    private val rawPart = Regex("""(.+)\.(\d{3})""")

    data class ResolvedParts(
        val parts: List<File>,
        val baseName: String,
        val missing: List<String>
    )

    /** Deteksi seluruh urutan part .001, .002, ... di folder yang sama (LAZY, tanpa copy ke cache). */
    fun resolveParts(src: File): ResolvedParts {
        val m = rawPart.matchEntire(src.name) ?: return ResolvedParts(listOf(src), src.name, emptyList())
        val base = m.groupValues[1]
        val found = src.parentFile?.listFiles().orEmpty().mapNotNull { f ->
            rawPart.matchEntire(f.name)?.takeIf { it.groupValues[1] == base }?.let { it.groupValues[2].toInt() to f }
        }.toMap()
        val max = found.keys.maxOrNull() ?: 1
        val missing = (1..max).filter { it !in found }.map { "$base.%03d".format(it) }
        val ordered = (1..max).mapNotNull { found[it] }
        return ResolvedParts(ordered, base, missing)
    }

    /** Lazy walk isi arsip: hanya baca header/index terlebih dahulu; stream baru dibuka saat dibutuhkan. */
    fun walk(src: File, password: CharArray?, visit: (ArcEntry, () -> InputStream) -> Unit) {
        val resolved = resolveParts(src)
        val n = resolved.baseName.lowercase()
        when {
            n.endsWith(".zip") || n.endsWith(".apk") || n.endsWith(".jar") -> {
                val targetFile = resolved.parts.firstOrNull() ?: src
                ZipFile(targetFile, password).use { z ->
                    z.fileHeaders.forEach { h ->
                        visit(ArcEntry(h.fileName, h.isDirectory, h.uncompressedSize, h.isEncrypted)) {
                            z.getInputStream(h)
                        }
                    }
                }
            }
            n.endsWith(".7z") -> {
                val channel = if (resolved.parts.size > 1) MultiVolumeSeekableChannel(resolved.parts)
                else RandomAccessFile(src, "r").channel
                val b = SevenZFile.builder().setSeekableByteChannel(channel)
                if (password != null && password.isNotEmpty()) b.setPassword(password)
                b.get().use { z ->
                    z.entries.forEach { e ->
                        visit(ArcEntry(e.name, e.isDirectory, e.size)) {
                            if (e.hasStream()) z.getInputStream(e) else ByteArrayInputStream(ByteArray(0))
                        }
                    }
                }
            }
            else -> {
                val raw = BufferedInputStream(MultiVolumeInputStream(resolved.parts))
                val factory = CompressorStreamFactory()
                val codec = when {
                    n.endsWith(".tar") -> null
                    n.endsWith(".tar.gz") -> "gz"
                    n.endsWith(".tar.bz2") -> "bzip2"
                    n.endsWith(".tar.xz") -> "xz"
                    n.endsWith(".tar.lz4") -> "lz4-framed"
                    n.endsWith(".tar.zstd") -> "zstd"
                    else -> throw IOException("Format arsip belum didukung: ${resolved.baseName}")
                }
                val decompressed = if (codec != null) factory.createCompressorInputStream(codec, raw) else raw
                TarArchiveInputStream(decompressed).use { tar ->
                    while (true) {
                        val e = tar.nextEntry ?: break
                        visit(ArcEntry(e.name, e.isDirectory, e.size)) { tar }
                    }
                }
            }
        }
    }

    /** Uji integritas arsip dengan support real-time cancellation (coroutine) dan progress per byte. */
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

        runCatching {
            walk(src, password) { entry, openStream ->
                coroutineContext.ensureActive()
                if (!entry.isDir) {
                    files++
                    totalBytes += entry.size
                    runCatching {
                        openStream().use { ins ->
                            while (true) {
                                coroutineContext.ensureActive()
                                val r = ins.read(buf)
                                if (r == -1) break
                                readSoFar += r
                                onProgress(((readSoFar * 100L) / estimatedTotal).toInt().coerceIn(0, 99))
                            }
                        }
                    }.onFailure { ex ->
                        errors.add("${entry.path}: ${ex.message ?: "Korup / CRC mismatch"}")
                    }
                }
            }
        }.onFailure { ex ->
            errors.add(ex.message ?: "Gagal membaca struktur arsip")
        }
        onProgress(100)
        return TestReport(
            type = resolved.baseName.substringAfterLast('.'),
            files = files,
            volumes = resolved.parts.size,
            bytes = totalBytes,
            errors = errors
        )
    }
}
