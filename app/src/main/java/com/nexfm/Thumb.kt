package com.nexfm

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.provider.MediaStore
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object Thumb {
    private val cache = LruCache<String, ImageBitmap>(120)
    private val imgExt = Regex(".*\\.(jpg|jpeg|png|gif|webp|bmp)$")
    private val vidExt = Regex(".*\\.(mp4|mkv|webm|3gp|avi|mov|ts|m4v)$")

    fun supports(file: File?): Boolean {
        if (file == null || file.isDirectory) return false
        val n = file.name.lowercase()
        return n.matches(imgExt) || n.endsWith(".apk") || n.matches(Audio.EXT) || n.matches(vidExt)
    }

    suspend fun load(ctx: Context, file: File, px: Int): ImageBitmap? {
        val key = "${file.path}:${file.lastModified()}"
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it }
            val n = file.name.lowercase()
            val bmp: Bitmap? = runCatching {
                when {
                    n.endsWith(".apk") -> {
                        val pm = ctx.packageManager
                        val info = pm.getPackageArchiveInfo(file.path, 0)
                        if (info != null) {
                            info.applicationInfo?.sourceDir = file.path
                            info.applicationInfo?.publicSourceDir = file.path
                            drawableToBitmap(info.applicationInfo?.loadIcon(pm), px)
                        } else null
                    }
                    n.matches(vidExt) -> {
                        @Suppress("DEPRECATION")
                        ThumbnailUtils.createVideoThumbnail(file.path, MediaStore.Images.Thumbnails.MINI_KIND)
                            ?.let { ThumbnailUtils.extractThumbnail(it, px, px) }
                    }
                    n.matches(Audio.EXT) -> {
                        val mmr = MediaMetadataRetriever()
                        try {
                            mmr.setDataSource(file.path)
                            val pic = mmr.embeddedPicture
                            if (pic != null) decode(null, pic, px)?.let { ThumbnailUtils.extractThumbnail(it, px, px) } else null
                        } finally {
                            mmr.release()
                        }
                    }
                    else -> decode(file.path, null, px)?.let { ThumbnailUtils.extractThumbnail(it, px, px) }
                }
            }.getOrNull()
            val ib = bmp?.asImageBitmap()
            if (ib != null) cache.put(key, ib)
            ib
        }
    }

    private fun drawableToBitmap(d: Drawable?, px: Int): Bitmap? {
        if (d == null) return null
        if (d is BitmapDrawable && d.bitmap != null) {
            return Bitmap.createScaledBitmap(d.bitmap, px, px, true)
        }
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        d.setBounds(0, 0, px, px)
        d.draw(c)
        return bmp
    }

    private fun decode(path: String?, bytes: ByteArray?, px: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (path != null) BitmapFactory.decodeFile(path, o)
        else if (bytes != null) BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) return null
        o.inSampleSize = maxOf(1, minOf(o.outWidth, o.outHeight) / maxOf(1, px))
        o.inJustDecodeBounds = false
        return if (path != null) BitmapFactory.decodeFile(path, o)
        else if (bytes != null) BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        else null
    }
}

@Composable
fun rememberFileThumb(file: File?): ImageBitmap? {
    val ctx = LocalContext.current
    val px = with(LocalDensity.current) { 36.dp.roundToPx() }
    val key = if (file != null && Thumb.supports(file)) "${file.path}:${file.lastModified()}" else null
    val thumb by produceState<ImageBitmap?>(null, key) {
        value = if (file != null && key != null) Thumb.load(ctx, file, px) else null
    }
    return thumb
}
