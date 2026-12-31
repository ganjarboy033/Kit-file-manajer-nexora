package com.nexfm.mp

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import com.nexfm.SafBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

data class ApkSignerCertInfo(
    val subject: String,
    val issuer: String,
    val sha256: String,
    val sha1: String,
    val validFrom: String,
    val validUntil: String,
)

data class ApkProtectionHit(
    val name: String,
    val category: String,
    val evidence: String,
)

data class ApkSummary(
    val file: File,
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val icon: Bitmap?,
    val permissions: List<String>,
    val activitiesCount: Int,
    val servicesCount: Int,
    val receiversCount: Int,
    val providersCount: Int,
    val abis: List<String>,
    val dexFiles: List<String>,
    val isVerified: Boolean,
    val v1Signed: Boolean,
    val v2Signed: Boolean,
    val v3Signed: Boolean,
    val verifyErrors: List<String>,
    val certs: List<ApkSignerCertInfo>,
    val protections: List<ApkProtectionHit>,
    val entryCount: Int,
)

data class SigningKeyConfig(
    val useBuiltInTestKey: Boolean = true,
    val keystoreFile: File? = null,
    val keystorePassword: String = "",
    val keyAlias: String = "",
    val keyPassword: String = "",
    val v1Enabled: Boolean = true,
    val v2Enabled: Boolean = true,
    val v3Enabled: Boolean = true,
)

object ApkSuiteEngine {

    private data class PackerSignature(
        val name: String,
        val category: String,
        val pathMarkers: List<String>,
    )

    private val KNOWN_SIGNATURES = listOf(
        PackerSignature("360 Jiagu", "Packer / Obfuscator", listOf("libjiagu", "libprotectClass")),
        PackerSignature("Bangcle / SecShell", "Packer / Obfuscator", listOf("libsecexe", "libsecmain", "libDexHelper")),
        PackerSignature("Tencent Legu", "Packer / Obfuscator", listOf("libshella", "libshellx", "libtup")),
        PackerSignature("Baidu Protect", "Packer / Obfuscator", listOf("libbaiduprotect")),
        PackerSignature("AliProtect / Virbox", "Packer / Obfuscator", listOf("libmobisec", "libsgmain", "libvirbox")),
        PackerSignature("Ijiami / SecNeo", "Packer / Obfuscator", listOf("libexec.so", "libexecmain", "libDexHelper-x86")),
        PackerSignature("Google PairIP", "Play Integrity / Wrapper", listOf("libpairipcore")),
        PackerSignature("DexProtector / AppGuard", "Commercial Protector", listOf("libdpboot", "libappguard")),
        PackerSignature("Flutter Engine", "Framework", listOf("libflutter.so", "libapp.so")),
        PackerSignature("React Native (Hermes/JSC)", "Framework", listOf("libreactnativejni.so", "libhermes.so")),
        PackerSignature("Unity IL2CPP", "Game Engine", listOf("libunity.so", "libil2cpp.so")),
        PackerSignature("Xamarin / .NET MAUI", "Framework", listOf("libmonodroid.so", "libxamarin-app.so")),
    )

    suspend fun inspectApk(context: Context, file: File): ApkSummary = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val flags = PackageManager.GET_PERMISSIONS or
            PackageManager.GET_ACTIVITIES or
            PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or
            PackageManager.GET_PROVIDERS
        @Suppress("DEPRECATION")
        val pkgInfo = pm.getPackageArchiveInfo(file.path, flags)
        pkgInfo?.applicationInfo?.let { ai ->
            ai.sourceDir = file.path
            ai.publicSourceDir = file.path
        }

        val iconBmp = runCatching {
            val d = pkgInfo?.applicationInfo?.loadIcon(pm)
            when {
                d == null -> null
                d is BitmapDrawable && d.bitmap != null -> d.bitmap
                else -> Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888).also { bmp ->
                    val c = Canvas(bmp)
                    d.setBounds(0, 0, 128, 128)
                    d.draw(c)
                }
            }
        }.getOrNull()

        val appName = runCatching { pkgInfo?.applicationInfo?.loadLabel(pm)?.toString() }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension
        val packageName = pkgInfo?.packageName ?: "(Tidak terdeteksi)"
        val versionName = pkgInfo?.versionName ?: "-"
        @Suppress("DEPRECATION")
        val versionCode = if (pkgInfo != null) {
            if (Build.VERSION.SDK_INT >= 28) pkgInfo.longVersionCode else pkgInfo.versionCode.toLong()
        } else 0L
        val minSdk = if (Build.VERSION.SDK_INT >= 24) pkgInfo?.applicationInfo?.minSdkVersion ?: 0 else 0
        val targetSdk = pkgInfo?.applicationInfo?.targetSdkVersion ?: 0
        val perms = pkgInfo?.requestedPermissions?.toList().orEmpty()

        val abis = linkedSetOf<String>()
        val dexFiles = mutableListOf<String>()
        val hits = linkedMapOf<String, ApkProtectionHit>()
        var entriesCount = 0

        ZipFile(file).use { zip ->
            val en = zip.entries()
            while (en.hasMoreElements()) {
                currentCoroutineContext().ensureActive()
                val e = en.nextElement()
                entriesCount++
                val name = e.name
                if (name.startsWith("lib/") && !e.isDirectory) {
                    val seg = name.removePrefix("lib/").substringBefore('/')
                    if (seg.isNotBlank()) abis.add(seg)
                }
                if (name.startsWith("classes") && name.endsWith(".dex") && !name.contains('/')) {
                    dexFiles.add(name)
                }
                val lower = name.lowercase(Locale.ROOT)
                for (sig in KNOWN_SIGNATURES) {
                    if (sig.name !in hits && sig.pathMarkers.any { lower.contains(it.lowercase(Locale.ROOT)) }) {
                        hits[sig.name] = ApkProtectionHit(sig.name, sig.category, name)
                    }
                }
            }
        }
        dexFiles.sort()

        if (dexFiles.isNotEmpty() && hits.none { it.value.category == "Packer / Obfuscator" }) {
            // Check minimal heuristic for R8/ProGuard obfuscation (short class paths in assets/dex isn't needed if classes exist)
            if (entriesCount > 0) {
                hits["Standar / Tidak Terproteksi Packer"] = ApkProtectionHit(
                    name = "Tidak ada packer pihak ketiga terdeteksi",
                    category = "Status Proteksi",
                    evidence = "${dexFiles.size} berkas DEX ditemukan",
                )
            }
        }

        val verify = runCatching { ApkVerifier.Builder(file).build().verify() }.getOrNull()
        val sdf = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())
        val certInfos = verify?.signerCertificates.orEmpty().map { cert ->
            ApkSignerCertInfo(
                subject = cert.subjectX500Principal.name,
                issuer = cert.issuerX500Principal.name,
                sha256 = fingerprint(cert.encoded, "SHA-256"),
                sha1 = fingerprint(cert.encoded, "SHA-1"),
                validFrom = sdf.format(cert.notBefore),
                validUntil = sdf.format(cert.notAfter),
            )
        }

        ApkSummary(
            file = file,
            appName = appName,
            packageName = packageName,
            versionName = versionName,
            versionCode = versionCode,
            minSdk = minSdk,
            targetSdk = targetSdk,
            icon = iconBmp,
            permissions = perms,
            activitiesCount = pkgInfo?.activities?.size ?: 0,
            servicesCount = pkgInfo?.services?.size ?: 0,
            receiversCount = pkgInfo?.receivers?.size ?: 0,
            providersCount = pkgInfo?.providers?.size ?: 0,
            abis = abis.sorted(),
            dexFiles = dexFiles,
            isVerified = verify?.isVerified == true,
            v1Signed = verify?.isVerifiedUsingV1Scheme == true,
            v2Signed = verify?.isVerifiedUsingV2Scheme == true,
            v3Signed = verify?.isVerifiedUsingV3Scheme == true,
            verifyErrors = verify?.errors.orEmpty().map { it.toString() },
            certs = certInfos,
            protections = hits.values.toList(),
            entryCount = entriesCount,
        )
    }

    suspend fun signApk(
        context: Context,
        saf: SafBridge,
        inputApk: File,
        outputApk: File,
        config: SigningKeyConfig,
        onStatus: (String) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        onStatus("Memuat kunci penandatanganan…")
        val (privateKey, cert) = loadOrGenerateSignerKey(context, config)
        val tmpIn = File(context.cacheDir, "sign_in_${System.currentTimeMillis()}.apk")
        val tmpOut = File(context.cacheDir, "sign_out_${System.currentTimeMillis()}.apk")
        try {
            currentCoroutineContext().ensureActive()
            saf.openInput(inputApk).use { inp ->
                FileOutputStream(tmpIn).use { out -> inp.copyTo(out) }
            }
            onStatus("Menandatangani APK (v1=${config.v1Enabled}, v2=${config.v2Enabled}, v3=${config.v3Enabled})…")
            currentCoroutineContext().ensureActive()
            val signerConfig = ApkSigner.SignerConfig.Builder(
                if (config.useBuiltInTestKey) "gz_test" else config.keyAlias.ifBlank { "key" },
                privateKey,
                listOf(cert),
            ).build()
            ApkSigner.Builder(listOf(signerConfig))
                .setInputApk(tmpIn)
                .setOutputApk(tmpOut)
                .setV1SigningEnabled(config.v1Enabled)
                .setV2SigningEnabled(config.v2Enabled)
                .setV3SigningEnabled(config.v3Enabled)
                .setCreatedBy("GZ Manager")
                .build()
                .sign()

            onStatus("Menulis hasil ke ${outputApk.name}…")
            currentCoroutineContext().ensureActive()
            FileInputStream(tmpOut).use { inp ->
                saf.openOutput(outputApk).use { out -> inp.copyTo(out) }
            }
            outputApk
        } finally {
            tmpIn.delete()
            tmpOut.delete()
        }
    }

    suspend fun mergeSplitBundle(
        context: Context,
        saf: SafBridge,
        bundleFile: File,
        outputApk: File,
        signingConfig: SigningKeyConfig = SigningKeyConfig(useBuiltInTestKey = true),
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        val workDir = File(context.cacheDir, "split_merge_${System.currentTimeMillis()}")
        val unsignedMerged = File(workDir, "merged_unsigned.apk")
        workDir.mkdirs()
        try {
            onProgress(0.05f, "Membaca paket Split APK…")
            val extractedApks = mutableListOf<File>()
            saf.openInput(bundleFile).use { rawIn ->
                val tmpBundle = File(workDir, bundleFile.name)
                FileOutputStream(tmpBundle).use { rawIn.copyTo(it) }
                ZipFile(tmpBundle).use { zip ->
                    val entries = zip.entries().toList().filter { !it.isDirectory && it.name.lowercase(Locale.ROOT).endsWith(".apk") }
                    if (entries.isEmpty()) throw IllegalStateException("Tidak ditemukan berkas .apk di dalam ${bundleFile.name}")
                    entries.forEachIndexed { idx, entry ->
                        currentCoroutineContext().ensureActive()
                        onProgress(0.05f + 0.25f * (idx + 1).toFloat() / entries.size, "Mengekstrak ${entry.name.substringAfterLast('/')}")
                        val dst = File(workDir, "part_${idx}_${entry.name.substringAfterLast('/')}")
                        zip.getInputStream(entry).use { inp -> FileOutputStream(dst).use { out -> inp.copyTo(out) } }
                        extractedApks.add(dst)
                    }
                }
            }

            // Put base.apk first
            extractedApks.sortWith(compareBy<File> {
                val n = it.name.lowercase(Locale.ROOT)
                when {
                    n.contains("base.apk") -> 0
                    n.contains("config.") || n.contains("split_config") -> 2
                    else -> 1
                }
            }.thenBy { it.name })

            val writtenEntries = hashSetOf<String>()
            var nextDexIndex = 1
            ZipOutputStream(FileOutputStream(unsignedMerged)).use { zos ->
                extractedApks.forEachIndexed { apkIdx, apkPart ->
                    currentCoroutineContext().ensureActive()
                    onProgress(0.30f + 0.45f * (apkIdx + 1).toFloat() / extractedApks.size, "Menggabungkan ${apkPart.name}")
                    ZipFile(apkPart).use { partZip ->
                        val isBase = apkIdx == 0
                        val partEntries = partZip.entries().toList()
                        for (e in partEntries) {
                            currentCoroutineContext().ensureActive()
                            if (e.isDirectory) continue
                            val name = e.name
                            if (name.startsWith("META-INF/") && (name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".DSA") || name.endsWith(".EC") || name == "META-INF/MANIFEST.MF")) {
                                continue
                            }
                            if (!isBase && (name == "AndroidManifest.xml" || name == "resources.arsc")) {
                                continue
                            }
                            val targetName = if (name.matches(Regex("^classes\\d*\\.dex$"))) {
                                val assigned = if (nextDexIndex == 1) "classes.dex" else "classes$nextDexIndex.dex"
                                nextDexIndex++
                                assigned
                            } else {
                                name
                            }
                            if (!writtenEntries.add(targetName)) continue

                            val bytes = partZip.getInputStream(e).use { it.readBytes() }
                            val outEntry = ZipEntry(targetName)
                            val storeUncompressed = targetName == "resources.arsc" || targetName.endsWith(".so")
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
                    }
                }
            }

            onProgress(0.80f, "Menandatangani APK gabungan…")
            signApk(context, saf, unsignedMerged, outputApk, signingConfig) { msg ->
                onProgress(0.92f, msg)
            }
            onProgress(1f, "Selesai: ${outputApk.name}")
            outputApk
        } finally {
            workDir.deleteRecursively()
        }
    }

    fun inspectKeystoreAliases(keystoreFile: File, storePassword: String): List<String> {
        val ks = loadKeyStoreAuto(keystoreFile, storePassword.toCharArray())
        return ks.aliases().toList()
    }

    private fun loadKeyStoreAuto(file: File, password: CharArray): KeyStore {
        val types = listOf("PKCS12", "JKS", "BKS")
        var lastErr: Throwable? = null
        for (type in types) {
            try {
                val ks = KeyStore.getInstance(type)
                FileInputStream(file).use { ks.load(it, password) }
                return ks
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        throw IllegalStateException("Gagal membaca keystore (${file.name}): ${lastErr?.message ?: "format/sandi salah"}")
    }

    private fun loadOrGenerateSignerKey(context: Context, config: SigningKeyConfig): Pair<PrivateKey, X509Certificate> {
        if (!config.useBuiltInTestKey) {
            val ksFile = config.keystoreFile ?: throw IllegalArgumentException("Pilih berkas keystore terlebih dahulu")
            val ks = loadKeyStoreAuto(ksFile, config.keystorePassword.toCharArray())
            val alias = config.keyAlias.ifBlank {
                ks.aliases().toList().firstOrNull() ?: throw IllegalStateException("Tidak ada alias kunci dalam keystore")
            }
            val keyPass = (config.keyPassword.ifEmpty { config.keystorePassword }).toCharArray()
            val priv = ks.getKey(alias, keyPass) as? PrivateKey
                ?: throw IllegalStateException("Kunci privat tidak ditemukan untuk alias '$alias'")
            val cert = ks.getCertificate(alias) as? X509Certificate
                ?: throw IllegalStateException("Sertifikat X.509 tidak ditemukan untuk alias '$alias'")
            return priv to cert
        }

        val p12File = File(context.filesDir, "gz_test_signer.p12")
        val pass = "gzmanager".toCharArray()
        val alias = "gz_debug"
        if (p12File.exists()) {
            runCatching {
                val ks = KeyStore.getInstance("PKCS12")
                FileInputStream(p12File).use { ks.load(it, pass) }
                val pk = ks.getKey(alias, pass) as? PrivateKey
                val cert = ks.getCertificate(alias) as? X509Certificate
                if (pk != null && cert != null) return pk to cert
            }
        }

        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048, SecureRandom())
        val pair = kpg.generateKeyPair()
        val cert = buildSelfSignedX509Cert(pair.public.encoded, pair.private, "CN=GZ Manager Test, O=GZ Manager, C=ID")
        val ks = KeyStore.getInstance("PKCS12")
        ks.load(null, null)
        ks.setKeyEntry(alias, pair.private, pass, arrayOf(cert))
        FileOutputStream(p12File).use { ks.store(it, pass) }
        return pair.private to cert
    }

    /** Membangun sertifikat X.509 v3 DER minimal yang valid dan ditandatangani SHA256withRSA. */
    private fun buildSelfSignedX509Cert(
        publicKeySpkiDer: ByteArray,
        privateKey: PrivateKey,
        dnCn: String,
    ): X509Certificate {
        val cnValue = dnCn.substringAfter("CN=").substringBefore(",")
        val attrTypeAndValue = derSeq(
            derOid(byteArrayOf(0x55, 0x04, 0x03)), // 2.5.4.3 CommonName
            derUtf8String(cnValue),
        )
        val rdn = derSet(attrTypeAndValue)
        val nameDer = derSeq(rdn)

        val sha256WithRsaOid = derSeq(
            derOid(byteArrayOf(0x2A, 0x86.toByte(), 0x48, 0x86.toByte(), 0xF7.toByte(), 0x0D, 0x01, 0x01, 0x0B)),
            byteArrayOf(0x05, 0x00), // NULL
        )

        val serialBytes = ByteArray(8).also { SecureRandom().nextBytes(it); it[0] = (it[0].toInt() and 0x7F).toByte() }
        val serialDer = derInteger(BigInteger(1, serialBytes))
        val versionDer = derTaggedExplicit(0, derInteger(BigInteger.valueOf(2))) // v3

        val now = System.currentTimeMillis() - 60_000L
        val end = now + 30L * 365L * 24L * 3600L * 1000L
        val validityDer = derSeq(derGeneralizedTime(Date(now)), derGeneralizedTime(Date(end)))

        val tbsCert = derSeq(
            versionDer,
            serialDer,
            sha256WithRsaOid,
            nameDer, // issuer
            validityDer,
            nameDer, // subject
            publicKeySpkiDer,
        )

        val sig = Signature.getInstance("SHA256withRSA").apply {
            initSign(privateKey)
            update(tbsCert)
        }.sign()
        val certDer = derSeq(tbsCert, sha256WithRsaOid, derBitString(sig))
        val cf = CertificateFactory.getInstance("X.509")
        return cf.generateCertificate(ByteArrayInputStream(certDer)) as X509Certificate
    }

    private fun derLength(len: Int): ByteArray = when {
        len < 128 -> byteArrayOf(len.toByte())
        len <= 0xFF -> byteArrayOf(0x81.toByte(), len.toByte())
        len <= 0xFFFF -> byteArrayOf(0x82.toByte(), (len shr 8).toByte(), len.toByte())
        else -> byteArrayOf(0x83.toByte(), (len shr 16).toByte(), (len shr 8).toByte(), len.toByte())
    }

    private fun derWrap(tag: Int, vararg chunks: ByteArray): ByteArray {
        val body = ByteArrayOutputStream()
        for (c in chunks) body.write(c)
        val b = body.toByteArray()
        return byteArrayOf(tag.toByte()) + derLength(b.size) + b
    }

    private fun derSeq(vararg chunks: ByteArray) = derWrap(0x30, *chunks)
    private fun derSet(vararg chunks: ByteArray) = derWrap(0x31, *chunks)
    private fun derOid(oidBytes: ByteArray) = derWrap(0x06, oidBytes)
    private fun derUtf8String(text: String) = derWrap(0x0C, text.toByteArray(Charsets.UTF_8))
    private fun derInteger(v: BigInteger) = derWrap(0x02, v.toByteArray())
    private fun derBitString(bytes: ByteArray) = derWrap(0x03, byteArrayOf(0x00) + bytes)
    private fun derTaggedExplicit(tagNo: Int, content: ByteArray) = derWrap(0xA0 or tagNo, content)

    private fun derGeneralizedTime(date: Date): ByteArray {
        val fmt = SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return derWrap(0x18, fmt.format(date).toByteArray(Charsets.US_ASCII))
    }

    private fun fingerprint(bytes: ByteArray, algo: String): String =
        MessageDigest.getInstance(algo).digest(bytes).joinToString(":") { "%02X".format(it) }
}
