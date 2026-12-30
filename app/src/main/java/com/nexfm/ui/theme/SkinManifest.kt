package com.nexfm.ui.theme

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream

/** Palet warna opsional yang dimuat dari `skin_manifest.json`. */
data class SkinPalette(
    val bgPrimary: Color? = null,
    val bgSecondary: Color? = null,
    val surfaceCard: Color? = null,
    val accentPrimary: Color? = null,
    val accentLight: Color? = null,
    val accentSilver: Color? = null,
    val textPrimary: Color? = null,
    val textSecondary: Color? = null,
    val textMuted: Color? = null,
    val danger: Color? = null,
    val success: Color? = null,
) {
    fun appliedCount(): Int = listOfNotNull(
        bgPrimary, bgSecondary, surfaceCard, accentPrimary, accentLight,
        accentSilver, textPrimary, textSecondary, textMuted, danger, success,
    ).size
}

/** Ringkasan diagnostik hasil impor paket skin ZIP (mendukung partial-apply). */
data class SkinImportReport(
    val manifest: SkinManifest,
    val paletteApplied: Int,
    val rasterIconsLoaded: Int,
    val svgIconsFound: Int,
    val emptyOrCorruptAssets: List<String>,
    val hasBadge: Boolean,
    val hasWallpaper: Boolean,
) {
    fun summaryText(): String = buildString {
        append("Skin \"${manifest.name}\" v${manifest.version} diterapkan (palet: $paletteApplied/11")
        if (rasterIconsLoaded > 0) append(", ikon raster: $rasterIconsLoaded")
        if (svgIconsFound > 0) append(", ikon SVG: $svgIconsFound (fallback vektor jika tanpa renderer SVG)")
        if (hasBadge) append(", badge terdeteksi")
        if (hasWallpaper) append(", wallpaper aktif")
        append(").")
        if (emptyOrCorruptAssets.isNotEmpty()) {
            append(" Dilewati/kosong (${emptyOrCorruptAssets.size}): ")
            append(emptyOrCorruptAssets.take(4).joinToString(", "))
            if (emptyOrCorruptAssets.size > 4) append("…")
        }
    }
}

/** Representasi aman dari paket skin ZIP NexFM / GZ Manager (termasuk format g.zip / Jize Edition). */
data class SkinManifest(
    val id: String,
    val name: String,
    val version: String = "1.0",
    val minAppVersion: String = "1.0",
    val themeMode: String? = null,
    val backdropOpacity: Float = 0.25f,
    val palette: SkinPalette = SkinPalette(),
    val rootDir: File? = null,
    val iconsDir: File? = null,
    val badgeFile: File? = null,
    val wallpaperFile: File? = null,
    val iconMap: Map<String, String> = emptyMap(),
    val syncWithWallpaperDefault: Boolean = false,
    val fallbackToDefault: Boolean = true,
) {
    val isBadgeRaster: Boolean
        get() = badgeFile != null && badgeFile.extension.lowercase(Locale.ROOT) in setOf("png", "webp", "jpg", "jpeg")

    fun resolveDarkMode(fallback: DarkMode): DarkMode = when (themeMode?.lowercase(Locale.ROOT)?.trim()) {
        "dark", "night" -> DarkMode.DARK
        "light", "day" -> DarkMode.LIGHT
        "system", "auto" -> DarkMode.SYSTEM
        else -> fallback
    }

    /** Cari file ikon raster yang dapat di-decode langsung oleh Android BitmapFactory (termasuk alias manifest Jize Edition). */
    fun iconFile(name: String): File? {
        val dir = iconsDir ?: return null
        if (!dir.isDirectory) return null
        val safeName = name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_\\-]"), "")
        if (safeName.isEmpty()) return null
        val root = rootDir
        // 1. Cek mapping eksplisit di skin_manifest.json ("icons": { ... })
        val mappedCandidates = buildList {
            iconMap[safeName]?.let { add(it) }
            ICON_ALIASES[safeName]?.forEach { alias -> iconMap[alias]?.let { add(it) } }
        }
        if (root != null) {
            for (rel in mappedCandidates) {
                val f = File(root, rel)
                if (isChildPath(f, root) && f.isFile && f.length() > 0L &&
                    f.extension.lowercase(Locale.ROOT) in setOf("png", "webp", "jpg", "jpeg")
                ) {
                    return f
                }
            }
        }
        // 2. Fallback pencarian berdasarkan nama & alias di folder icons/
        val namesToTry = listOf(safeName) + (ICON_ALIASES[safeName].orEmpty())
        val exts = listOf("png", "webp", "jpg", "jpeg")
        for (n in namesToTry) {
            for (ext in exts) {
                File(dir, "$n.$ext").takeIf { it.isFile && it.length() > 0L }?.let { return it }
            }
        }
        return null
    }

    /** Cari file ikon termasuk SVG untuk keperluan diagnostik & pelaporan partial-apply. */
    fun anyIconFile(name: String): File? {
        val dir = iconsDir ?: return null
        if (!dir.isDirectory) return null
        val safeName = name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_\\-]"), "")
        if (safeName.isEmpty()) return null
        val candidates = listOf("$safeName.png", "$safeName.webp", "$safeName.jpg", "$safeName.jpeg", "$safeName.svg")
        return candidates.firstNotNullOfOrNull { fName ->
            File(dir, fName).takeIf { it.isFile && it.length() > 0L }
        }
    }

    companion object {
        val STANDARD_ICONS = listOf(
            "ic_folder", "ic_folder_open", "ic_file_zip", "ic_file_apk",
            "ic_file_doc", "ic_file_code", "ic_file_image",
            "ic_action_copy", "ic_action_move", "ic_action_delete",
            "ic_action_rename", "ic_action_search", "ic_action_dual_pane",
            "ic_action_settings",
            // Alias Jize Edition (ganjarboy033/fitur)
            "ic_search", "ic_swap_pane", "ic_zip", "ic_apk", "ic_pdf",
            "ic_image_viewer", "ic_video_stabilizer",
        )

        val ICON_ALIASES = mapOf(
            "ic_action_search" to listOf("ic_search"),
            "ic_search" to listOf("ic_action_search"),
            "ic_action_dual_pane" to listOf("ic_swap_pane"),
            "ic_swap_pane" to listOf("ic_action_dual_pane"),
            "ic_file_zip" to listOf("ic_zip"),
            "ic_zip" to listOf("ic_file_zip"),
            "ic_file_apk" to listOf("ic_apk"),
            "ic_apk" to listOf("ic_file_apk"),
            "ic_file_doc" to listOf("ic_pdf"),
            "ic_pdf" to listOf("ic_file_doc"),
            "ic_file_image" to listOf("ic_image_viewer"),
            "ic_image_viewer" to listOf("ic_file_image"),
        )
    }
}

/** Parsing JSON aman tanpa crash meskipun field hilang atau format hex rusak. */
fun parseSkinManifestSafe(jsonText: String, rootDir: File? = null): SkinManifest? = runCatching {
    val obj = JSONObject(jsonText)
    val rawId = obj.optString("id", "").trim()
    val safeId = SkinManager.sanitizeSkinId(rawId.ifEmpty { rootDir?.name ?: "custom_skin" })
    val name = obj.optString("name", safeId).trim().ifEmpty { safeId }
    val version = obj.optString("version", "1.0").trim().ifEmpty { "1.0" }
    val minAppVersion = obj.optString("min_app_version", "1.0").trim().ifEmpty { "1.0" }
    val themeMode = obj.optString("theme_mode", "").trim().ifEmpty { null }
    val backdropOpacity = obj.optDouble("backdrop_opacity", 0.25).toFloat()
        .takeIf { it.isFinite() }?.coerceIn(0.05f, 0.85f) ?: 0.25f

    val palObj = obj.optJSONObject("palette") ?: obj.optJSONObject("colors")
    fun parseHex(vararg keys: String): Color? {
        if (palObj == null) return null
        for (k in keys) {
            if (!palObj.has(k) || palObj.isNull(k)) continue
            val raw = palObj.optString(k, "").trim()
            if (raw.isEmpty()) continue
            val normalized = if (raw.startsWith("#")) raw else "#$raw"
            val parsed = runCatching { Color(android.graphics.Color.parseColor(normalized)) }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    val palette = SkinPalette(
        bgPrimary = parseHex("bg_primary", "background", "bg"),
        bgSecondary = parseHex("bg_secondary", "surface_variant", "variant"),
        surfaceCard = parseHex("surface_card", "surface", "card"),
        accentPrimary = parseHex("accent_primary", "accent", "primary"),
        accentLight = parseHex("accent_light", "mesh1", "accent_soft"),
        accentSilver = parseHex("accent_silver", "mesh2", "silver"),
        textPrimary = parseHex("text_primary", "text", "on_surface"),
        textSecondary = parseHex("text_secondary", "mesh3", "text_sub"),
        textMuted = parseHex("text_muted", "muted", "text_hint"),
        danger = parseHex("danger", "error", "destructive"),
        success = parseHex("success", "ok", "positive"),
    )

    val iconsDir = rootDir?.let { File(it, "icons").takeIf { d -> d.isDirectory } }
    val explicitBadge = obj.optString("badge", "").trim().takeIf { it.isNotEmpty() }
    val badgeFile = rootDir?.let { dir ->
        if (explicitBadge != null) {
            val candidate = File(dir, explicitBadge)
            if (isChildPath(candidate, dir) && candidate.isFile && candidate.length() > 0L) {
                return@let candidate
            }
        }
        val badgesDir = File(dir, "badges")
        if (badgesDir.isDirectory) {
            badgesDir.listFiles()?.firstOrNull { f ->
                f.isFile && f.length() > 0L &&
                    f.extension.lowercase(Locale.ROOT) in setOf("png", "webp", "jpg", "jpeg", "svg")
            }
        } else null
    }

    val explicitWall = obj.optString("wallpaper", "").trim().takeIf { it.isNotEmpty() }
    val wallFile = rootDir?.let { dir ->
        if (explicitWall != null) {
            val candidate = File(dir, explicitWall)
            if (isChildPath(candidate, dir) && candidate.isFile && candidate.length() > 0L) {
                return@let candidate
            }
        }
        val wallDir = File(dir, "wallpapers")
        if (wallDir.isDirectory) {
            wallDir.listFiles()
                ?.firstOrNull { f ->
                    f.isFile && f.length() > 0L &&
                        f.extension.lowercase(Locale.ROOT) in setOf("png", "jpg", "jpeg", "webp")
                }
        } else null
    }

    val iconMap = buildMap<String, String> {
        val iconsObj = obj.optJSONObject("icons")
        if (iconsObj != null) {
            val keys = iconsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = iconsObj.optString(k, "").trim()
                if (k.isNotBlank() && v.isNotBlank()) put(k.lowercase(Locale.ROOT), v)
            }
        }
    }
    val syncWallDefault = obj.optBoolean("syncWithWallpaperDefault", false)
    val fallbackToDefault = obj.optBoolean("fallbackToDefault", true)

    SkinManifest(
        id = safeId,
        name = name,
        version = version,
        minAppVersion = minAppVersion,
        themeMode = themeMode,
        backdropOpacity = backdropOpacity,
        palette = palette,
        rootDir = rootDir,
        iconsDir = iconsDir,
        badgeFile = badgeFile,
        wallpaperFile = wallFile,
        iconMap = iconMap,
        syncWithWallpaperDefault = syncWallDefault,
        fallbackToDefault = fallbackToDefault,
    )
}.getOrNull()

internal fun isChildPath(child: File, parent: File): Boolean = runCatching {
    val parentCanon = parent.canonicalPath
    val childCanon = child.canonicalPath
    childCanon == parentCanon || childCanon.startsWith(parentCanon + File.separator)
}.getOrDefault(false)

/** Pengelola impor, ekstraksi aman, diagnostik partial-apply, penyimpanan, dan cache ikon skin ZIP. */
object SkinManager {
    private const val MAX_ENTRY_BYTES = 16L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 48L * 1024L * 1024L
    private val iconCache = object : LruCache<String, ImageBitmap>(64) {}

    fun skinsRoot(context: Context): File = File(context.applicationContext.filesDir, "skins")

    fun sanitizeSkinId(raw: String): String {
        val clean = raw.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9_\\-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
        return clean.ifEmpty { "custom_skin_${System.currentTimeMillis() % 100000}" }.take(48)
    }

    fun listInstalledSkins(context: Context): List<SkinManifest> {
        val root = skinsRoot(context)
        if (!root.isDirectory) return emptyList()
        val dirs = root.listFiles()?.filter { it.isDirectory } ?: return emptyList()
        return dirs.mapNotNull { dir ->
            val mf = File(dir, "skin_manifest.json")
            if (!mf.isFile) return@mapNotNull null
            runCatching { parseSkinManifestSafe(mf.readText(Charsets.UTF_8), dir) }.getOrNull()
        }.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    fun loadSkin(context: Context, skinId: String?): SkinManifest? {
        if (skinId.isNullOrBlank()) return null
        val safe = sanitizeSkinId(skinId)
        val dir = File(skinsRoot(context), safe)
        if (!isChildPath(dir, skinsRoot(context)) || !dir.isDirectory) return null
        val mf = File(dir, "skin_manifest.json")
        if (!mf.isFile) return null
        return runCatching { parseSkinManifestSafe(mf.readText(Charsets.UTF_8), dir) }.getOrNull()
    }

    fun deleteSkin(context: Context, skinId: String): Boolean {
        val safe = sanitizeSkinId(skinId)
        val root = skinsRoot(context)
        val dir = File(root, safe)
        if (!isChildPath(dir, root) || !dir.exists()) return false
        clearIconCache()
        return dir.deleteRecursively()
    }

    fun clearIconCache() {
        iconCache.evictAll()
    }

    fun decodeImageFile(file: File?, targetSize: Int = 128): ImageBitmap? {
        if (file == null || !file.isFile || file.length() <= 0L) return null
        val ext = file.extension.lowercase(Locale.ROOT)
        if (ext !in setOf("png", "webp", "jpg", "jpeg")) return null
        val key = "file:${file.absolutePath}:${file.lastModified()}:$targetSize"
        iconCache.get(key)?.let { return it }
        val bmp = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= targetSize) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
        }.getOrNull()
        if (bmp != null) iconCache.put(key, bmp)
        return bmp
    }

    fun decodeIconBitmap(skin: SkinManifest?, name: String): ImageBitmap? {
        if (skin == null) return null
        val file = skin.iconFile(name) ?: return null
        return decodeImageFile(file, 128)
    }

    fun buildReport(manifest: SkinManifest): SkinImportReport {
        val skipped = mutableListOf<String>()
        var rasterCount = 0
        var svgCount = 0

        manifest.iconsDir?.listFiles()?.forEach { f ->
            if (!f.isFile) return@forEach
            val ext = f.extension.lowercase(Locale.ROOT)
            when {
                f.length() <= 0L -> skipped.add("icons/${f.name}")
                ext in setOf("png", "webp", "jpg", "jpeg") -> {
                    if (decodeImageFile(f, 64) != null) rasterCount++ else skipped.add("icons/${f.name}")
                }
                ext == "svg" -> svgCount++
            }
        }
        // Validasi mapping eksplisit di skin_manifest.json ("icons": { ... })
        manifest.rootDir?.let { root ->
            manifest.iconMap.forEach { (id, relPath) ->
                val f = File(root, relPath)
                if (!isChildPath(f, root) || !f.isFile || f.length() <= 0L) {
                    val tag = "map:$id->$relPath"
                    if (tag !in skipped) skipped.add(tag)
                }
            }
        }

        val wallFile = manifest.rootDir?.let { File(it, "wallpapers") }
        wallFile?.listFiles()?.forEach { f ->
            if (f.isFile && f.length() <= 0L) skipped.add("wallpapers/${f.name}")
        }
        val badgesDir = manifest.rootDir?.let { File(it, "badges") }
        badgesDir?.listFiles()?.forEach { f ->
            if (f.isFile && f.length() <= 0L) skipped.add("badges/${f.name}")
        }

        val validWall = manifest.wallpaperFile != null && decodeImageFile(manifest.wallpaperFile, 128) != null
        if (manifest.wallpaperFile != null && !validWall) {
            skipped.add(manifest.wallpaperFile.name)
        }

        return SkinImportReport(
            manifest = manifest,
            paletteApplied = manifest.palette.appliedCount(),
            rasterIconsLoaded = rasterCount,
            svgIconsFound = svgCount,
            emptyOrCorruptAssets = skipped,
            hasBadge = manifest.badgeFile != null,
            hasWallpaper = validWall,
        )
    }

    fun importSkinZip(context: Context, uri: Uri): Result<SkinManifest> =
        importSkinZipWithReport(context, uri).map { it.manifest }

    /**
     * Impor file ZIP skin secara aman (anti Zip Slip & batas ukuran) ke `filesDir/skins/<skin_id>/`.
     * Mengembalikan diagnostik partial-apply agar UI dapat menampilkan status lengkap.
     */
    fun importSkinZipWithReport(context: Context, uri: Uri): Result<SkinImportReport> = runCatching {
        val root = skinsRoot(context).apply { mkdirs() }
        val tempDir = File(context.applicationContext.cacheDir, "skin_import_${System.currentTimeMillis()}").apply {
            mkdirs()
        }
        try {
            var totalBytes = 0L
            val resolver = context.applicationContext.contentResolver
            val stream = resolver.openInputStream(uri)
                ?: throw IllegalStateException("Tidak dapat membuka file ZIP skin")

            stream.use { rawIn ->
                ZipInputStream(rawIn).use { zis ->
                    val buffer = ByteArray(8192)
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val outFile = File(tempDir, entry.name)
                        if (!isChildPath(outFile, tempDir)) {
                            throw SecurityException("Arsip skin tidak aman (path keluar folder)")
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            var entryBytes = 0L
                            FileOutputStream(outFile).use { fos ->
                                while (true) {
                                    val read = zis.read(buffer)
                                    if (read <= 0) break
                                    entryBytes += read
                                    totalBytes += read
                                    if (entryBytes > MAX_ENTRY_BYTES || totalBytes > MAX_TOTAL_BYTES) {
                                        throw IllegalStateException("Ukuran file skin melebihi batas aman")
                                    }
                                    fos.write(buffer, 0, read)
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            // Cari skin_manifest.json di root atau satu level subfolder
            val manifestFile = File(tempDir, "skin_manifest.json").takeIf { it.isFile }
                ?: tempDir.listFiles()
                    ?.firstOrNull { it.isDirectory && File(it, "skin_manifest.json").isFile }
                    ?.let { File(it, "skin_manifest.json") }
                ?: throw IllegalArgumentException("File skin_manifest.json tidak ditemukan di dalam ZIP")

            val sourceDir = manifestFile.parentFile ?: tempDir
            val parsed = parseSkinManifestSafe(manifestFile.readText(Charsets.UTF_8), sourceDir)
                ?: throw IllegalArgumentException("Format skin_manifest.json tidak valid")

            val destDir = File(root, parsed.id)
            if (destDir.exists()) destDir.deleteRecursively()
            destDir.mkdirs()
            sourceDir.copyRecursively(destDir, overwrite = true)

            clearIconCache()
            val finalManifestFile = File(destDir, "skin_manifest.json")
            val loaded = parseSkinManifestSafe(finalManifestFile.readText(Charsets.UTF_8), destDir)
                ?: throw IllegalStateException("Gagal memuat ulang skin setelah ekstraksi")
            buildReport(loaded)
        } finally {
            runCatching { tempDir.deleteRecursively() }
        }
    }
}

/**
 * Helper ikon skin dengan fallback otomatis ke `ImageVector` bawaan jika aset ikon
 * tidak tersedia, berformat SVG tanpa rasterizer, atau dimatikan lewat Switch pengguna.
 */
@Composable
fun skinIcon(
    name: String,
    fallback: ImageVector,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    applyTintToBitmap: Boolean = false,
) {
    val tokens = Nx.tokens
    val skin = if (tokens.customSkinIconsEnabled) tokens.skin else null
    val bmp = remember(skin?.id, skin?.iconsDir?.absolutePath, name, tokens.skinRevision) {
        SkinManager.decodeIconBitmap(skin, name)
    }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = contentDescription,
            modifier = modifier,
            colorFilter = if (applyTintToBitmap && tint != Color.Unspecified) ColorFilter.tint(tint) else null,
        )
    } else {
        Icon(
            imageVector = fallback,
            contentDescription = contentDescription,
            modifier = modifier,
            tint = tint,
        )
    }
}
