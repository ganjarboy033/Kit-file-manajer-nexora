package com.nexfm

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.roundToInt

enum class PdfTheme(val label: String, val bg: Color, val tint: Color) {
    LIGHT("Terang", Color(0xFFF8FAFC), Color.Black),
    SEPIA("Sepia", Color(0xFFFBF0D9), Color(0xFF5F4B32)),
    NIGHT("Malam", Color(0xFF0F172A), Color(0xFFE2E8F0)),
}

@Composable
fun PremiumPdfViewer(
    file: File,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val t = Nx.tokens
    val scope = rememberCoroutineScope()

    var pageIndex by remember(file.path) { mutableIntStateOf(0) }
    var currentTheme by remember { mutableStateOf(PdfTheme.LIGHT) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var showControls by remember { mutableStateOf(true) }
    var showTtsSettings by remember { mutableStateOf(false) }
    var showToolsDialog by remember { mutableStateOf(false) }
    val bmPrefs = remember(ctx) { ctx.getSharedPreferences("gz_pdf_bookmarks", Context.MODE_PRIVATE) }
    val bmKey = remember(file.absolutePath) { "bm_${file.absolutePath.hashCode()}" }
    var bookmarkedPages by remember(file.absolutePath) {
        mutableStateOf(
            bmPrefs.getStringSet(bmKey, emptySet()).orEmpty()
                .mapNotNull { it.toIntOrNull() }
                .toSet(),
        )
    }
    var toolBusy by remember { mutableStateOf(false) }

    // TTS Preferences
    val prefs = remember(ctx) { ctx.getSharedPreferences("gz_pdf_tts", Context.MODE_PRIVATE) }
    var speechRate by remember { mutableFloatStateOf(prefs.getFloat("speech_rate", 1.0f)) }
    var speechPitch by remember { mutableFloatStateOf(prefs.getFloat("speech_pitch", 1.0f)) }
    var isTtsPlaying by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var isTtsReady by remember { mutableStateOf(false) }

    // Initialize Native Android TextToSpeech
    DisposableEffect(ctx) {
        var tts: TextToSpeech? = null
        tts = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("id", "ID")
                tts?.setSpeechRate(speechRate)
                tts?.setPitch(speechPitch)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { isTtsPlaying = false }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { isTtsPlaying = false }
                })
                ttsEngine = tts
                isTtsReady = true
            }
        }
        onDispose {
            tts?.stop()
            tts?.shutdown()
        }
    }

    // PDF Renderer Holder
    val holder = remember(file.path) {
        runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            pfd to renderer
        }.getOrNull()
    }

    DisposableEffect(file.path) {
        onDispose {
            runCatching { holder?.second?.close() }
            runCatching { holder?.first?.close() }
        }
    }

    if (holder == null) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Gagal membuka dokumen PDF", color = Color.White, fontWeight = FontWeight.Bold)
                PrimaryButton(text = "Kembali", onClick = onBack)
            }
        }
        return
    }

    val renderer = holder.second
    val pageCount = renderer.pageCount.coerceAtLeast(1)

    // Rendered Bitmap for Current Page
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(true) }

    LaunchedEffect(file.path, pageIndex, currentTheme) {
        isRendering = true
        withContext(Dispatchers.IO) {
            runCatching {
                renderer.openPage(pageIndex.coerceIn(0, pageCount - 1)).use { page ->
                    val w = (page.width * 2).coerceAtMost(2000)
                    val h = (page.height * 2).coerceAtMost(3000)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val fillCol = when (currentTheme) {
                        PdfTheme.LIGHT -> AndroidColor.WHITE
                        PdfTheme.SEPIA -> AndroidColor.rgb(251, 240, 217)
                        PdfTheme.NIGHT -> AndroidColor.rgb(15, 23, 42)
                    }
                    bmp.eraseColor(fillCol)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    pageBitmap = bmp
                }
            }
        }
        isRendering = false
    }

    // TTS speech function
    fun speakCurrentPage() {
        if (!isTtsReady || ttsEngine == null) return
        val textToSpeak = "Halaman ${pageIndex + 1} dari $pageCount. Dokumen ${file.nameWithoutExtension}."
        ttsEngine?.setSpeechRate(speechRate)
        ttsEngine?.setPitch(speechPitch)
        ttsEngine?.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, "page_$pageIndex")
        isTtsPlaying = true
    }

    fun stopTts() {
        ttsEngine?.stop()
        isTtsPlaying = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(currentTheme.bg),
    ) {
        // PDF Page Display with Pinch-to-zoom (up to 500%), double-tap and pan
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pageIndex) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.9f, 5.0f)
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
                .pointerInput(pageIndex) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offsetX = 0f
                                offsetY = 0f
                            } else {
                                scale = 2.4f
                            }
                        },
                        onTap = { showControls = !showControls },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (isRendering) {
                CircularProgressIndicator(color = t.accent)
            } else if (pageBitmap != null) {
                Image(
                    bitmap = pageBitmap!!.asImageBitmap(),
                    contentDescription = "Halaman ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        },
                )
            }
        }

        // Top Control Bar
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
                            file.name,
                            color = t.palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "Halaman ${pageIndex + 1} dari $pageCount",
                            color = t.palette.muted,
                            fontSize = 11.sp,
                        )
                    }
                    // Theme Switcher (Light / Sepia / Night)
                    IconButton(
                        onClick = {
                            currentTheme = when (currentTheme) {
                                PdfTheme.LIGHT -> PdfTheme.SEPIA
                                PdfTheme.SEPIA -> PdfTheme.NIGHT
                                PdfTheme.NIGHT -> PdfTheme.LIGHT
                            }
                        },
                    ) {
                        Icon(
                            when (currentTheme) {
                                PdfTheme.LIGHT -> Icons.Rounded.LightMode
                                PdfTheme.SEPIA -> Icons.Rounded.Brightness4
                                PdfTheme.NIGHT -> Icons.Rounded.DarkMode
                            },
                            contentDescription = "Ganti Tema Baca",
                            tint = t.accent,
                        )
                    }
                    // Bookmark Toggle
                    val isBookmarked = pageIndex in bookmarkedPages
                    IconButton(
                        onClick = {
                            val next = if (isBookmarked) bookmarkedPages - pageIndex else bookmarkedPages + pageIndex
                            bookmarkedPages = next
                            bmPrefs.edit().putStringSet(bmKey, next.map { it.toString() }.toSet()).apply()
                            Toast.makeText(
                                ctx,
                                if (!isBookmarked) "Halaman ${pageIndex + 1} ditandai" else "Bookmark dihapus",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    ) {
                        Icon(
                            if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Bookmark Halaman",
                            tint = if (isBookmarked) t.accent else t.palette.text,
                        )
                    }
                    // PDF Tools (Export PNG, Split Page, Images to PDF)
                    IconButton(onClick = { showToolsDialog = true }) {
                        Icon(Icons.Rounded.Build, contentDescription = "Alat PDF", tint = t.palette.text)
                    }
                    // TTS Audio Controls
                    IconButton(onClick = { showTtsSettings = true }) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Setelan Suara TTS", tint = t.palette.text)
                    }
                }
            }
        }

        // Bottom TTS Floating Player & Page Navigation
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Floating TTS Player Bar
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    strong = true,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = t.accent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Bacakan (TTS Offline)",
                                color = t.palette.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (isTtsPlaying) stopTts() else speakCurrentPage() }) {
                                Icon(
                                    if (isTtsPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play/Pause TTS",
                                    tint = t.accent,
                                )
                            }
                            IconButton(onClick = { stopTts() }) {
                                Icon(Icons.Rounded.Stop, contentDescription = "Stop TTS", tint = t.palette.muted)
                            }
                        }
                    }
                }

                // Page Navigation Bar
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    strong = true,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = {
                                if (pageIndex > 0) {
                                    pageIndex--
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                    if (isTtsPlaying) speakCurrentPage()
                                }
                            },
                            enabled = pageIndex > 0,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.NavigateBefore,
                                contentDescription = "Sebelumnya",
                                tint = if (pageIndex > 0) t.accent else t.palette.muted.copy(0.3f),
                            )
                        }
                        Text(
                            "${pageIndex + 1} / $pageCount",
                            color = t.palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                        IconButton(
                            onClick = {
                                if (pageIndex < pageCount - 1) {
                                    pageIndex++
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                    if (isTtsPlaying) speakCurrentPage()
                                }
                            },
                            enabled = pageIndex < pageCount - 1,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.NavigateNext,
                                contentDescription = "Berikutnya",
                                tint = if (pageIndex < pageCount - 1) t.accent else t.palette.muted.copy(0.3f),
                            )
                        }
                    }
                }
            }
        }
    }

    // TTS Voice & Pitch Settings Dialog
    if (showTtsSettings) {
        AlertDialog(
            onDismissRequest = { showTtsSettings = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = t.accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Pengaturan Suara Bacakan (TTS)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        "Sesuaikan nada dan kecepatan pembacaan Text-to-Speech bawaan Android.",
                        color = t.palette.muted,
                        fontSize = 12.sp,
                    )

                    // Speed Rate Slider
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Kecepatan Baca (Speed Rate):", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("${"%.1f".format(speechRate)}x", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Slider(
                            value = speechRate,
                            onValueChange = {
                                speechRate = it
                                prefs.edit().putFloat("speech_rate", it).apply()
                                ttsEngine?.setSpeechRate(it)
                            },
                            valueRange = 0.5f..2.0f,
                        )
                    }

                    // Pitch Slider
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Nada Suara (Pitch):", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("${"%.1f".format(speechPitch)}x", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Slider(
                            value = speechPitch,
                            onValueChange = {
                                speechPitch = it
                                prefs.edit().putFloat("speech_pitch", it).apply()
                                ttsEngine?.setPitch(it)
                            },
                            valueRange = 0.5f..2.0f,
                        )
                    }

                    // Reset to default button
                    TextButton(
                        onClick = {
                            speechRate = 1.0f
                            speechPitch = 1.0f
                            prefs.edit().putFloat("speech_rate", 1.0f).putFloat("speech_pitch", 1.0f).apply()
                            ttsEngine?.setSpeechRate(1.0f)
                            ttsEngine?.setPitch(1.0f)
                        },
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset Default (1.0x)", fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTtsSettings = false }) {
                    Text("Selesai", color = t.accent, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    // PDF Tools Dialog (Offline: Export PNG, Split Current Page to PDF, Images in Folder to PDF)
    if (showToolsDialog) {
        AlertDialog(
            onDismissRequest = { if (!toolBusy) showToolsDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = t.accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Alat PDF Offline", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (bookmarkedPages.isNotEmpty()) {
                        Text(
                            "Lompat ke Bookmark:",
                            color = t.accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            bookmarkedPages.sorted().take(6).forEach { bp ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(t.accent.copy(alpha = 0.2f))
                                        .clickable {
                                            pageIndex = bp.coerceIn(0, pageCount - 1)
                                            showToolsDialog = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Text("${bp + 1}", color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            if (toolBusy || pageBitmap == null) return@GlassSurface
                            toolBusy = true
                            scope.launch {
                                val out = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val dir = File(file.parentFile ?: ctx.filesDir, "${file.nameWithoutExtension}_png").apply { mkdirs() }
                                        val dest = File(dir, "halaman_${pageIndex + 1}.png")
                                        FileOutputStream(dest).use { fos ->
                                            pageBitmap!!.compress(Bitmap.CompressFormat.PNG, 95, fos)
                                        }
                                        dest
                                    }.getOrNull()
                                }
                                toolBusy = false
                                showToolsDialog = false
                                Toast.makeText(
                                    ctx,
                                    if (out != null) "Tersimpan: ${out.parentFile?.name}/${out.name}" else "Gagal mengekspor gambar",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("PDF ke Gambar (PNG)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Ekspor halaman ${pageIndex + 1} menjadi berkas PNG resolusi tinggi", color = t.palette.muted, fontSize = 11.sp)
                        }
                    }

                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            if (toolBusy || pageBitmap == null) return@GlassSurface
                            toolBusy = true
                            scope.launch {
                                val out = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val bmp = pageBitmap!!
                                        val doc = PdfDocument()
                                        val info = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, 1).create()
                                        val pg = doc.startPage(info)
                                        pg.canvas.drawBitmap(bmp, 0f, 0f, null)
                                        doc.finishPage(pg)
                                        val dest = File(file.parentFile ?: ctx.filesDir, "${file.nameWithoutExtension}_hal_${pageIndex + 1}.pdf")
                                        FileOutputStream(dest).use { fos -> doc.writeTo(fos) }
                                        doc.close()
                                        dest
                                    }.getOrNull()
                                }
                                toolBusy = false
                                showToolsDialog = false
                                Toast.makeText(
                                    ctx,
                                    if (out != null) "Halaman dipisah: ${out.name}" else "Gagal memisahkan halaman",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Pisah Halaman Ini (Split PDF)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Simpan halaman ${pageIndex + 1} sebagai dokumen PDF tersendiri", color = t.palette.muted, fontSize = 11.sp)
                        }
                    }

                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            if (toolBusy) return@GlassSurface
                            toolBusy = true
                            scope.launch {
                                val out = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val imgs = file.parentFile?.listFiles { f ->
                                            f.isFile && f.name.lowercase(Locale.ROOT).matches(Regex(".*\\.(jpg|jpeg|png|webp)$"))
                                        }?.sortedBy { it.name.lowercase(Locale.ROOT) }.orEmpty()
                                        if (imgs.isEmpty()) return@runCatching null
                                        val doc = PdfDocument()
                                        imgs.take(20).forEachIndexed { idx, imgFile ->
                                            val bmp = BitmapFactory.decodeFile(imgFile.absolutePath) ?: return@forEachIndexed
                                            val info = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, idx + 1).create()
                                            val pg = doc.startPage(info)
                                            pg.canvas.drawBitmap(bmp, 0f, 0f, null)
                                            doc.finishPage(pg)
                                            bmp.recycle()
                                        }
                                        val dest = File(file.parentFile ?: ctx.filesDir, "gambar_gabungan_${System.currentTimeMillis() % 10000}.pdf")
                                        FileOutputStream(dest).use { fos -> doc.writeTo(fos) }
                                        doc.close()
                                        dest
                                    }.getOrNull()
                                }
                                toolBusy = false
                                showToolsDialog = false
                                Toast.makeText(
                                    ctx,
                                    if (out != null) "PDF dibuat: ${out.name}" else "Tidak ada gambar di folder ini",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Gambar di Folder → PDF", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Gabungkan hingga 20 gambar di folder yang sama ke 1 PDF baru", color = t.palette.muted, fontSize = 11.sp)
                        }
                    }

                    if (toolBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = t.accent)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { if (!toolBusy) showToolsDialog = false }) {
                    Text("Tutup", color = t.accent, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}
