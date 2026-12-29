package com.nexfm.archive

import kotlinx.coroutines.ensureActive
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.CompressorStreamFactory
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import kotlin.coroutines.coroutineContext

private data class ArcItem(val file: File, val relPath: String)

object ArchiveCreator {
    fun validate(o: CreateOptions): String? = when {
        o.name.isBlank() || '/' in o.name || '\\' in o.name -> "Nama arsip tidak valid"
        o.sources.isEmpty() -> "Pilih minimal satu file atau folder"
        o.password.isNotEmpty() && o.format != Format.ZIP && o.format != Format.SEVEN_Z ->
            "Format ${o.format.ext} tidak mendukung enkripsi password"
        o.password.isNotEmpty() && o.format == Format.ZIP && o.crypto == Crypto.AES192 ->
            "AES-192 tidak didukung zip4j; pilih AES-128, AES-256, atau ZipCrypto"
        o.password.isNotEmpty() && o.format == Format.SEVEN_Z && o.crypto != Crypto.AES256 ->
            "Format 7z hanya mendukung AES-256"
        o.solid && o.format == Format.SEVEN_Z ->
            "7z solid belum didukung library; matikan opsi solid"
        o.format == Format.SEVEN_Z ->
            "Pembuatan arsip 7z belum didukung library; gunakan ZIP atau TAR untuk menulis"
        o.level == Level.APK && o.format != Format.ZIP ->
            "Mode APK khusus format zip"
        o.volumeBytes > 0 && o.splitMode == SplitMode.INDEPENDENT && o.format != Format.ZIP ->
            "Arsip Mandiri khusus format zip"
        o.format == Format.TAR_LZ4 ->
            "Pembuatan TAR.LZ4 belum didukung; gunakan ZIP, TAR, TAR.GZ, TAR.BZ2, atau TAR.XZ"
        o.format == Format.TAR_ZSTD && runCatching { Class.forName("com.github.luben.zstd.Zstd") }.isFailure ->
            "Library zstd belum terpasang"
        else -> null
    }

    private fun collect(sources: List<File>): List<ArcItem> = sources.flatMap { root ->
        val abs = root.absoluteFile
        val baseParent = abs.parentFile ?: abs
        abs.walkTopDown().filter { it.isFile }
            .map { ArcItem(it, it.relativeTo(baseParent).invariantSeparatorsPath) }.toList()
    }

    /** Deteksi file tunggal yang lebih besar dari batas volume (untuk konfirmasi Arsip Mandiri). */
    fun oversizeFiles(o: CreateOptions): List<File> {
        if (o.volumeBytes <= 0 || o.splitMode != SplitMode.INDEPENDENT) return emptyList()
        return collect(o.sources).map { it.file }.filter { it.length() > o.volumeBytes }
    }

    /** Algoritma First-Fit Decreasing (FFD) agar jumlah part Arsip Mandiri sepadat mungkin. */
    private fun packIndependent(items: List<ArcItem>, maxBytes: Long): List<List<ArcItem>> {
        val sorted = items.sortedByDescending { it.file.length() }
        val bins = mutableListOf<Pair<Long, MutableList<ArcItem>>>()
        for (item in sorted) {
            val sz = item.file.length()
            val idx = bins.indexOfFirst { (used, _) -> used + sz <= maxBytes }
            if (idx >= 0) {
                val (used, list) = bins[idx]
                list.add(item)
                bins[idx] = (used + sz) to list
            } else {
                bins.add(sz to mutableListOf(item))
            }
        }
        return bins.map { it.second }
    }

    private fun zipParams(o: CreateOptions, relPath: String): ZipParameters = ZipParameters().apply {
        fileNameInZip = relPath
        compressionMethod = if (o.level == Level.STORE) CompressionMethod.STORE else CompressionMethod.DEFLATE
        compressionLevel = when (o.level) {
            Level.STORE -> CompressionLevel.NO_COMPRESSION
            Level.FASTEST -> CompressionLevel.FASTEST
            Level.FAST -> CompressionLevel.FAST
            Level.NORMAL -> CompressionLevel.NORMAL
            Level.MAX, Level.APK -> CompressionLevel.MAXIMUM
            Level.ULTRA -> CompressionLevel.ULTRA
        }
        if (o.password.isNotEmpty()) {
            isEncryptFiles = true
            encryptionMethod = when (o.crypto) {
                Crypto.ZIPCRYPTO -> EncryptionMethod.ZIP_STANDARD
                Crypto.AES128, Crypto.AES192, Crypto.AES256 -> EncryptionMethod.AES
            }
            aesKeyStrength = when (o.crypto) {
                Crypto.AES128 -> AesKeyStrength.KEY_STRENGTH_128
                Crypto.AES192 -> AesKeyStrength.KEY_STRENGTH_192
                else -> AesKeyStrength.KEY_STRENGTH_256
            }
        }
    }

    private suspend fun writeZip(
        out: File,
        items: List<ArcItem>,
        o: CreateOptions,
        onProgress: (Int) -> Unit,
    ) {
        val pass = if (o.password.isNotEmpty()) o.password.copyOf() else null
        try {
            ZipFile(out, pass).use { z ->
                items.forEachIndexed { idx, it ->
                    coroutineContext.ensureActive()
                    z.addFile(it.file, zipParams(o, it.relPath))
                    onProgress(((idx + 1) * 100) / items.size.coerceAtLeast(1))
                }
            }
        } finally {
            pass?.fill('\u0000')
        }
    }

    private suspend fun writeTar(
        out: File,
        items: List<ArcItem>,
        format: Format,
        onProgress: (Int) -> Unit,
    ) {
        val codec = when (format) {
            Format.TAR -> null
            Format.TAR_GZ -> "gz"
            Format.TAR_BZ2 -> "bzip2"
            Format.TAR_XZ -> "xz"
            else -> throw IllegalArgumentException("Format TAR tidak didukung: ${format.ext}")
        }
        BufferedOutputStream(FileOutputStream(out), 64 * 1024).use { bos ->
            val compOut = if (codec != null) {
                CompressorStreamFactory().createCompressorOutputStream(codec, bos)
            } else {
                bos
            }
            TarArchiveOutputStream(compOut).use { tar ->
                tar.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                tar.setBigNumberMode(TarArchiveOutputStream.BIGNUMBER_POSIX)
                val buf = ByteArray(64 * 1024)
                items.forEachIndexed { idx, item ->
                    coroutineContext.ensureActive()
                    val entry = TarArchiveEntry(item.file, item.relPath)
                    tar.putArchiveEntry(entry)
                    FileInputStream(item.file).use { fis ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val r = fis.read(buf)
                            if (r <= 0) break
                            tar.write(buf, 0, r)
                        }
                    }
                    tar.closeArchiveEntry()
                    onProgress(((idx + 1) * 100) / items.size.coerceAtLeast(1))
                }
                tar.finish()
            }
        }
    }

    private suspend fun splitRawFile(
        source: File,
        outDir: File,
        baseFileName: String,
        volumeBytes: Long,
        onProgress: (Int) -> Unit,
    ): List<File> {
        val total = source.length().coerceAtLeast(1L)
        val outputs = mutableListOf<File>()
        val buf = ByteArray(64 * 1024)
        var partIdx = 1
        var copiedTotal = 0L

        FileInputStream(source).use { fis ->
            var remaining = volumeBytes
            var curOut: FileOutputStream? = null
            try {
                while (true) {
                    coroutineContext.ensureActive()
                    if (curOut == null) {
                        val partFile = File(outDir, String.format(Locale.ROOT, "%s.%03d", baseFileName, partIdx))
                        outputs.add(partFile)
                        curOut = FileOutputStream(partFile)
                        remaining = volumeBytes
                    }
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val r = fis.read(buf, 0, toRead)
                    if (r == -1) break
                    curOut.write(buf, 0, r)
                    copiedTotal += r
                    remaining -= r
                    onProgress(((copiedTotal * 100L) / total).toInt().coerceIn(0, 99))
                    if (remaining <= 0L) {
                        curOut.close()
                        curOut = null
                        partIdx++
                    }
                }
            } finally {
                curOut?.close()
            }
        }
        onProgress(100)
        return outputs
    }

    suspend fun create(o: CreateOptions, onProgress: (Int) -> Unit): List<TestReport> {
        validate(o)?.let { throw IllegalArgumentException(it) }
        o.outDir.mkdirs()

        if (o.separate && o.sources.size > 1) {
            val allReports = mutableListOf<TestReport>()
            o.sources.forEachIndexed { i, src ->
                coroutineContext.ensureActive()
                val singleOpts = o.copy(
                    sources = listOf(src),
                    name = src.nameWithoutExtension.ifEmpty { "${o.name}_${i + 1}" },
                    separate = false,
                    deleteSources = false,
                )
                allReports.addAll(
                    create(singleOpts) { subPct ->
                        val totalPct = ((i * 100) + subPct) / o.sources.size
                        onProgress(totalPct.coerceIn(0, 100))
                    },
                )
            }
            if (o.deleteSources) {
                o.sources.forEach { if (it.isDirectory) it.deleteRecursively() else it.delete() }
            }
            return allReports
        }

        val items = collect(o.sources)
        if (items.isEmpty()) return emptyList()
        val outputs = mutableListOf<File>()
        val testTargets = mutableListOf<File>()

        when {
            o.volumeBytes > 0 && o.splitMode == SplitMode.INDEPENDENT -> {
                val bins = packIndependent(items, o.volumeBytes)
                bins.forEachIndexed { idx, binItems ->
                    coroutineContext.ensureActive()
                    val out = File(o.outDir, "${o.name}.part${idx + 1}.zip")
                    outputs.add(out)
                    testTargets.add(out)
                    writeZip(out, binItems, o) { subPct ->
                        onProgress((((idx * 100) + subPct) / bins.size).coerceIn(0, 100))
                    }
                }
            }
            o.volumeBytes > 0 && o.splitMode == SplitMode.RAW -> {
                val baseName = "${o.name}.${o.format.ext}"
                val tmp = File(o.outDir, ".$baseName.tmp_${System.currentTimeMillis()}")
                try {
                    if (o.format == Format.ZIP) {
                        writeZip(tmp, items, o) { p -> onProgress((p * 0.7f).toInt()) }
                    } else {
                        writeTar(tmp, items, o.format) { p -> onProgress((p * 0.7f).toInt()) }
                    }
                    val parts = splitRawFile(tmp, o.outDir, baseName, o.volumeBytes) { p ->
                        onProgress(70 + (p * 0.3f).toInt())
                    }
                    outputs.addAll(parts)
                    parts.firstOrNull()?.let { testTargets.add(it) }
                } finally {
                    if (tmp.exists()) tmp.delete()
                }
            }
            else -> {
                val out = File(o.outDir, "${o.name}.${o.format.ext}")
                outputs.add(out)
                testTargets.add(out)
                if (o.format == Format.ZIP) {
                    writeZip(out, items, o, onProgress)
                } else {
                    writeTar(out, items, o.format, onProgress)
                }
            }
        }

        if (o.deleteSources) {
            o.sources.forEach { if (it.isDirectory) it.deleteRecursively() else it.delete() }
        }

        return if (o.testAfter) {
            val pass = if (o.password.isNotEmpty()) o.password.copyOf() else null
            try {
                testTargets.map { target -> ArchiveEngine.testArchive(target, pass) {} }
            } finally {
                pass?.fill('\u0000')
            }
        } else {
            emptyList()
        }
    }
}
