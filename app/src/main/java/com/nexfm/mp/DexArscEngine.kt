package com.nexfm.mp

import android.content.Context
import com.android.tools.smali.baksmali.Adaptors.ClassDefinition
import com.android.tools.smali.baksmali.BaksmaliOptions
import com.android.tools.smali.baksmali.formatter.BaksmaliWriter
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.DexFileFactory
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.nexfm.SafBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.StringWriter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class DexClassSummary(
    val descriptor: String,
    val className: String,
    val packageName: String,
    val simpleName: String,
    val superClass: String,
    val accessText: String,
    val methodCount: Int,
    val fieldCount: Int,
)

data class DexEntrySummary(
    val dexName: String,
    val classCount: Int,
    val methodCount: Int,
    val fieldCount: Int,
    val classes: List<DexClassSummary>,
)

data class DexContainerOverview(
    val sourceFile: File,
    val entries: List<DexEntrySummary>,
)

data class ArscStringItem(
    val index: Int,
    val original: String,
    val current: String,
)

data class ArscPackageInfo(
    val id: Int,
    val name: String,
    val typeNames: List<String>,
    val keyCount: Int,
)

data class ArscParsedModel(
    val sourceFile: File,
    val isInsideApk: Boolean,
    val rawBytes: ByteArray,
    val isUtf8: Boolean,
    val stringPoolStartOffset: Int,
    val stringPoolChunkSize: Int,
    val stringPoolHeaderSize: Int,
    val stringPoolFlags: Int,
    val styleCount: Int,
    val stylesOffsetRelative: Int,
    val tailStylesBytes: ByteArray,
    val strings: List<ArscStringItem>,
    val packages: List<ArscPackageInfo>,
)

object DexArscEngine {

    suspend fun loadDexOverview(file: File): DexContainerOverview = withContext(Dispatchers.IO) {
        val opcodes = Opcodes.getDefault()
        val container = DexFileFactory.loadDexContainer(file, opcodes)
        val entryNames = container.dexEntryNames.sorted()
        val summaries = mutableListOf<DexEntrySummary>()
        for (entryName in entryNames) {
            currentCoroutineContext().ensureActive()
            val entry = container.getEntry(entryName) ?: continue
            val dex = entry.dexFile
            var totalMethods = 0
            var totalFields = 0
            val classes = dex.classes.map { cls ->
                currentCoroutineContext().ensureActive()
                val methods = cls.methods.count()
                val fields = cls.fields.count()
                totalMethods += methods
                totalFields += fields
                val dotted = descriptorToClassName(cls.type)
                val lastDot = dotted.lastIndexOf('.')
                val pkg = if (lastDot > 0) dotted.substring(0, lastDot) else "(default)"
                val simple = if (lastDot > 0) dotted.substring(lastDot + 1) else dotted
                val superDotted = cls.superclass?.let { descriptorToClassName(it) } ?: "java.lang.Object"
                val flags = AccessFlags.getAccessFlagsForClass(cls.accessFlags).joinToString(" ") { it.toString() }
                DexClassSummary(
                    descriptor = cls.type,
                    className = dotted,
                    packageName = pkg,
                    simpleName = simple,
                    superClass = superDotted,
                    accessText = flags.ifBlank { "package-private" },
                    methodCount = methods,
                    fieldCount = fields,
                )
            }.sortedBy { it.className }
            summaries.add(
                DexEntrySummary(
                    dexName = entryName,
                    classCount = classes.size,
                    methodCount = totalMethods,
                    fieldCount = totalFields,
                    classes = classes,
                ),
            )
        }
        DexContainerOverview(file, summaries)
    }

    suspend fun disassembleClassToSmali(
        file: File,
        dexEntryName: String,
        classDescriptor: String,
    ): String = withContext(Dispatchers.IO) {
        val opcodes = Opcodes.getDefault()
        val container = DexFileFactory.loadDexContainer(file, opcodes)
        val dex = container.getEntry(dexEntryName)?.dexFile
            ?: throw IllegalStateException("Entri DEX '$dexEntryName' tidak ditemukan")
        val target: ClassDef = dex.classes.firstOrNull { it.type == classDescriptor }
            ?: throw IllegalStateException("Kelas '$classDescriptor' tidak ditemukan")
        val options = BaksmaliOptions()
        val classDef = ClassDefinition(options, target)
        val sw = StringWriter(4096)
        BaksmaliWriter(sw).use { writer ->
            classDef.writeTo(writer)
        }
        sw.toString()
    }

    fun descriptorToClassName(descriptor: String): String {
        if (descriptor.startsWith("L") && descriptor.endsWith(";")) {
            return descriptor.substring(1, descriptor.length - 1).replace('/', '.')
        }
        return descriptor
    }

    // ---- ARSC Binary Parser & String Pool Rewriter ----

    private const val RES_STRING_POOL_TYPE = 0x0001
    private const val RES_TABLE_TYPE = 0x0002
    private const val RES_TABLE_PACKAGE_TYPE = 0x0200
    private const val FLAG_UTF8 = 1 shl 8

    suspend fun parseArsc(file: File): ArscParsedModel = withContext(Dispatchers.IO) {
        val isApk = file.name.lowercase().endsWith(".apk") || file.name.lowercase().endsWith(".zip")
        val bytes = if (isApk) {
            ZipFile(file).use { z ->
                val e = z.getEntry("resources.arsc")
                    ?: throw IllegalStateException("resources.arsc tidak ditemukan dalam ${file.name}")
                z.getInputStream(e).use { it.readBytes() }
            }
        } else {
            file.readBytes()
        }

        if (bytes.size < 12) throw IllegalArgumentException("Berkas terlalu kecil untuk resources.arsc")
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val tableType = bb.getShort(0).toInt() and 0xFFFF
        val tableHeaderSize = bb.getShort(2).toInt() and 0xFFFF
        val tableSize = bb.getInt(4)
        if (tableType != RES_TABLE_TYPE) {
            throw IllegalArgumentException("Header tidak valid (bukan RES_TABLE_TYPE: 0x${tableType.toString(16)})")
        }

        var offset = tableHeaderSize
        var poolStart = -1
        var poolChunkSize = 0
        var poolHeaderSize = 28
        var poolFlags = 0
        var styleCount = 0
        var stylesOffset = 0
        var tailStyles = ByteArray(0)
        var isUtf8 = false
        val strings = mutableListOf<ArscStringItem>()
        val packages = mutableListOf<ArscPackageInfo>()

        while (offset + 8 <= minOf(bytes.size, tableSize)) {
            currentCoroutineContext().ensureActive()
            val cType = bb.getShort(offset).toInt() and 0xFFFF
            val cHeader = bb.getShort(offset + 2).toInt() and 0xFFFF
            val cSize = bb.getInt(offset + 4)
            if (cSize < 8 || offset + cSize > bytes.size) break

            if (cType == RES_STRING_POOL_TYPE && poolStart < 0) {
                poolStart = offset
                poolChunkSize = cSize
                poolHeaderSize = cHeader
                val stringCount = bb.getInt(offset + 8)
                styleCount = bb.getInt(offset + 12)
                poolFlags = bb.getInt(offset + 16)
                val stringsStart = bb.getInt(offset + 20)
                stylesOffset = bb.getInt(offset + 24)
                isUtf8 = (poolFlags and FLAG_UTF8) != 0

                val dataBase = offset + stringsStart
                val styleStartAbs = if (styleCount > 0 && stylesOffset > 0) offset + stylesOffset else offset + cSize
                tailStyles = if (styleStartAbs < offset + cSize) {
                    bytes.copyOfRange(styleStartAbs, offset + cSize)
                } else {
                    ByteArray(0)
                }

                for (i in 0 until stringCount) {
                    val relOff = bb.getInt(offset + cHeader + i * 4)
                    val sPos = dataBase + relOff
                    val decoded = if (sPos >= bytes.size) "" else if (isUtf8) readUtf8String(bytes, sPos) else readUtf16String(bytes, sPos)
                    strings.add(ArscStringItem(i, decoded, decoded))
                }
            } else if (cType == RES_TABLE_PACKAGE_TYPE && cHeader >= 288) {
                val pkgId = bb.getInt(offset + 8)
                val nameBytes = bytes.copyOfRange(offset + 12, offset + 12 + 256)
                val pkgName = readFixedUtf16Name(nameBytes)
                val typeStringsOff = bb.getInt(offset + 268)
                val keyStringsOff = bb.getInt(offset + 276)
                val typeNames = if (typeStringsOff > 0 && offset + typeStringsOff + 28 <= bytes.size) {
                    readSimpleStringPool(bytes, offset + typeStringsOff)
                } else emptyList()
                val keyCount = if (keyStringsOff > 0 && offset + keyStringsOff + 12 <= bytes.size) {
                    bb.getInt(offset + keyStringsOff + 8)
                } else 0
                packages.add(ArscPackageInfo(pkgId, pkgName, typeNames, keyCount))
            }

            offset += cSize
        }

        if (poolStart < 0) throw IllegalStateException("StringPool global tidak ditemukan dalam resources.arsc")

        ArscParsedModel(
            sourceFile = file,
            isInsideApk = isApk,
            rawBytes = bytes,
            isUtf8 = isUtf8,
            stringPoolStartOffset = poolStart,
            stringPoolChunkSize = poolChunkSize,
            stringPoolHeaderSize = poolHeaderSize,
            stringPoolFlags = poolFlags,
            styleCount = styleCount,
            stylesOffsetRelative = stylesOffset,
            tailStylesBytes = tailStyles,
            strings = strings,
            packages = packages,
        )
    }

    suspend fun saveEditedArsc(
        context: Context,
        saf: SafBridge,
        model: ArscParsedModel,
        editedStrings: List<String>,
        outputFile: File,
    ): File = withContext(Dispatchers.IO) {
        val updatedArsc = rebuildArscWithStrings(model, editedStrings)
        if (!model.isInsideApk) {
            saf.openOutput(outputFile).use { it.write(updatedArsc) }
            return@withContext outputFile
        }

        // Repack APK with modified resources.arsc (STORED)
        val tmpIn = File(context.cacheDir, "arsc_in_${System.currentTimeMillis()}.apk")
        val tmpOut = File(context.cacheDir, "arsc_out_${System.currentTimeMillis()}.apk")
        try {
            saf.openInput(model.sourceFile).use { inp -> FileOutputStream(tmpIn).use { inp.copyTo(it) } }
            ZipFile(tmpIn).use { srcZip ->
                ZipOutputStream(FileOutputStream(tmpOut)).use { zos ->
                    val en = srcZip.entries()
                    while (en.hasMoreElements()) {
                        currentCoroutineContext().ensureActive()
                        val e = en.nextElement()
                        if (e.isDirectory) continue
                        val name = e.name
                        if (name.startsWith("META-INF/") && (name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".DSA") || name == "META-INF/MANIFEST.MF")) {
                            continue
                        }
                        if (name == "resources.arsc") {
                            val newE = ZipEntry("resources.arsc").apply {
                                method = ZipEntry.STORED
                                size = updatedArsc.size.toLong()
                                compressedSize = updatedArsc.size.toLong()
                                crc = CRC32().apply { update(updatedArsc) }.value
                            }
                            zos.putNextEntry(newE)
                            zos.write(updatedArsc)
                            zos.closeEntry()
                        } else {
                            val b = srcZip.getInputStream(e).use { it.readBytes() }
                            val copyE = ZipEntry(name).apply {
                                if (name.endsWith(".so")) {
                                    method = ZipEntry.STORED
                                    size = b.size.toLong()
                                    compressedSize = b.size.toLong()
                                    crc = CRC32().apply { update(b) }.value
                                } else {
                                    method = ZipEntry.DEFLATED
                                }
                            }
                            zos.putNextEntry(copyE)
                            zos.write(b)
                            zos.closeEntry()
                        }
                    }
                }
            }
            // Re-sign output APK automatically so it remains installable
            val tmpSigned = File(context.cacheDir, "arsc_signed_${System.currentTimeMillis()}.apk")
            try {
                ApkSuiteEngine.signApk(context, saf, tmpOut, outputFile, SigningKeyConfig(useBuiltInTestKey = true))
            } finally {
                tmpSigned.delete()
            }
            outputFile
        } finally {
            tmpIn.delete()
            tmpOut.delete()
        }
    }

    private fun rebuildArscWithStrings(model: ArscParsedModel, editedStrings: List<String>): ByteArray {
        val stringCount = editedStrings.size
        val offsets = IntArray(stringCount)
        val dataOut = ByteArrayOutputStream()
        for (i in 0 until stringCount) {
            offsets[i] = dataOut.size()
            val s = editedStrings[i]
            if (model.isUtf8) {
                writeUtf8Entry(dataOut, s)
            } else {
                writeUtf16Entry(dataOut, s)
            }
        }
        while (dataOut.size() % 4 != 0) dataOut.write(0)
        val stringDataBytes = dataOut.toByteArray()

        val headerSize = maxOf(28, model.stringPoolHeaderSize)
        val indexTableSize = (stringCount + model.styleCount) * 4
        val newStringsStart = headerSize + indexTableSize
        val newStylesStart = if (model.styleCount > 0) newStringsStart + stringDataBytes.size else 0

        val oldPoolEnd = model.stringPoolStartOffset + model.stringPoolChunkSize
        val prefixBytes = model.rawBytes.copyOfRange(0, model.stringPoolStartOffset)
        val suffixBytes = if (oldPoolEnd < model.rawBytes.size) {
            model.rawBytes.copyOfRange(oldPoolEnd, model.rawBytes.size)
        } else ByteArray(0)

        // Preserve style offsets shifted by delta if styles exist
        val styleIndicesSize = model.styleCount * 4
        val oldStyleIndicesStart = model.stringPoolStartOffset + headerSize + model.strings.size * 4
        val styleDelta = if (model.styleCount > 0 && model.stylesOffsetRelative > 0) {
            newStylesStart - model.stylesOffsetRelative
        } else 0

        val totalPoolSizeUnpadded = newStringsStart + stringDataBytes.size + model.tailStylesBytes.size
        val pad = (4 - (totalPoolSizeUnpadded % 4)) % 4
        val newPoolChunkSize = totalPoolSizeUnpadded + pad

        val poolBuf = ByteBuffer.allocate(newPoolChunkSize).order(ByteOrder.LITTLE_ENDIAN)
        poolBuf.putShort(RES_STRING_POOL_TYPE.toShort())
        poolBuf.putShort(headerSize.toShort())
        poolBuf.putInt(newPoolChunkSize)
        poolBuf.putInt(stringCount)
        poolBuf.putInt(model.styleCount)
        poolBuf.putInt(model.stringPoolFlags)
        poolBuf.putInt(newStringsStart)
        poolBuf.putInt(newStylesStart)
        if (headerSize > 28) {
            poolBuf.put(ByteArray(headerSize - 28))
        }
        for (off in offsets) poolBuf.putInt(off)
        if (styleIndicesSize > 0 && oldStyleIndicesStart + styleIndicesSize <= model.rawBytes.size) {
            val oldBb = ByteBuffer.wrap(model.rawBytes).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until model.styleCount) {
                val stOff = oldBb.getInt(oldStyleIndicesStart + i * 4)
                poolBuf.putInt(if (stOff >= 0) stOff + styleDelta else stOff)
            }
        }
        poolBuf.put(stringDataBytes)
        poolBuf.put(model.tailStylesBytes)
        repeat(pad) { poolBuf.put(0) }

        val fullOut = ByteArrayOutputStream(prefixBytes.size + newPoolChunkSize + suffixBytes.size)
        fullOut.write(prefixBytes)
        fullOut.write(poolBuf.array())
        fullOut.write(suffixBytes)
        val result = fullOut.toByteArray()
        ByteBuffer.wrap(result).order(ByteOrder.LITTLE_ENDIAN).putInt(4, result.size)
        return result
    }

    private fun readUtf8Len(bytes: ByteArray, pos: Int): Pair<Int, Int> {
        val b0 = bytes[pos].toInt() and 0xFF
        return if ((b0 and 0x80) == 0) {
            b0 to 1
        } else {
            val b1 = bytes.getOrNull(pos + 1)?.toInt()?.and(0xFF) ?: 0
            (((b0 and 0x7F) shl 8) or b1) to 2
        }
    }

    private fun readUtf8String(bytes: ByteArray, start: Int): String {
        val (_, cLenSize) = readUtf8Len(bytes, start)
        val (byteLen, bLenSize) = readUtf8Len(bytes, start + cLenSize)
        val strStart = start + cLenSize + bLenSize
        val safeLen = byteLen.coerceIn(0, (bytes.size - strStart).coerceAtLeast(0))
        return String(bytes, strStart, safeLen, Charsets.UTF_8)
    }

    private fun readUtf16String(bytes: ByteArray, start: Int): String {
        if (start + 2 > bytes.size) return ""
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val u0 = bb.getShort(start).toInt() and 0xFFFF
        val (charLen, lenBytes) = if ((u0 and 0x8000) == 0) {
            u0 to 2
        } else {
            val u1 = if (start + 4 <= bytes.size) bb.getShort(start + 2).toInt() and 0xFFFF else 0
            (((u0 and 0x7FFF) shl 16) or u1) to 4
        }
        val strStart = start + lenBytes
        val byteLen = (charLen * 2).coerceIn(0, (bytes.size - strStart).coerceAtLeast(0))
        return String(bytes, strStart, byteLen, Charsets.UTF_16LE)
    }

    private fun writeUtf8Entry(out: ByteArrayOutputStream, s: String) {
        val utf8 = s.toByteArray(Charsets.UTF_8)
        writeUtf8VarLen(out, s.length)
        writeUtf8VarLen(out, utf8.size)
        out.write(utf8)
        out.write(0)
    }

    private fun writeUtf8VarLen(out: ByteArrayOutputStream, len: Int) {
        if (len < 0x80) {
            out.write(len)
        } else {
            out.write(0x80 or ((len shr 8) and 0x7F))
            out.write(len and 0xFF)
        }
    }

    private fun writeUtf16Entry(out: ByteArrayOutputStream, s: String) {
        val u16 = s.toByteArray(Charsets.UTF_16LE)
        val len = s.length
        if (len < 0x8000) {
            out.write(len and 0xFF)
            out.write((len shr 8) and 0xFF)
        } else {
            val hi = 0x8000 or ((len shr 16) and 0x7FFF)
            val lo = len and 0xFFFF
            out.write(hi and 0xFF)
            out.write((hi shr 8) and 0xFF)
            out.write(lo and 0xFF)
            out.write((lo shr 8) and 0xFF)
        }
        out.write(u16)
        out.write(0)
        out.write(0)
    }

    private fun readFixedUtf16Name(buf: ByteArray): String {
        val sb = StringBuilder()
        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until buf.size / 2) {
            val ch = bb.getShort(i * 2).toInt() and 0xFFFF
            if (ch == 0) break
            sb.append(ch.toChar())
        }
        return sb.toString()
    }

    private fun readSimpleStringPool(bytes: ByteArray, offset: Int): List<String> {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val cType = bb.getShort(offset).toInt() and 0xFFFF
        if (cType != RES_STRING_POOL_TYPE) return emptyList()
        val cHeader = bb.getShort(offset + 2).toInt() and 0xFFFF
        val count = bb.getInt(offset + 8).coerceIn(0, 1024)
        val flags = bb.getInt(offset + 16)
        val stringsStart = bb.getInt(offset + 20)
        val utf8 = (flags and FLAG_UTF8) != 0
        val base = offset + stringsStart
        return (0 until count).map { i ->
            val rel = bb.getInt(offset + cHeader + i * 4)
            val p = base + rel
            if (p >= bytes.size) "" else if (utf8) readUtf8String(bytes, p) else readUtf16String(bytes, p)
        }
    }
}
