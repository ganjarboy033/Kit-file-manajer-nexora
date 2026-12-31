package com.nexfm.ui.theme

import android.content.Context
import android.graphics.Bitmap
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
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import java.io.File

/**
 * Penyedia ikon SVG skin berbasis Coil + coil-svg tanpa tint,
 * dengan dukungan ikon asli APK dari PackageManager dan fallback Material.
 */
object SkinIconProvider {
    @Volatile
    private var svgLoader: ImageLoader? = null
    private val apkIconCache = object : LruCache<String, ImageBitmap>(48) {}

    val SUPPORTED_SVG_KEYS = setOf(
        "ic_folder",
        "ic_folder_open",
        "ic_file_zip",
        "ic_file_doc",
        "ic_file_code",
        "ic_file_image",
        "ic_file_apk",
    )

    fun imageLoader(context: Context): ImageLoader {
        val existing = svgLoader
        if (existing != null) return existing
        return synchronized(this) {
            svgLoader ?: ImageLoader.Builder(context.applicationContext)
                .components {
                    add(SvgDecoder.Factory())
                }
                .crossfade(false)
                .build()
                .also { svgLoader = it }
        }
    }

    /** Cari berkas ikon SVG di `filesDir/skins/<skin_id>/icons/`. */
    fun svgFileFor(context: Context, skinId: String?, iconName: String): File? {
        if (skinId.isNullOrBlank()) return null
        val safe = iconName.lowercase().replace(Regex("[^a-z0-9_\\-]"), "")
        if (safe.isEmpty()) return null
        val dir = File(File(context.applicationContext.filesDir, "skins"), "$skinId/icons")
        if (!dir.isDirectory) return null
        val direct = File(dir, "$safe.svg")
        if (direct.isFile && direct.length() > 0L) return direct
        val aliases = SkinManifest.ICON_ALIASES[safe].orEmpty()
        for (a in aliases) {
            val f = File(dir, "$a.svg")
            if (f.isFile && f.length() > 0L) return f
        }
        return null
    }

    /** Muat ikon APK asli melalui PackageManager (cached). */
    fun loadApkIcon(context: Context, apkFile: File): ImageBitmap? {
        if (!apkFile.isFile || !apkFile.name.endsWith(".apk", ignoreCase = true)) return null
        val key = "${apkFile.absolutePath}:${apkFile.lastModified()}:${apkFile.length()}"
        apkIconCache.get(key)?.let { return it }
        val loaded = runCatching {
            val pm = context.packageManager
            val info = pm.getPackageArchiveInfo(apkFile.absolutePath, 0) ?: return@runCatching null
            val appInfo = info.applicationInfo ?: return@runCatching null
            appInfo.sourceDir = apkFile.absolutePath
            appInfo.publicSourceDir = apkFile.absolutePath
            val bmp: Bitmap = appInfo.loadIcon(pm).toBitmap(96, 96)
            bmp.asImageBitmap()
        }.getOrNull()
        if (loaded != null) apkIconCache.put(key, loaded)
        return loaded
    }

    fun clearCaches() {
        apkIconCache.evictAll()
    }
}

/**
 * Render ikon dengan urutan prioritas:
 * 1) Ikon SVG skin aktif via Coil + coil-svg (tanpa tint agar warna asli terjaga)
 * 2) Ikon raster skin aktif (PNG/WebP/JPG)
 * 3) Fallback ke ikon Material (`fallback`).
 */
@Composable
fun SkinSvgOrFallbackIcon(
    name: String,
    fallback: ImageVector,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    applyTintToBitmap: Boolean = false,
) {
    val ctx = LocalContext.current
    val tokens = Nx.tokens
    val skin = if (tokens.customSkinIconsEnabled) tokens.skin else null
    val svgFile = remember(skin?.id, name, tokens.skinRevision) {
        SkinIconProvider.svgFileFor(ctx, skin?.id, name)
    }
    if (svgFile != null) {
        val loader = remember(ctx) { SkinIconProvider.imageLoader(ctx) }
        val req = remember(svgFile.absolutePath, tokens.skinRevision) {
            ImageRequest.Builder(ctx)
                .data(svgFile)
                .setParameter("rev", tokens.skinRevision)
                .build()
        }
        // SVG dirender tanpa tint (colorFilter = null) agar warna asli terjaga
        AsyncImage(
            model = req,
            imageLoader = loader,
            contentDescription = contentDescription,
            modifier = modifier,
            colorFilter = null,
        )
        return
    }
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
