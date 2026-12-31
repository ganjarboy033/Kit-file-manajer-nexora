package com.nexfm.mp

import android.content.Context
import com.android.tools.smali.dexlib2.DexFileFactory
import com.android.tools.smali.dexlib2.Opcodes
import com.android.tools.smali.dexlib2.writer.io.MemoryDataStore
import com.android.tools.smali.dexlib2.writer.pool.DexPool
import com.android.tools.smali.smali.Smali
import com.android.tools.smali.smali.SmaliOptions
import com.nexfm.SafBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.PrintStream
import java.io.StringReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class AxmlManifestDefaults(
    val packageName: String,
    val appLabel: String,
    val versionName: String,
    val versionCode: Long,
    val debuggable: Boolean,
)

data class ApkCloneConfig(
    val newPackageName: String,
    val newAppName: String,
    val newVersionName: String,
    val newVersionCode: Long,
    val makeDebuggable: Boolean,
    val rewriteProviderAuthorities: Boolean = true,
    val signingConfig: SigningKeyConfig = SigningKeyConfig(useBuiltInTestKey = true),
)

object ApkPatchEngine {

    private const val RES_STRING_POOL_TYPE = 0x0001
    private const val RES_XML_TYPE = 0x0003
    private const val RES_XML_RESOURCE_MAP_TYPE = 0x0180
    private const val RES_XML_START_ELEMENT_TYPE = 0x0102
    private const val FLAG_UTF8 = 1 shl 8

    private const val TYPE_REFERENCE = 0x01
    private const val TYPE_STRING = 0x03
    private const val TYPE_INT_DEC = 0x10
    private const val TYPE_INT_HEX = 0x11
    private const val TYPE_INT_BOOLEAN = 0x12

    private const val ATTR_RES_ID_DEBUGGABLE = 0x0101000f
    private const val ATTR_RES_ID_LABEL = 0x01010001
    private const val ATTR_RES_ID_VERSION_CODE = 0x0101021b
    private const val ATTR_RES_ID_VERSION_NAME = 0x0101021c
    private const val ATTR_RES_ID_AUTHORITIES = 0x01010018

    private data class ParsedXmlTag(
        val name: String,
        val attrs: Map<String, String>,
    )

    private data class BinaryAttr(
        var nsIdx: Int,
        var nameIdx: Int,
        var rawValIdx: Int,
        var typeByte: Int,
        var data: Int,
    )

    fun readManifestDefaultsFromApk(context: Context, apkFile: File): AxmlManifestDefaults {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val pkg = pm.getPackageArchiveInfo(apkFile.path, 0)
        pkg?.applicationInfo?.let {
            it.sourceDir = apkFile.path
            it.publicSourceDir = apkFile.path
        }
        val pkgName = pkg?.packageName.orEmpty()
        val label = runCatching { pkg?.applicationInfo?.loadLabel(pm)?.toString() }.getOrNull().orEmpty()
        val verName = pkg?.versionName.orEmpty()
        @Suppress("DEPRECATION")
        val verCode = if (pkg != null) {
            if (android.os.Build.VERSION.SDK_INT >= 28) pkg.longVersionCode else pkg.versionCode.toLong()
        } else 1L
        val debuggable = ((pkg?.applicationInfo?.flags ?: 0) and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        return AxmlManifestDefaults(
            packageName = pkgName,
            appLabel = label,
            versionName = verName,
            versionCode = verCode,
            debuggable = debuggable,
        )
    }

    /**
     * Mengompilasi ulang teks XML yang disunting kembali menjadi berkas AXML biner (RES_XML_TYPE)
     * dengan tetap mempertahankan struktur chunk, namespace, dan peta resource ID AXML asli.
     */
    fun compileEditedXmlTextToAxml(originalAxmlBytes: ByteArray, editedXmlText: String): ByteArray {
        val editedTags = parseXmlTags(editedXmlText)
        return rewriteBinaryAxml(originalAxmlBytes) { tagName, attrs, strings, resIds, allocString ->
            val matched = editedTags.removeFirstOrNullMatching(tagName) ?: return@rewriteBinaryAxml
            for (attr in attrs) {
                val attrName = strings.getOrElse(attr.nameIdx) { "" }
                val prefix = if (attr.nsIdx != -1) "android:" else ""
                val fullKey = "$prefix$attrName"
                val newVal = matched.attrs[fullKey] ?: matched.attrs[attrName] ?: continue
                applyValueToAttr(attr, newVal, strings, allocString)
            }
            // Also handle explicit android:debuggable toggle if added in XML
            val dbgEdit = matched.attrs["android:debuggable"]
            if (tagName == "application" && dbgEdit != null) {
                val existing = attrs.firstOrNull { strings.getOrNull(it.nameIdx) == "debuggable" }
                if (existing != null) {
                    existing.rawValIdx = -1
                    existing.typeByte = TYPE_INT_BOOLEAN
                    existing.data = if (dbgEdit.equals("true", ignoreCase = true) || dbgEdit == "1") -1 else 0
                } else {
                    ensureDebuggableAttr(attrs, strings, resIds, allocString, dbgEdit.equals("true", ignoreCase = true))
                }
            }
        }
    }

    suspend fun patchApkManifestAndResign(
        context: Context,
        saf: SafBridge,
        sourceApk: File,
        newAxmlBytes: ByteArray,
        outputApk: File,
        signingConfig: SigningKeyConfig = SigningKeyConfig(useBuiltInTestKey = true),
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        repackAndSignApk(
            context = context,
            saf = saf,
            sourceApk = sourceApk,
            replacements = mapOf("AndroidManifest.xml" to newAxmlBytes),
            outputApk = outputApk,
            signingConfig = signingConfig,
            onProgress = onProgress,
        )
    }

    suspend fun cloneApk(
        context: Context,
        saf: SafBridge,
        sourceApk: File,
        config: ApkCloneConfig,
        outputApk: File,
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        onProgress(0.08f, "Membaca AndroidManifest.xml sumber…")
        val tmpIn = File(context.cacheDir, "clone_in_${System.currentTimeMillis()}.apk")
        try {
            saf.openInput(sourceApk).use { inp -> FileOutputStream(tmpIn).use { inp.copyTo(it) } }
            val origManifestBytes = ZipFile(tmpIn).use { z ->
                val e = z.getEntry("AndroidManifest.xml")
                    ?: throw IllegalStateException("AndroidManifest.xml tidak ditemukan di ${sourceApk.name}")
                z.getInputStream(e).use { it.readBytes() }
            }
            val defaults = readManifestDefaultsFromApk(context, tmpIn)
            val oldPkg = defaults.packageName.trim()
            val newPkg = config.newPackageName.trim().ifEmpty { oldPkg }
            val newLabel = config.newAppName.trim()
            val newVerName = config.newVersionName.trim()
            val newVerCode = config.newVersionCode

            onProgress(0.22f, "Menulis ulang biner AndroidManifest.xml…")
            val patchedManifest = rewriteBinaryAxml(origManifestBytes) { tagName, attrs, strings, resIds, allocString ->
                if (tagName == "manifest") {
                    if (newPkg.isNotEmpty()) {
                        attrs.firstOrNull { strings.getOrNull(it.nameIdx) == "package" }?.let { a ->
                            val idx = allocString(newPkg)
                            a.rawValIdx = idx
                            a.typeByte = TYPE_STRING
                            a.data = idx
                        }
                    }
                    if (newVerName.isNotEmpty()) {
                        val a = attrs.firstOrNull {
                            strings.getOrNull(it.nameIdx) == "versionName" ||
                                (it.nameIdx in resIds.indices && resIds[it.nameIdx] == ATTR_RES_ID_VERSION_NAME)
                        }
                        if (a != null) {
                            val idx = allocString(newVerName)
                            a.rawValIdx = idx
                            a.typeByte = TYPE_STRING
                            a.data = idx
                        }
                    }
                    if (newVerCode > 0L) {
                        val a = attrs.firstOrNull {
                            strings.getOrNull(it.nameIdx) == "versionCode" ||
                                (it.nameIdx in resIds.indices && resIds[it.nameIdx] == ATTR_RES_ID_VERSION_CODE)
                        }
                        if (a != null) {
                            a.rawValIdx = -1
                            a.typeByte = TYPE_INT_DEC
                            a.data = newVerCode.toInt()
                        }
                    }
                } else if (tagName == "application") {
                    if (newLabel.isNotEmpty()) {
                        val labelAttr = attrs.firstOrNull {
                            strings.getOrNull(it.nameIdx) == "label" ||
                                (it.nameIdx in resIds.indices && resIds[it.nameIdx] == ATTR_RES_ID_LABEL)
                        }
                        if (labelAttr != null) {
                            val idx = allocString(newLabel)
                            labelAttr.rawValIdx = idx
                            labelAttr.typeByte = TYPE_STRING
                            labelAttr.data = idx
                        }
                    }
                    val dbgAttr = attrs.firstOrNull {
                        strings.getOrNull(it.nameIdx) == "debuggable" ||
                            (it.nameIdx in resIds.indices && resIds[it.nameIdx] == ATTR_RES_ID_DEBUGGABLE)
                    }
                    if (dbgAttr != null) {
                        dbgAttr.rawValIdx = -1
                        dbgAttr.typeByte = TYPE_INT_BOOLEAN
                        dbgAttr.data = if (config.makeDebuggable) -1 else 0
                    } else if (config.makeDebuggable) {
                        ensureDebuggableAttr(attrs, strings, resIds, allocString, true)
                    }
                } else if (tagName == "provider" && config.rewriteProviderAuthorities && oldPkg.isNotEmpty() && newPkg.isNotEmpty() && oldPkg != newPkg) {
                    val authAttr = attrs.firstOrNull {
                        strings.getOrNull(it.nameIdx) == "authorities" ||
                            (it.nameIdx in resIds.indices && resIds[it.nameIdx] == ATTR_RES_ID_AUTHORITIES)
                    }
                    if (authAttr != null && authAttr.rawValIdx in strings.indices) {
                        val oldAuth = strings[authAttr.rawValIdx]
                        if (oldAuth.contains(oldPkg)) {
                            val replaced = oldAuth.replace(oldPkg, newPkg)
                            val idx = allocString(replaced)
                            authAttr.rawValIdx = idx
                            authAttr.typeByte = TYPE_STRING
                            authAttr.data = idx
                        }
                    }
                }
            }

            repackAndSignApk(
                context = context,
                saf = saf,
                sourceApk = tmpIn,
                replacements = mapOf("AndroidManifest.xml" to patchedManifest),
                outputApk = outputApk,
                signingConfig = config.signingConfig,
                onProgress = onProgress,
            )
        } finally {
            tmpIn.delete()
        }
    }

    /**
     * Mengompilasi satu berkas kelas Smali menggunakan kompilator resmi com.android.tools.smali,
     * menggantikan ClassDef terkait di entri DEX target, lalu menyimpan sebagai .dex baru atau
     * APK baru yang ditandatangani otomatis (v1/v2/v3).
     */
    suspend fun compileSmaliAndSave(
        context: Context,
        saf: SafBridge,
        sourceFile: File,
        dexEntryName: String,
        targetClassDescriptor: String,
        smaliSource: String,
        outputFile: File,
        saveAsNewSignedApk: Boolean,
        signingConfig: SigningKeyConfig = SigningKeyConfig(useBuiltInTestKey = true),
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        val workDir = File(context.cacheDir, "smali_compile_${System.currentTimeMillis()}")
        workDir.mkdirs()
        val tmpSmali = File(workDir, "PatchClass.smali")
        val compiledPatchDex = File(workDir, "patch_single.dex")
        try {
            currentCoroutineContext().ensureActive()
            onProgress(0.15f, "Mengompilasi kode Smali ke bytecode DEX…")
            tmpSmali.writeText(smaliSource, Charsets.UTF_8)

            val errCapture = ByteArrayOutputStream()
            val prevErr = System.err
            val assembledOk = try {
                System.setErr(PrintStream(errCapture, true, "UTF-8"))
                val opts = SmaliOptions().apply {
                    apiLevel = 28
                    jobs = 1
                    verboseErrors = true
                    outputDexFile = compiledPatchDex.absolutePath
                }
                Smali.assemble(opts, listOf(tmpSmali.absolutePath))
            } finally {
                System.setErr(prevErr)
            }

            val errLog = errCapture.toString("UTF-8").trim()
            if (!assembledOk || !compiledPatchDex.exists() || compiledPatchDex.length() == 0L) {
                val hint = errLog.ifBlank { "Periksa sintaks Smali (.method, register, tipe, atau .end method)" }
                throw IllegalStateException("Kompilasi Smali gagal:\n$hint")
            }

            currentCoroutineContext().ensureActive()
            onProgress(0.42f, "Menggabungkan kelas baru ke $dexEntryName…")
            val opcodes = Opcodes.getDefault()
            val patchDex = DexFileFactory.loadDexFile(compiledPatchDex, opcodes)
            val newClassesByType = patchDex.classes.associateBy { it.type }
            if (newClassesByType.isEmpty()) {
                throw IllegalStateException("Tidak ada kelas yang dihasilkan dari Smali")
            }

            val tmpSrcCopy = File(workDir, sourceFile.name)
            saf.openInput(sourceFile).use { inp -> FileOutputStream(tmpSrcCopy).use { inp.copyTo(it) } }

            val container = DexFileFactory.loadDexContainer(tmpSrcCopy, opcodes)
            val origDex = container.getEntry(dexEntryName)?.dexFile
                ?: throw IllegalStateException("Entri DEX '$dexEntryName' tidak ditemukan")

            val dexPool = DexPool(opcodes)
            val replacedTypes = hashSetOf<String>()
            for (origCls in origDex.classes) {
                currentCoroutineContext().ensureActive()
                val replacement = newClassesByType[origCls.type]
                if (replacement != null) {
                    dexPool.internClass(replacement)
                    replacedTypes.add(origCls.type)
                } else {
                    dexPool.internClass(origCls)
                }
            }
            for ((type, newCls) in newClassesByType) {
                if (type !in replacedTypes && type != targetClassDescriptor) {
                    dexPool.internClass(newCls)
                } else if (type == targetClassDescriptor && type !in replacedTypes) {
                    dexPool.internClass(newCls)
                }
            }

            val mds = MemoryDataStore()
            dexPool.writeTo(mds)
            val mergedDexBytes = mds.data

            val isApkSource = sourceFile.name.lowercase(Locale.ROOT).endsWith(".apk")
            if (saveAsNewSignedApk && isApkSource) {
                onProgress(0.60f, "Mengepak ulang APK & menandatangani…")
                repackAndSignApk(
                    context = context,
                    saf = saf,
                    sourceApk = tmpSrcCopy,
                    replacements = mapOf(dexEntryName to mergedDexBytes),
                    outputApk = outputFile,
                    signingConfig = signingConfig,
                    onProgress = { p, m -> onProgress(0.60f + p * 0.40f, m) },
                )
            } else {
                onProgress(0.85f, "Menulis berkas DEX ${outputFile.name}…")
                saf.openOutput(outputFile).use { it.write(mergedDexBytes) }
                onProgress(1f, "Selesai: ${outputFile.name}")
                outputFile
            }
        } finally {
            workDir.deleteRecursively()
        }
    }

    suspend fun repackAndSignApk(
        context: Context,
        saf: SafBridge,
        sourceApk: File,
        replacements: Map<String, ByteArray>,
        outputApk: File,
        signingConfig: SigningKeyConfig,
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        val workDir = File(context.cacheDir, "repack_apk_${System.currentTimeMillis()}")
        workDir.mkdirs()
        val tmpSrc = File(workDir, "src.apk")
        val tmpUnsigned = File(workDir, "unsigned.apk")
        try {
            currentCoroutineContext().ensureActive()
            saf.openInput(sourceApk).use { inp -> FileOutputStream(tmpSrc).use { inp.copyTo(it) } }

            ZipFile(tmpSrc).use { srcZip ->
                val entries = srcZip.entries().toList()
                val total = entries.size.coerceAtLeast(1)
                val written = hashSetOf<String>()
                ZipOutputStream(FileOutputStream(tmpUnsigned)).use { zos ->
                    entries.forEachIndexed { idx, e ->
                        currentCoroutineContext().ensureActive()
                        if (e.isDirectory) return@forEachIndexed
                        val name = e.name
                        if (name.startsWith("META-INF/") && (name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".DSA") || name.endsWith(".EC") || name == "META-INF/MANIFEST.MF")) {
                            return@forEachIndexed
                        }
                        val customBytes = replacements[name]
                        val bytes = customBytes ?: srcZip.getInputStream(e).use { it.readBytes() }
                        written.add(name)
                        writeZipEntry(zos, name, bytes)
                        if (idx % 25 == 0) {
                            onProgress(0.25f + 0.45f * (idx + 1).toFloat() / total, "Mengepak ulang $name…")
                        }
                    }
                    for ((name, bytes) in replacements) {
                        if (written.add(name)) {
                            writeZipEntry(zos, name, bytes)
                        }
                    }
                }
            }

            onProgress(0.75f, "Menandatangani APK baru (v1/v2/v3)…")
            ApkSuiteEngine.signApk(context, saf, tmpUnsigned, outputApk, signingConfig) { msg ->
                onProgress(0.92f, msg)
            }
            onProgress(1f, "Selesai: ${outputApk.name}")
            outputApk
        } finally {
            workDir.deleteRecursively()
        }
    }

    private fun writeZipEntry(zos: ZipOutputStream, name: String, bytes: ByteArray) {
        val outEntry = ZipEntry(name)
        val storeUncompressed = name == "resources.arsc" || name.endsWith(".so")
        if (storeUncompressed) {
            outEntry.method = ZipEntry.STORED
            outEntry.size = bytes.size.toLong()
            outEntry.compressedSize = bytes.size.toLong()
            outEntry.crc = CRC32().apply { update(bytes) }.value
        } else {
            outEntry.method = ZipEntry.DEFLATED
        }
        zos.putNextEntry(outEntry)
        zos.write(bytes)
        zos.closeEntry()
    }

    private fun parseXmlTags(xmlText: String): MutableList<ParsedXmlTag> {
        val list = mutableListOf<ParsedXmlTag>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xmlText))
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                val attrs = linkedMapOf<String, String>()
                for (i in 0 until parser.attributeCount) {
                    attrs[parser.getAttributeName(i)] = parser.getAttributeValue(i)
                }
                list.add(ParsedXmlTag(parser.name, attrs))
            }
            ev = parser.next()
        }
        return list
    }

    private fun MutableList<ParsedXmlTag>.removeFirstOrNullMatching(tagName: String): ParsedXmlTag? {
        val idx = indexOfFirst { it.name == tagName }
        return if (idx >= 0) removeAt(idx) else null
    }

    private fun applyValueToAttr(
        attr: BinaryAttr,
        newVal: String,
        strings: MutableList<String>,
        allocString: (String) -> Int,
    ) {
        val oldVal = when {
            attr.rawValIdx in strings.indices -> strings[attr.rawValIdx]
            attr.typeByte == TYPE_INT_BOOLEAN -> if (attr.data != 0) "true" else "false"
            attr.typeByte == TYPE_INT_DEC -> attr.data.toString()
            attr.typeByte == TYPE_INT_HEX -> "0x${Integer.toHexString(attr.data)}"
            else -> ""
        }
        if (newVal == oldVal) return

        when {
            newVal.startsWith("@ref/0x") -> {
                val parsed = newVal.removePrefix("@ref/0x").toLongOrNull(16)
                if (parsed != null) {
                    attr.rawValIdx = -1
                    attr.typeByte = TYPE_REFERENCE
                    attr.data = parsed.toInt()
                    return
                }
            }
            attr.typeByte == TYPE_INT_BOOLEAN && (newVal.equals("true", true) || newVal.equals("false", true)) -> {
                attr.rawValIdx = -1
                attr.data = if (newVal.equals("true", true)) -1 else 0
                return
            }
            (attr.typeByte == TYPE_INT_DEC || attr.typeByte == TYPE_INT_HEX) -> {
                val num = if (newVal.startsWith("0x", true)) {
                    newVal.substring(2).toLongOrNull(16)
                } else {
                    newVal.toLongOrNull()
                }
                if (num != null) {
                    attr.rawValIdx = -1
                    attr.data = num.toInt()
                    return
                }
            }
        }
        val idx = allocString(newVal)
        attr.rawValIdx = idx
        attr.typeByte = TYPE_STRING
        attr.data = idx
    }

    private fun ensureDebuggableAttr(
        attrs: MutableList<BinaryAttr>,
        strings: MutableList<String>,
        resIds: MutableList<Int>,
        allocString: (String) -> Int,
        enabled: Boolean,
    ) {
        var androidNsIdx = -1
        for (a in attrs) {
            if (a.nsIdx != -1) {
                androidNsIdx = a.nsIdx
                break
            }
        }
        if (androidNsIdx == -1) {
            val found = strings.indexOf("http://schemas.android.com/apk/res/android")
            if (found >= 0) androidNsIdx = found
        }
        if (androidNsIdx == -1) return

        // Place "debuggable" inside resource-backed prefix region (paired with resIds entry)
        val insertPos = resIds.size
        val nameIdx = if (insertPos <= strings.size) {
            // Re-index if inserting inside pool would shift strings >= insertPos — safe approach: append only if resIds covers or reuse existing
            val existingIdx = strings.indexOf("debuggable")
            if (existingIdx >= 0 && existingIdx < resIds.size && resIds[existingIdx] == ATTR_RES_ID_DEBUGGABLE) {
                existingIdx
            } else -1
        } else -1

        if (nameIdx >= 0) {
            attrs.add(
                BinaryAttr(
                    nsIdx = androidNsIdx,
                    nameIdx = nameIdx,
                    rawValIdx = -1,
                    typeByte = TYPE_INT_BOOLEAN,
                    data = if (enabled) -1 else 0,
                ),
            )
            return
        }

        // Safe fallback: if "debuggable" wasn't in resId table, append to resIds & shift indices >= insertPos
        // Note: shifting indices requires updating chunks, so instead we only insert when resIds already aligns or append if insertPos == strings.size
        if (insertPos == strings.size) {
            val idx = allocString("debuggable")
            resIds.add(ATTR_RES_ID_DEBUGGABLE)
            attrs.add(
                BinaryAttr(
                    nsIdx = androidNsIdx,
                    nameIdx = idx,
                    rawValIdx = -1,
                    typeByte = TYPE_INT_BOOLEAN,
                    data = if (enabled) -1 else 0,
                ),
            )
        }
    }

    /**
     * Mesin penulisan ulang AXML rendah-tingkat: mendekode StringPool, ResourceMap, dan seluruh chunk XML,
     * mengizinkan mutasi atribut & penambahan string baru, lalu merekonstruksi biner RES_XML_TYPE yang valid.
     */
    private fun rewriteBinaryAxml(
        bytes: ByteArray,
        mutator: (
            tagName: String,
            attrs: MutableList<BinaryAttr>,
            strings: MutableList<String>,
            resIds: MutableList<Int>,
            allocString: (String) -> Int,
        ) -> Unit,
    ): ByteArray {
        if (bytes.size < 8) throw IllegalArgumentException("Berkas AXML terlalu pendek")
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val rootType = bb.getShort(0).toInt() and 0xFFFF
        val rootHeaderSize = bb.getShort(2).toInt() and 0xFFFF
        if (rootType != RES_XML_TYPE) {
            throw IllegalArgumentException("Header bukan biner AXML (RES_XML_TYPE)")
        }

        var pos = rootHeaderSize
        var poolHeaderSize = 28
        var poolFlags = 0
        var styleCount = 0
        var isUtf8 = false
        var tailStyles = ByteArray(0)
        var oldStyleOffsets = IntArray(0)
        var oldStyleStartRel = 0
        val strings = mutableListOf<String>()
        val resIds = mutableListOf<Int>()
        var hasResMap = false
        var resMapHeaderSize = 8
        val rawBodyChunks = mutableListOf<Pair<Int, ByteArray>>() // chunkType to rawChunkBytes

        while (pos + 8 <= bytes.size) {
            val cType = bb.getShort(pos).toInt() and 0xFFFF
            val cHeader = bb.getShort(pos + 2).toInt() and 0xFFFF
            val cSize = bb.getInt(pos + 4)
            if (cSize < 8 || pos + cSize > bytes.size) break

            when (cType) {
                RES_STRING_POOL_TYPE -> {
                    poolHeaderSize = maxOf(28, cHeader)
                    val sCount = bb.getInt(pos + 8)
                    styleCount = bb.getInt(pos + 12)
                    poolFlags = bb.getInt(pos + 16)
                    val stringsStart = bb.getInt(pos + 20)
                    oldStyleStartRel = bb.getInt(pos + 24)
                    isUtf8 = (poolFlags and FLAG_UTF8) != 0

                    val dataBase = pos + stringsStart
                    for (i in 0 until sCount) {
                        val rel = bb.getInt(pos + poolHeaderSize + i * 4)
                        val sPos = dataBase + rel
                        val str = if (sPos >= bytes.size) "" else if (isUtf8) readUtf8String(bytes, sPos) else readUtf16String(bytes, sPos)
                        strings.add(str)
                    }
                    if (styleCount > 0) {
                        val stOffStart = pos + poolHeaderSize + sCount * 4
                        oldStyleOffsets = IntArray(styleCount) { i -> bb.getInt(stOffStart + i * 4) }
                        val absStyleStart = pos + oldStyleStartRel
                        if (absStyleStart < pos + cSize) {
                            tailStyles = bytes.copyOfRange(absStyleStart, pos + cSize)
                        }
                    }
                }
                RES_XML_RESOURCE_MAP_TYPE -> {
                    hasResMap = true
                    resMapHeaderSize = cHeader
                    val idCount = (cSize - cHeader) / 4
                    for (i in 0 until idCount) {
                        resIds.add(bb.getInt(pos + cHeader + i * 4))
                    }
                }
                else -> {
                    rawBodyChunks.add(cType to bytes.copyOfRange(pos, pos + cSize))
                }
            }
            pos += cSize
        }

        val allocString: (String) -> Int = { s ->
            // Selalu tambahkan sebagai entri baru jika belum ada di luar wilayah resIds,
            // atau cari yang persis sama setelah index resIds.size agar tidak merusak resId mapping
            val safeStart = resIds.size.coerceAtMost(strings.size)
            var found = -1
            for (i in safeStart until strings.size) {
                if (strings[i] == s) {
                    found = i
                    break
                }
            }
            if (found >= 0) found else {
                strings.add(s)
                strings.size - 1
            }
        }

        val rebuiltBodyChunks = mutableListOf<ByteArray>()
        for ((cType, rawChunk) in rawBodyChunks) {
            if (cType != RES_XML_START_ELEMENT_TYPE || rawChunk.size < 36) {
                rebuiltBodyChunks.add(rawChunk)
                continue
            }
            val cbb = ByteBuffer.wrap(rawChunk).order(ByteOrder.LITTLE_ENDIAN)
            val cHeader = cbb.getShort(2).toInt() and 0xFFFF
            val lineNumber = cbb.getInt(8)
            val comment = cbb.getInt(12)
            val nsIdx = cbb.getInt(16)
            val nameIdx = cbb.getInt(20)
            val attrStart = cbb.getShort(24).toInt() and 0xFFFF // usually 20
            val attrSize = cbb.getShort(26).toInt() and 0xFFFF // usually 20
            val attrCount = cbb.getShort(28).toInt() and 0xFFFF
            val idIndex = cbb.getShort(30)
            val classIndex = cbb.getShort(32)
            val styleIndex = cbb.getShort(34)

            val attrBase = 16 + attrStart
            val attrs = mutableListOf<BinaryAttr>()
            for (i in 0 until attrCount) {
                val aOff = attrBase + i * attrSize
                if (aOff + 20 > rawChunk.size) break
                attrs.add(
                    BinaryAttr(
                        nsIdx = cbb.getInt(aOff),
                        nameIdx = cbb.getInt(aOff + 4),
                        rawValIdx = cbb.getInt(aOff + 8),
                        typeByte = (cbb.getInt(aOff + 12) ushr 24) and 0xFF,
                        data = cbb.getInt(aOff + 16),
                    ),
                )
            }

            val tagName = strings.getOrElse(nameIdx) { "" }
            mutator(tagName, attrs, strings, resIds, allocString)

            val newChunkSize = attrBase + attrs.size * 20
            val outChunk = ByteBuffer.allocate(newChunkSize).order(ByteOrder.LITTLE_ENDIAN)
            outChunk.putShort(RES_XML_START_ELEMENT_TYPE.toShort())
            outChunk.putShort(cHeader.toShort())
            outChunk.putInt(newChunkSize)
            outChunk.putInt(lineNumber)
            outChunk.putInt(comment)
            outChunk.putInt(nsIdx)
            outChunk.putInt(nameIdx)
            outChunk.putShort(attrStart.toShort())
            outChunk.putShort(20.toShort())
            outChunk.putShort(attrs.size.toShort())
            outChunk.putShort(idIndex)
            outChunk.putShort(classIndex)
            outChunk.putShort(styleIndex)
            for (a in attrs) {
                outChunk.putInt(a.nsIdx)
                outChunk.putInt(a.nameIdx)
                outChunk.putInt(a.rawValIdx)
                outChunk.putInt((a.typeByte shl 24) or 0x000008)
                outChunk.putInt(a.data)
            }
            rebuiltBodyChunks.add(outChunk.array())
        }

        // Rebuild StringPool
        val poolOffsets = IntArray(strings.size)
        val dataOut = ByteArrayOutputStream()
        for (i in strings.indices) {
            poolOffsets[i] = dataOut.size()
            if (isUtf8) writeUtf8Entry(dataOut, strings[i]) else writeUtf16Entry(dataOut, strings[i])
        }
        while (dataOut.size() % 4 != 0) dataOut.write(0)
        val stringDataBytes = dataOut.toByteArray()

        val indexSize = (strings.size + styleCount) * 4
        val newStringsStart = poolHeaderSize + indexSize
        val newStylesStart = if (styleCount > 0) newStringsStart + stringDataBytes.size else 0
        val styleDelta = if (styleCount > 0 && oldStyleStartRel > 0) newStylesStart - oldStyleStartRel else 0
        val unpaddedPool = newStringsStart + stringDataBytes.size + tailStyles.size
        val poolPad = (4 - (unpaddedPool % 4)) % 4
        val newPoolChunkSize = unpaddedPool + poolPad

        val poolBuf = ByteBuffer.allocate(newPoolChunkSize).order(ByteOrder.LITTLE_ENDIAN)
        poolBuf.putShort(RES_STRING_POOL_TYPE.toShort())
        poolBuf.putShort(poolHeaderSize.toShort())
        poolBuf.putInt(newPoolChunkSize)
        poolBuf.putInt(strings.size)
        poolBuf.putInt(styleCount)
        poolBuf.putInt(poolFlags)
        poolBuf.putInt(newStringsStart)
        poolBuf.putInt(newStylesStart)
        if (poolHeaderSize > 28) poolBuf.put(ByteArray(poolHeaderSize - 28))
        for (off in poolOffsets) poolBuf.putInt(off)
        for (stOff in oldStyleOffsets) poolBuf.putInt(if (stOff >= 0) stOff + styleDelta else stOff)
        poolBuf.put(stringDataBytes)
        poolBuf.put(tailStyles)
        repeat(poolPad) { poolBuf.put(0) }

        val resMapBytes = if (hasResMap) {
            val mapSize = resMapHeaderSize + resIds.size * 4
            ByteBuffer.allocate(mapSize).order(ByteOrder.LITTLE_ENDIAN).apply {
                putShort(RES_XML_RESOURCE_MAP_TYPE.toShort())
                putShort(resMapHeaderSize.toShort())
                putInt(mapSize)
                for (id in resIds) putInt(id)
            }.array()
        } else ByteArray(0)

        val bodyTotal = rebuiltBodyChunks.sumOf { it.size }
        val totalAxmlSize = rootHeaderSize + newPoolChunkSize + resMapBytes.size + bodyTotal
        val out = ByteBuffer.allocate(totalAxmlSize).order(ByteOrder.LITTLE_ENDIAN)
        out.putShort(RES_XML_TYPE.toShort())
        out.putShort(rootHeaderSize.toShort())
        out.putInt(totalAxmlSize)
        if (rootHeaderSize > 8) out.put(bytes.copyOfRange(8, rootHeaderSize))
        out.put(poolBuf.array())
        out.put(resMapBytes)
        for (c in rebuiltBodyChunks) out.put(c)
        return out.array()
    }

    private fun readUtf8Len(bytes: ByteArray, pos: Int): Pair<Int, Int> {
        val b0 = bytes[pos].toInt() and 0xFF
        return if ((b0 and 0x80) == 0) b0 to 1 else {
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
        val (charLen, lenBytes) = if ((u0 and 0x8000) == 0) u0 to 2 else {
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
        if (len < 0x80) out.write(len) else {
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
}
