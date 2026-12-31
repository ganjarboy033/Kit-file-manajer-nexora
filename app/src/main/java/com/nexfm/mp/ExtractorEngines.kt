package com.nexfm.mp

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import com.nexfm.SafBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.tukaani.xz.XZInputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class InstalledAppEntry(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val isSystemApp: Boolean,
    val sourceDir: String,
    val splitSourceDirs: List<String>,
    val totalSize: Long,
    val icon: Bitmap?,
)

object InstalledAppEngine {

    suspend fun loadInstalledApps(context: Context): List<InstalledAppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val pkgMap = linkedMapOf<String, PackageInfo>()

        // 1. Launcher & MAIN intent apps (works without QUERY_ALL_PACKAGES on API 30+)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val mainIntent = Intent(Intent.ACTION_MAIN)
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0)) +
                    pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0) + pm.queryIntentActivities(mainIntent, 0)
            }
        }.getOrDefault(emptyList())

        for (ri in resolved) {
            currentCoroutineContext().ensureActive()
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg !in pkgMap) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= 33) {
                        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkg, 0)
                    }
                }.getOrNull()?.let { pkgMap[pkg] = it }
            }
        }

        // 2. Installed packages visible under system/OEM policy
        val installed = runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(0)
            }
        }.getOrDefault(emptyList())

        for (pi in installed) {
            currentCoroutineContext().ensureActive()
            if (pi.packageName !in pkgMap) pkgMap[pi.packageName] = pi
        }

        pkgMap.values.mapNotNull { pi ->
            val ai = pi.applicationInfo ?: return@mapNotNull null
            val basePath = ai.sourceDir ?: return@mapNotNull null
            val splits = ai.splitSourceDirs?.toList().orEmpty()
            val isSys = (ai.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
            val label = runCatching { ai.loadLabel(pm).toString() }.getOrNull()?.takeIf { it.isNotBlank() } ?: pi.packageName
            val verName = pi.versionName ?: "1.0"
            @Suppress("DEPRECATION")
            val verCode = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
            val totalSize = (listOf(basePath) + splits).sumOf { p -> runCatching { File(p).length() }.getOrDefault(0L) }
            val bmp = runCatching {
                val d = ai.loadIcon(pm)
                if (d is BitmapDrawable && d.bitmap != null) d.bitmap else {
                    Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).also { b ->
                        val c = Canvas(b)
                        d.setBounds(0, 0, 96, 96)
                        d.draw(c)
                    }
                }
            }.getOrNull()
            InstalledAppEntry(
                packageName = pi.packageName,
                appName = label,
                versionName = verName,
                versionCode = verCode,
                isSystemApp = isSys,
                sourceDir = basePath,
                splitSourceDirs = splits,
                totalSize = totalSize,
                icon = bmp,
            )
        }.sortedBy { it.appName.lowercase(Locale.getDefault()) }
    }

    suspend fun extractApp(
        context: Context,
        saf: SafBridge,
        app: InstalledAppEntry,
        outDir: File,
        mergeSplits: Boolean = true,
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        val safeName = app.appName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { app.packageName }
        val baseVer = "${safeName}_${app.versionName}"
        val baseFile = File(app.sourceDir)
        if (!baseFile.exists() || !baseFile.canRead()) {
            throw IllegalStateException("APK sumber tidak dapat dibaca (${app.sourceDir})")
        }

        if (app.splitSourceDirs.isEmpty()) {
            val outApk = File(outDir, "$baseVer.apk")
            onProgress(0.2f, "Menyalin ${outApk.name}…")
            FileInputStream(baseFile).use { inp ->
                saf.openOutput(outApk).use { out ->
                    val buf = ByteArray(131072)
                    var copied = 0L
                    val total = baseFile.length().coerceAtLeast(1L)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val r = inp.read(buf)
                        if (r <= 0) break
                        out.write(buf, 0, r)
                        copied += r
                        onProgress((0.2f + 0.78f * copied / total).coerceAtMost(0.99f), "Menyalin ${outApk.name}…")
                    }
                }
            }
            onProgress(1f, "Diekstrak: ${outApk.name}")
            return@withContext outApk
        }

        // Split APK app
        if (!mergeSplits) {
            val outBundle = File(outDir, "$baseVer.apks")
            onProgress(0.15f, "Membundel Split APK ke ${outBundle.name}…")
            val allParts = listOf(baseFile) + app.splitSourceDirs.map(::File).filter { it.exists() }
            saf.openOutput(outBundle).use { rawOut ->
                ZipOutputStream(rawOut).use { zos ->
                    allParts.forEachIndexed { idx, part ->
                        currentCoroutineContext().ensureActive()
                        val entryName = if (idx == 0) "base.apk" else part.name
                        zos.putNextEntry(ZipEntry(entryName))
                        FileInputStream(part).use { it.copyTo(zos) }
                        zos.closeEntry()
                        onProgress(0.15f + 0.85f * (idx + 1).toFloat() / allParts.size, "Menambahkan $entryName…")
                    }
                }
            }
            onProgress(1f, "Bundel Split APK tersimpan: ${outBundle.name}")
            return@withContext outBundle
        }

        val tmpApks = File(context.cacheDir, "tmp_extract_${System.currentTimeMillis()}.apks")
        try {
            onProgress(0.08f, "Menyiapkan ${app.splitSourceDirs.size + 1} bagian Split APK…")
            val allParts = listOf(baseFile) + app.splitSourceDirs.map(::File).filter { it.exists() }
            ZipOutputStream(FileOutputStream(tmpApks)).use { zos ->
                allParts.forEachIndexed { idx, part ->
                    currentCoroutineContext().ensureActive()
                    val entryName = if (idx == 0) "base.apk" else part.name
                    zos.putNextEntry(ZipEntry(entryName))
                    FileInputStream(part).use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            val outApk = File(outDir, "${baseVer}_merged.apk")
            ApkSuiteEngine.mergeSplitBundle(
                context = context,
                saf = saf,
                bundleFile = tmpApks,
                outputApk = outApk,
                signingConfig = SigningKeyConfig(useBuiltInTestKey = true),
            ) { p, m ->
                onProgress(0.15f + p * 0.85f, m)
            }
            outApk
        } finally {
            tmpApks.delete()
        }
    }
}

// ---- OTA payload.bin Decoder & Partition Extractor (Android A/B CrAU v2 + Protobuf) ----

data class OtaExtent(
    val startBlock: Long,
    val numBlocks: Long,
)

data class OtaInstallOp(
    val type: Int,
    val dataOffset: Long,
    val dataLength: Long,
    val dstExtents: List<OtaExtent>,
)

data class OtaPartitionEntry(
    val name: String,
    val sizeBytes: Long,
    val operations: List<OtaInstallOp>,
)

data class OtaPayloadManifest(
    val sourceFile: File,
    val isFromZip: Boolean,
    val blockSize: Int,
    val blobsBaseOffset: Long,
    val partitions: List<OtaPartitionEntry>,
)

object OtaPayloadEngine {

    private const val OP_REPLACE = 0
    private const val OP_REPLACE_BZ = 1
    private const val OP_ZERO = 6
    private const val OP_REPLACE_XZ = 8

    suspend fun inspectPayload(
        context: Context,
        sourceFile: File,
    ): OtaPayloadManifest = withContext(Dispatchers.IO) {
        val isZip = sourceFile.name.lowercase(Locale.ROOT).endsWith(".zip")
        val payloadFile = if (isZip) {
            // Check header inside zip first
            val extracted = File(context.cacheDir, "ota_payload_inspect_${sourceFile.name.hashCode()}.bin")
            ZipFile(sourceFile).use { z ->
                val e = z.getEntry("payload.bin") ?: z.entries().toList().firstOrNull {
                    !it.isDirectory && it.name.endsWith("payload.bin")
                } ?: throw IllegalStateException("Berkas payload.bin tidak ditemukan di dalam ${sourceFile.name}")
                if (!extracted.exists() || extracted.length() != e.size) {
                    z.getInputStream(e).use { inp -> FileOutputStream(extracted).use { inp.copyTo(it) } }
                }
            }
            extracted
        } else {
            sourceFile
        }

        RandomAccessFile(payloadFile, "r").use { raf ->
            val magic = ByteArray(4)
            raf.readFully(magic)
            if (String(magic, Charsets.US_ASCII) != "CrAU") {
                throw IllegalArgumentException("Header tidak valid: bukan berkas OTA payload.bin (CrAU)")
            }
            val headerNums = ByteArray(16)
            raf.readFully(headerNums)
            val bb = ByteBuffer.wrap(headerNums).order(ByteOrder.BIG_ENDIAN)
            val formatVersion = bb.long
            val manifestSize = bb.long
            var headerSize = 20L
            var metaSigSize = 0L
            if (formatVersion >= 2L) {
                val sigSzBytes = ByteArray(4)
                raf.readFully(sigSzBytes)
                metaSigSize = ByteBuffer.wrap(sigSzBytes).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL
                headerSize = 24L
            }
            if (manifestSize <= 0 || manifestSize > 64 * 1024 * 1024) {
                throw IllegalStateException("Ukuran DeltaArchiveManifest tidak wajar: $manifestSize byte")
            }
            val manifestBytes = ByteArray(manifestSize.toInt())
            raf.readFully(manifestBytes)
            val blobsBase = headerSize + manifestSize + metaSigSize

            val parsed = parseDeltaArchiveManifest(manifestBytes)
            OtaPayloadManifest(
                sourceFile = payloadFile,
                isFromZip = isZip,
                blockSize = parsed.first.coerceAtLeast(512),
                blobsBaseOffset = blobsBase,
                partitions = parsed.second,
            )
        }
    }

    suspend fun extractPartitions(
        context: Context,
        saf: SafBridge,
        manifest: OtaPayloadManifest,
        selectedPartitions: List<OtaPartitionEntry>,
        outDir: File,
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): List<File> = withContext(Dispatchers.IO) {
        if (!outDir.exists()) saf.mkdir(outDir)
        val outFiles = mutableListOf<File>()
        val totalParts = selectedPartitions.size.coerceAtLeast(1)

        RandomAccessFile(manifest.sourceFile, "r").use { raf ->
            selectedPartitions.forEachIndexed { partIdx, part ->
                currentCoroutineContext().ensureActive()
                val tmpImg = File(context.cacheDir, "ota_${part.name}_${System.currentTimeMillis()}.img")
                val targetFile = File(outDir, "${part.name}.img")
                try {
                    val outSize = if (part.sizeBytes > 0L) part.sizeBytes else {
                        val maxBlk = part.operations.flatMap { it.dstExtents }.maxOfOrNull { it.startBlock + it.numBlocks } ?: 0L
                        maxBlk * manifest.blockSize
                    }
                    RandomAccessFile(tmpImg, "rw").use { imgRaf ->
                        if (outSize > 0L) imgRaf.setLength(outSize)
                        val opsTotal = part.operations.size.coerceAtLeast(1)
                        part.operations.forEachIndexed { opIdx, op ->
                            currentCoroutineContext().ensureActive()
                            if (opIdx % 8 == 0) {
                                val overall = (partIdx + opIdx.toFloat() / opsTotal) / totalParts
                                onProgress(overall * 0.9f, "Mengekstrak ${part.name}.img (${opIdx + 1}/$opsTotal blok)…")
                            }
                            if (op.type == OP_ZERO) {
                                val zeroBlk = ByteArray(manifest.blockSize)
                                for (ext in op.dstExtents) {
                                    imgRaf.seek(ext.startBlock * manifest.blockSize)
                                    repeat(ext.numBlocks.toInt()) { imgRaf.write(zeroBlk) }
                                }
                            } else if (op.type == OP_REPLACE || op.type == OP_REPLACE_BZ || op.type == OP_REPLACE_XZ) {
                                if (op.dataLength <= 0L) return@forEachIndexed
                                val compressed = ByteArray(op.dataLength.toInt())
                                raf.seek(manifest.blobsBaseOffset + op.dataOffset)
                                raf.readFully(compressed)

                                val rawStream: InputStream = when (op.type) {
                                    OP_REPLACE -> ByteArrayInputStream(compressed)
                                    OP_REPLACE_BZ -> BZip2CompressorInputStream(ByteArrayInputStream(compressed))
                                    OP_REPLACE_XZ -> XZInputStream(ByteArrayInputStream(compressed))
                                    else -> ByteArrayInputStream(compressed)
                                }
                                rawStream.use { dec ->
                                    val blkBuf = ByteArray(manifest.blockSize)
                                    for (ext in op.dstExtents) {
                                        imgRaf.seek(ext.startBlock * manifest.blockSize)
                                        var remBlocks = ext.numBlocks
                                        while (remBlocks > 0L) {
                                            val read = readFullyOrEof(dec, blkBuf)
                                            if (read <= 0) break
                                            imgRaf.write(blkBuf, 0, read)
                                            remBlocks--
                                        }
                                    }
                                }
                            } else {
                                throw UnsupportedOperationException("Tipe operasi OTA tidak didukung (incremental delta op=${op.type}); diperlukan Full OTA payload.bin")
                            }
                        }
                    }

                    onProgress((partIdx + 0.92f) / totalParts, "Menyalin ${targetFile.name} ke penyimpanan…")
                    FileInputStream(tmpImg).use { inp ->
                        saf.openOutput(targetFile).use { out ->
                            val buf = ByteArray(262144)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val r = inp.read(buf)
                                if (r <= 0) break
                                out.write(buf, 0, r)
                            }
                        }
                    }
                    outFiles.add(targetFile)
                } finally {
                    tmpImg.delete()
                }
            }
        }
        onProgress(1f, "Selesai mengekstrak ${outFiles.size} partisi")
        outFiles
    }

    private fun readFullyOrEof(inp: InputStream, buf: ByteArray): Int {
        var total = 0
        while (total < buf.size) {
            val r = inp.read(buf, total, buf.size - total)
            if (r < 0) break
            total += r
        }
        return total
    }

    // ---- Lightweight Protobuf Wire Reader for update_metadata.proto ----

    private class ProtoReader(private val data: ByteArray, private val end: Int = data.size) {
        var pos: Int = 0

        fun hasMore(): Boolean = pos < end

        fun readVarint(): Long {
            var shift = 0
            var result = 0L
            while (pos < end) {
                val b = data[pos++].toInt() and 0xFF
                result = result or ((b.toLong() and 0x7FL) shl shift)
                if ((b and 0x80) == 0) return result
                shift += 7
                if (shift >= 64) break
            }
            return result
        }

        fun readBytes(): ByteArray {
            val len = readVarint().toInt().coerceIn(0, end - pos)
            val slice = data.copyOfRange(pos, pos + len)
            pos += len
            return slice
        }

        fun skipField(wireType: Int) {
            when (wireType) {
                0 -> readVarint()
                1 -> pos = (pos + 8).coerceAtMost(end)
                2 -> {
                    val len = readVarint().toInt().coerceAtLeast(0)
                    pos = (pos + len).coerceAtMost(end)
                }
                5 -> pos = (pos + 4).coerceAtMost(end)
                else -> pos = end
            }
        }
    }

    private fun parseDeltaArchiveManifest(bytes: ByteArray): Pair<Int, List<OtaPartitionEntry>> {
        val reader = ProtoReader(bytes)
        var blockSize = 4096
        val partitions = mutableListOf<OtaPartitionEntry>()
        while (reader.hasMore()) {
            val tag = reader.readVarint()
            val fieldNum = (tag ushr 3).toInt()
            val wireType = (tag and 7L).toInt()
            when {
                fieldNum == 3 && wireType == 0 -> blockSize = reader.readVarint().toInt()
                fieldNum == 13 && wireType == 2 -> partitions.add(parsePartitionUpdate(reader.readBytes()))
                else -> reader.skipField(wireType)
            }
        }
        return blockSize to partitions
    }

    private fun parsePartitionUpdate(bytes: ByteArray): OtaPartitionEntry {
        val reader = ProtoReader(bytes)
        var name = "unknown"
        var size = 0L
        val ops = mutableListOf<OtaInstallOp>()
        while (reader.hasMore()) {
            val tag = reader.readVarint()
            val fieldNum = (tag ushr 3).toInt()
            val wireType = (tag and 7L).toInt()
            when {
                fieldNum == 1 && wireType == 2 -> name = String(reader.readBytes(), Charsets.UTF_8)
                fieldNum == 7 && wireType == 2 -> size = parsePartitionInfoSize(reader.readBytes())
                fieldNum == 8 && wireType == 2 -> ops.add(parseInstallOp(reader.readBytes()))
                else -> reader.skipField(wireType)
            }
        }
        return OtaPartitionEntry(name, size, ops)
    }

    private fun parsePartitionInfoSize(bytes: ByteArray): Long {
        val reader = ProtoReader(bytes)
        var sz = 0L
        while (reader.hasMore()) {
            val tag = reader.readVarint()
            val fieldNum = (tag ushr 3).toInt()
            val wireType = (tag and 7L).toInt()
            if (fieldNum == 1 && wireType == 0) sz = reader.readVarint() else reader.skipField(wireType)
        }
        return sz
    }

    private fun parseInstallOp(bytes: ByteArray): OtaInstallOp {
        val reader = ProtoReader(bytes)
        var type = 0
        var offset = 0L
        var length = 0L
        val extents = mutableListOf<OtaExtent>()
        while (reader.hasMore()) {
            val tag = reader.readVarint()
            val fieldNum = (tag ushr 3).toInt()
            val wireType = (tag and 7L).toInt()
            when {
                fieldNum == 1 && wireType == 0 -> type = reader.readVarint().toInt()
                fieldNum == 2 && wireType == 0 -> offset = reader.readVarint()
                fieldNum == 3 && wireType == 0 -> length = reader.readVarint()
                fieldNum == 6 && wireType == 2 -> extents.add(parseExtent(reader.readBytes()))
                else -> reader.skipField(wireType)
            }
        }
        return OtaInstallOp(type, offset, length, extents)
    }

    private fun parseExtent(bytes: ByteArray): OtaExtent {
        val reader = ProtoReader(bytes)
        var start = 0L
        var num = 0L
        while (reader.hasMore()) {
            val tag = reader.readVarint()
            val fieldNum = (tag ushr 3).toInt()
            val wireType = (tag and 7L).toInt()
            when {
                fieldNum == 1 && wireType == 0 -> start = reader.readVarint()
                fieldNum == 2 && wireType == 0 -> num = reader.readVarint()
                else -> reader.skipField(wireType)
            }
        }
        return OtaExtent(start, num)
    }
}
