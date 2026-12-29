package com.nexfm.archive

import kotlinx.coroutines.ensureActive
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.File
import kotlin.coroutines.coroutineContext

private data class ArcItem(val file: File, val relPath: String)

object ArchiveCreator {
    fun validate(o: CreateOptions): String? = when {
        o.name.isBlank() || '/' in o.name -> "Nama arsip tidak valid"
        o.password.isNotEmpty() && o.format != Format.ZIP && o.format != Format.SEVEN_Z -> "Format ini tidak mendukung password"
        o.password.isNotEmpty() && o.format == Format.ZIP && o.crypto == Crypto.AES192 -> "AES-192 tidak didukung zip4j; pilih 128 atau 256"
        o.password.isNotEmpty() && o.format == Format.SEVEN_Z && o.crypto != Crypto.AES256 -> "7z hanya mendukung AES-256"
        o.solid && o.format == Format.SEVEN_Z -> "7z solid belum didukung library; matikan opsi solid"
        o.level == Level.APK && o.format != Format.ZIP -> "Mode APK khusus format zip"
        o.volumeBytes > 0 && o.splitMode == SplitMode.INDEPENDENT && o.format != Format.ZIP -> "Arsip Mandiri khusus format zip"
        o.format == Format.TAR_ZSTD && runCatching { Class.forName("com.github.luben.zstd.Zstd") }.isFailure -> "Library zstd belum terpasang"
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
                Crypto.AES128 -> EncryptionMethod.AES
                Crypto.AES192, Crypto.AES256 -> EncryptionMethod.AES
            }
            aesKeyStrength = when (o.crypto) {
                Crypto.AES128 -> AesKeyStrength.KEY_STRENGTH_128
                Crypto.AES192 -> AesKeyStrength.KEY_STRENGTH_192
                else -> AesKeyStrength.KEY_STRENGTH_256
            }
        }
    }

    suspend fun create(o: CreateOptions, onProgress: (Int) -> Unit): List<TestReport> {
        validate(o)?.let { throw IllegalArgumentException(it) }
        val items = collect(o.sources)
        if (items.isEmpty()) return emptyList()
        o.outDir.mkdirs()
        val outputs = mutableListOf<File>()

        if (o.volumeBytes > 0 && o.splitMode == SplitMode.INDEPENDENT) {
            val bins = packIndependent(items, o.volumeBytes)
            bins.forEachIndexed { idx, binItems ->
                coroutineContext.ensureActive()
                val out = File(o.outDir, "${o.name}.part${idx + 1}.zip")
                outputs.add(out)
                ZipFile(out, if (o.password.isNotEmpty()) o.password else null).use { z ->
                    binItems.forEach { it ->
                        coroutineContext.ensureActive()
                        z.addFile(it.file, zipParams(o, it.relPath))
                    }
                }
                onProgress(((idx + 1) * 100) / bins.size)
            }
        } else {
            val out = File(o.outDir, "${o.name}.${o.format.ext}")
            outputs.add(out)
            ZipFile(out, if (o.password.isNotEmpty()) o.password else null).use { z ->
                items.forEachIndexed { idx, it ->
                    coroutineContext.ensureActive()
                    z.addFile(it.file, zipParams(o, it.relPath))
                    onProgress(((idx + 1) * 100) / items.size)
                }
            }
        }

        if (o.deleteSources) {
            o.sources.forEach { if (it.isDirectory) it.deleteRecursively() else it.delete() }
        }

        return if (o.testAfter) {
            outputs.map { ArchiveEngine.testArchive(it, if (o.password.isNotEmpty()) o.password else null) {} }
        } else emptyList()
    }
}
