package com.nexfm

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.NxThemeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PremiumImageViewer(
    initialFile: File,
    store: NxThemeStore,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val folderFiles = remember(initialFile.parent) {
        initialFile.parentFile?.listFiles { f ->
            f.isFile && f.name.lowercase().matches(Regex(".*\\.(jpg|jpeg|png|webp|bmp|gif|heic|avif)$"))
        }?.sortedBy { it.name.lowercase() } ?: listOf(initialFile)
    }

    var currentIndex by remember {
        mutableIntStateOf(folderFiles.indexOfFirst { it.absolutePath == initialFile.absolutePath }.coerceAtLeast(0))
    }
    val currentFile = folderFiles.getOrNull(currentIndex) ?: initialFile

    // Transform State
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var rotationAngle by remember { mutableFloatStateOf(0f) }
    var isFlippedHoriz by remember { mutableStateOf(false) }

    // Controls Visibility
    var showControls by remember { mutableStateOf(true) }
    var showExifDialog by remember { mutableStateOf(false) }
    var isSlideshowActive by remember { mutableStateOf(false) }
    var slideshowIntervalSec by remember { mutableIntStateOf(3) }
    var showSlideshowSettings by remember { mutableStateOf(false) }
    var showCropDialog by remember { mutableStateOf(false) }
    var swipeAccum by remember { mutableFloatStateOf(0f) }

    // Loaded Bitmap
    var loadedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var rawWidth by remember { mutableIntStateOf(0) }
    var rawHeight by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }

    // Reset transformations when switching image
    LaunchedEffect(currentFile.absolutePath, rotationAngle, isFlippedHoriz) {
        isLoading = true
        withContext(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(currentFile.absolutePath, opts)
            rawWidth = opts.outWidth
            rawHeight = opts.outHeight

            var sample = 1
            while (opts.outWidth / sample > 2560 || opts.outHeight / sample > 2560) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val baseBmp = BitmapFactory.decodeFile(currentFile.absolutePath, decodeOpts)
            if (baseBmp != null) {
                val matrix = Matrix().apply {
                    postRotate(rotationAngle)
                    if (isFlippedHoriz) postScale(-1f, 1f)
                }
                val transformed = Bitmap.createBitmap(baseBmp, 0, 0, baseBmp.width, baseBmp.height, matrix, true)
                loadedBitmap = transformed.asImageBitmap()
            } else {
                loadedBitmap = null
            }
        }
        isLoading = false
    }

    // Reset zoom and pan on file change
    LaunchedEffect(currentFile.absolutePath) {
        scale = 1f
        offsetX = 0f
        offsetY = 0f
        rotationAngle = 0f
        isFlippedHoriz = false
    }

    // Slideshow Runner
    LaunchedEffect(isSlideshowActive, currentIndex, slideshowIntervalSec) {
        if (isSlideshowActive && folderFiles.size > 1) {
            delay(slideshowIntervalSec * 1000L)
            currentIndex = (currentIndex + 1) % folderFiles.size
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Main Image with Pinch-to-zoom (up to 500%), Double-tap zoom, and Pan
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(currentFile.absolutePath) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.85f, 5.0f)
                        if (scale > 1f) {
                            val maxPanX = (size.width * (scale - 1f)) / 2f
                            val maxPanY = (size.height * (scale - 1f)) / 2f
                            offsetX = (offsetX + pan.x).coerceIn(-maxPanX, maxPanX)
                            offsetY = (offsetY + pan.y).coerceIn(-maxPanY, maxPanY)
                        } else {
                            offsetX = 0f
                            offsetY = 0f
                        }
                    }
                }
                .pointerInput(currentFile.absolutePath, folderFiles.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { swipeAccum = 0f },
                        onDragEnd = {
                            if (scale <= 1.05f && folderFiles.size > 1) {
                                if (swipeAccum < -90f && currentIndex < folderFiles.lastIndex) {
                                    currentIndex++
                                } else if (swipeAccum > 90f && currentIndex > 0) {
                                    currentIndex--
                                }
                            }
                            swipeAccum = 0f
                        },
                        onDragCancel = { swipeAccum = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            if (scale <= 1.05f) {
                                change.consume()
                                swipeAccum += dragAmount
                            }
                        },
                    )
                }
                .pointerInput(currentFile.absolutePath) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offsetX = 0f
                                offsetY = 0f
                            } else {
                                scale = 2.5f
                            }
                        },
                        onTap = {
                            showControls = !showControls
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = t.accent)
            } else if (loadedBitmap != null) {
                Image(
                    bitmap = loadedBitmap!!,
                    contentDescription = currentFile.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        },
                )
            } else {
                Text("Gagal memuat gambar", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
            }
        }

        // Floating Zoom % Badge (tap to reset 100%)
        AnimatedVisibility(
            visible = scale > 1.05f,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 74.dp, end = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .border(1.dp, t.accent.copy(alpha = 0.65f), CircleShape)
                    .clickable {
                        scale = 1f
                        offsetX = 0f
                        offsetY = 0f
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    "${(scale * 100).toInt()}% · Reset",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Top Navigation Bar
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(8.dp),
                shape = RoundedCornerShape(18.dp),
                strong = true,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = t.palette.text)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            currentFile.name,
                            color = t.palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${currentIndex + 1} / ${folderFiles.size} · ${Formatter.formatShortFileSize(ctx, currentFile.length())}",
                            color = t.palette.muted,
                            fontSize = 11.sp,
                        )
                    }
                    IconButton(onClick = { showExifDialog = true }) {
                        Icon(Icons.Rounded.Info, contentDescription = "Info EXIF", tint = t.palette.text)
                    }
                    IconButton(onClick = { showSlideshowSettings = true }) {
                        Icon(Icons.Rounded.Timer, contentDescription = "Interval Slideshow", tint = t.palette.text)
                    }
                    IconButton(onClick = {
                        isSlideshowActive = !isSlideshowActive
                        if (isSlideshowActive) showControls = false
                    }) {
                        Icon(
                            if (isSlideshowActive) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = "Slideshow",
                            tint = if (isSlideshowActive) t.accent else t.palette.text,
                        )
                    }
                }
            }
        }

        // Bottom Quick Tools Toolbar
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp),
                shape = RoundedCornerShape(22.dp),
                strong = true,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Previous Image
                    IconButton(
                        onClick = {
                            if (currentIndex > 0) currentIndex--
                        },
                        enabled = currentIndex > 0,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.NavigateBefore,
                            contentDescription = "Sebelumnya",
                            tint = if (currentIndex > 0) t.accent else t.palette.muted.copy(0.3f),
                        )
                    }

                    // Rotate 90°
                    IconButton(onClick = { rotationAngle = (rotationAngle + 90f) % 360f }) {
                        Icon(Icons.Rounded.RotateRight, contentDescription = "Putar 90°", tint = t.palette.text)
                    }

                    // Flip Horizontal
                    IconButton(onClick = { isFlippedHoriz = !isFlippedHoriz }) {
                        Icon(Icons.Rounded.Flip, contentDescription = "Balik Cermin", tint = t.palette.text)
                    }

                    // Crop Quick Tool
                    IconButton(onClick = { showCropDialog = true }) {
                        Icon(Icons.Rounded.Crop, contentDescription = "Potong Gambar", tint = t.palette.text)
                    }

                    // Set as Wallpaper (connected to "Samakan dengan Wallpaper" checkbox)
                    IconButton(onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                store.importBackground(Uri.fromFile(currentFile))
                            }
                            if (ok) {
                                store.setV3Setting("sync_wallpaper", true)
                            }
                            android.widget.Toast.makeText(
                                ctx,
                                if (ok) "Wallpaper diterapkan & sinkronisasi diaktifkan" else "Gagal memasang wallpaper",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }) {
                        Icon(Icons.Rounded.Wallpaper, contentDescription = "Jadikan Wallpaper Aplikasi", tint = t.accent)
                    }

                    // Next Image
                    IconButton(
                        onClick = {
                            if (currentIndex < folderFiles.lastIndex) currentIndex++
                        },
                        enabled = currentIndex < folderFiles.lastIndex,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.NavigateNext,
                            contentDescription = "Berikutnya",
                            tint = if (currentIndex < folderFiles.lastIndex) t.accent else t.palette.muted.copy(0.3f),
                        )
                    }
                }
            }
        }
    }

    // EXIF & File Info Dialog
    if (showExifDialog) {
        val exifData = remember(currentFile.absolutePath) {
            runCatching {
                val exif = ExifInterface(currentFile.absolutePath)
                val sdf = SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale.getDefault())
                val latLong = FloatArray(2)
                @Suppress("DEPRECATION")
                val hasLoc = exif.getLatLong(latLong)
                val locText = if (hasLoc) {
                    "${"%.5f".format(Locale.US, latLong[0])}, ${"%.5f".format(Locale.US, latLong[1])}"
                } else {
                    "-"
                }
                listOf(
                    "Nama Berkas" to currentFile.name,
                    "Lokasi Berkas" to currentFile.absolutePath,
                    "Resolusi Asli" to "${rawWidth}x${rawHeight} piksel",
                    "Ukuran Berkas" to "${Formatter.formatShortFileSize(ctx, currentFile.length())} (${currentFile.length()} bytes)",
                    "Waktu Modifikasi" to sdf.format(Date(currentFile.lastModified())),
                    "Lokasi GPS" to locText,
                    "Model Kamera" to (exif.getAttribute(ExifInterface.TAG_MODEL) ?: "-"),
                    "Produsen" to (exif.getAttribute(ExifInterface.TAG_MAKE) ?: "-"),
                    "ISO" to (exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS) ?: "-"),
                    "Bukaan (Aperture)" to (exif.getAttribute(ExifInterface.TAG_F_NUMBER) ?: "-"),
                    "Waktu Rana (Shutter)" to (exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME) ?: "-"),
                )
            }.getOrElse {
                listOf("Nama" to currentFile.name, "Error" to (it.message ?: "Tidak ada info EXIF"))
            }
        }

        AlertDialog(
            onDismissRequest = { showExifDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = t.accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Metadata & EXIF Gambar", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    exifData.forEach { (label, value) ->
                        Column {
                            Text(label, color = t.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text(value, color = t.palette.text, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExifDialog = false }) {
                    Text("Tutup", color = t.accent, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    // Slideshow Interval Settings Dialog
    if (showSlideshowSettings) {
        AlertDialog(
            onDismissRequest = { showSlideshowSettings = false },
            title = { Text("Interval Slideshow", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Jeda antar gambar: $slideshowIntervalSec detik", color = t.palette.text, fontSize = 13.sp)
                    Slider(
                        value = slideshowIntervalSec.toFloat(),
                        onValueChange = { slideshowIntervalSec = it.toInt().coerceIn(2, 15) },
                        valueRange = 2f..15f,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        listOf(2, 3, 5, 8, 10).forEach { sec ->
                            val sel = slideshowIntervalSec == sec
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) t.accent else t.palette.variant.copy(alpha = 0.45f))
                                    .clickable { slideshowIntervalSec = sec }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text("${sec}d", color = if (sel) t.onAccent else t.palette.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showSlideshowSettings = false
                    isSlideshowActive = true
                    showControls = false
                }) {
                    Text("Mulai", color = t.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSlideshowSettings = false }) {
                    Text("Tutup", color = t.palette.muted)
                }
            },
        )
    }

    // Crop Quick Tool Dialog (saves a new _cropped.jpg file so original stays safe)
    if (showCropDialog) {
        fun cropAndSave(aspectW: Float, aspectH: Float, label: String) {
            showCropDialog = false
            scope.launch {
                val outFile = withContext(Dispatchers.IO) {
                    runCatching {
                        val src = BitmapFactory.decodeFile(currentFile.absolutePath) ?: return@runCatching null
                        val mat = Matrix().apply {
                            postRotate(rotationAngle)
                            if (isFlippedHoriz) postScale(-1f, 1f)
                        }
                        val rot = Bitmap.createBitmap(src, 0, 0, src.width, src.height, mat, true)
                        val targetRatio = aspectW / aspectH
                        val srcRatio = rot.width.toFloat() / rot.height.toFloat()
                        val cropW: Int
                        val cropH: Int
                        if (srcRatio > targetRatio) {
                            cropH = rot.height
                            cropW = (cropH * targetRatio).toInt().coerceIn(1, rot.width)
                        } else {
                            cropW = rot.width
                            cropH = (cropW / targetRatio).toInt().coerceIn(1, rot.height)
                        }
                        val x = ((rot.width - cropW) / 2).coerceAtLeast(0)
                        val y = ((rot.height - cropH) / 2).coerceAtLeast(0)
                        val cropped = Bitmap.createBitmap(rot, x, y, cropW, cropH)
                        val dest = File(
                            currentFile.parentFile ?: ctx.filesDir,
                            "${currentFile.nameWithoutExtension}_crop_${label}_${System.currentTimeMillis() % 10000}.jpg",
                        )
                        dest.outputStream().use { cropped.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                        dest
                    }.getOrNull()
                }
                android.widget.Toast.makeText(
                    ctx,
                    if (outFile != null) "Disimpan: ${outFile.name}" else "Gagal memotong gambar",
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            }
        }
        AlertDialog(
            onDismissRequest = { showCropDialog = false },
            title = { Text("Potong Gambar (Center Crop)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("File asli tetap aman; hasil disimpan sebagai salinan baru.", color = t.palette.muted, fontSize = 12.sp)
                    listOf(
                        Triple(1f, 1f, "1x1") to "Persegi 1:1 (Avatar/IG)",
                        Triple(4f, 5f, "4x5") to "Potret 4:5 (Feed)",
                        Triple(16f, 9f, "16x9") to "Lanskap 16:9 (Wallpaper)",
                        Triple(9f, 16f, "9x16") to "Vertikal 9:16 (Story/Layar HP)",
                    ).forEach { (ratio, label) ->
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            onClick = { cropAndSave(ratio.first, ratio.second, ratio.third) },
                        ) {
                            Text(label, color = t.palette.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCropDialog = false }) { Text("Batal", color = t.palette.muted) }
            },
        )
    }
}
