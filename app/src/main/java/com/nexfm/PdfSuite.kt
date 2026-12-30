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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
    val density = LocalDensity.current

    var pageIndex by remember(file.path) { mutableIntStateOf(0) }
    var currentTheme by remember { mutableStateOf(PdfTheme.LIGHT) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var fitWidthMode by remember { mutableStateOf(true) }
    var verticalScrollMode by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }

    // Dialog States
    var showTtsSettings by remember { mutableStateOf(false) }
    var showToolsDialog by remember { mutableStateOf(false) }
    var showTocDialog by remember { mutableStateOf(false) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var showAnnotToolbar by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var showCompressDialog by remember { mutableStateOf(false) }
    var showOrganizeDialog by remember { mutableStateOf(false) }
    var pendingNotePos by remember { mutableStateOf<Pair<NormPoint, Boolean>?>(null) } // Boolean = isFormText
    var noteDraftText by remember { mutableStateOf("") }
    var activeNoteView by remember { mutableStateOf<PdfStickyNote?>(null) }

    // Annotation State (persisted per file)
    var activeTool by remember { mutableStateOf(PdfAnnotTool.NONE) }
    var activeColor by remember { mutableStateOf(Color(0xFFEF4444)) }
    val loadedAnn = remember(file.absolutePath) { PdfAnnotationStore.load(ctx, file.absolutePath) }
    var strokesByPage by remember(file.absolutePath) { mutableStateOf(loadedAnn.first) }
    var notesByPage by remember(file.absolutePath) { mutableStateOf(loadedAnn.second) }
    val liveStrokePoints = remember { mutableStateListOf<NormPoint>() }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    // Magnifier Loupe State
    var loupeEnabled by remember { mutableStateOf(false) }
    var loupePos by remember { mutableStateOf<Offset?>(null) }

    // Offline Text Extraction (for real search + real TTS)
    var extractedText by remember(file.absolutePath) { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    LaunchedEffect(file.absolutePath) {
        extractedText = withContext(Dispatchers.IO) { PdfTextExtractor.extractReadableText(file) }
    }

    // Bookmarks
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

    // Shared background TTS controller (continues in IslandBar when leaving PDF)
    LaunchedEffect(ctx) { PdfTtsController.ensureInit(ctx) }
    val speechRate = PdfTtsController.speechRate
    val speechPitch = PdfTtsController.speechPitch
    val isTtsPlaying = PdfTtsController.isPlaying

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

    fun persistAnnotations() {
        PdfAnnotationStore.save(ctx, file.absolutePath, strokesByPage, notesByPage)
    }

    fun speakPageAt(targetPage: Int) {
        val safePage = targetPage.coerceIn(0, pageCount - 1)
        pageIndex = safePage
        val pageText = if (extractedText.length > 40) {
            val chunkSize = (extractedText.length / pageCount).coerceAtLeast(280)
            val start = (safePage * chunkSize).coerceIn(0, (extractedText.length - 1).coerceAtLeast(0))
            val end = (start + minOf(chunkSize, 1200)).coerceAtMost(extractedText.length)
            extractedText.substring(start, end)
        } else {
            "Halaman ${safePage + 1} dari $pageCount. Dokumen ${file.nameWithoutExtension}."
        }
        PdfTtsController.loadPageContent(
            ctx = ctx,
            name = file.nameWithoutExtension,
            pageIdx = safePage,
            pageCount = pageCount,
            text = pageText,
            autoPlay = true,
            onAdvancePage = if (safePage + 1 < pageCount) {
                { nextPage -> speakPageAt(nextPage) }
            } else {
                null
            },
        )
    }

    fun speakCurrentPage() = speakPageAt(pageIndex)

    fun stopTts() {
        PdfTtsController.stopAndDismiss()
    }

    var swipeAccum by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(currentTheme.bg),
    ) {
        // Main PDF Page Surface + Annotations Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(pageIndex, activeTool, loupeEnabled) {
                    if (activeTool != PdfAnnotTool.NONE || loupeEnabled) return@pointerInput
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
                .pointerInput(pageIndex, activeTool, loupeEnabled, pageCount, verticalScrollMode) {
                    if (activeTool != PdfAnnotTool.NONE || loupeEnabled || verticalScrollMode) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { swipeAccum = 0f },
                        onDragEnd = {
                            if (scale <= 1.05f && pageCount > 1) {
                                if (swipeAccum < -90f && pageIndex < pageCount - 1) {
                                    pageIndex++; scale = 1f; offsetX = 0f; offsetY = 0f
                                } else if (swipeAccum > 90f && pageIndex > 0) {
                                    pageIndex--; scale = 1f; offsetX = 0f; offsetY = 0f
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
                .pointerInput(pageIndex, activeTool, loupeEnabled) {
                    if (activeTool != PdfAnnotTool.NONE) return@pointerInput
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f; offsetX = 0f; offsetY = 0f
                            } else {
                                scale = 2.4f
                            }
                        },
                        onLongPress = { pos ->
                            loupePos = pos
                            loupeEnabled = true
                        },
                        onTap = {
                            if (loupeEnabled) {
                                loupeEnabled = false
                                loupePos = null
                            } else {
                                showControls = !showControls
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (isRendering) {
                CircularProgressIndicator(color = t.accent)
            } else if (pageBitmap != null) {
                val pageScrollModifier = if (verticalScrollMode) {
                    Modifier.verticalScroll(rememberScrollState())
                } else Modifier
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(pageScrollModifier)
                        .padding(if (fitWidthMode) 2.dp else 10.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX
                            translationY = offsetY
                        }
                        .onSizeChanged { canvasSize = it },
                ) {
                    Image(
                        bitmap = pageBitmap!!.asImageBitmap(),
                        contentDescription = "Halaman ${pageIndex + 1}",
                        contentScale = if (fitWidthMode) ContentScale.FillWidth else ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Persistent Annotation Drawing Layer
                    val pageStrokes = strokesByPage[pageIndex].orEmpty()
                    val pageNotes = notesByPage[pageIndex].orEmpty()
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (activeTool in listOf(PdfAnnotTool.PEN, PdfAnnotTool.HIGHLIGHT, PdfAnnotTool.UNDERLINE, PdfAnnotTool.STRIKETHROUGH)) {
                                    Modifier.pointerInput(pageIndex, activeTool, activeColor) {
                                        detectDragGestures(
                                            onDragStart = { start ->
                                                liveStrokePoints.clear()
                                                liveStrokePoints.add(
                                                    NormPoint(
                                                        (start.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                                        (start.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                                                    ),
                                                )
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                                if (activeTool == PdfAnnotTool.UNDERLINE || activeTool == PdfAnnotTool.STRIKETHROUGH) {
                                                    val first = liveStrokePoints.firstOrNull()
                                                    if (first != null) {
                                                        liveStrokePoints.clear()
                                                        liveStrokePoints.add(first)
                                                        liveStrokePoints.add(NormPoint(nx, first.y))
                                                    }
                                                } else {
                                                    liveStrokePoints.add(NormPoint(nx, ny))
                                                }
                                            },
                                            onDragEnd = {
                                                if (liveStrokePoints.size > 1) {
                                                    val widthNorm = when (activeTool) {
                                                        PdfAnnotTool.HIGHLIGHT -> 0.026f
                                                        PdfAnnotTool.UNDERLINE, PdfAnnotTool.STRIKETHROUGH -> 0.0045f
                                                        else -> 0.006f
                                                    }
                                                    val newStroke = PdfStroke(
                                                        tool = activeTool,
                                                        colorArgb = activeColor.toArgb(),
                                                        widthNorm = widthNorm,
                                                        points = liveStrokePoints.toList(),
                                                    )
                                                    val updated = strokesByPage.toMutableMap()
                                                    updated[pageIndex] = updated[pageIndex].orEmpty() + newStroke
                                                    strokesByPage = updated
                                                    persistAnnotations()
                                                }
                                                liveStrokePoints.clear()
                                            },
                                            onDragCancel = { liveStrokePoints.clear() },
                                        )
                                    }
                                } else if (activeTool == PdfAnnotTool.NOTE || activeTool == PdfAnnotTool.FORM_TEXT) {
                                    Modifier.pointerInput(pageIndex, activeTool) {
                                        detectTapGestures { tap ->
                                            val nx = (tap.x / size.width.coerceAtLeast(1)).coerceIn(0.05f, 0.9f)
                                            val ny = (tap.y / size.height.coerceAtLeast(1)).coerceIn(0.05f, 0.9f)
                                            pendingNotePos = NormPoint(nx, ny) to (activeTool == PdfAnnotTool.FORM_TEXT)
                                            noteDraftText = ""
                                        }
                                    }
                                } else if (loupeEnabled) {
                                    Modifier.pointerInput(loupeEnabled) {
                                        detectDragGestures(
                                            onDragStart = { loupePos = it },
                                            onDrag = { change, _ -> change.consume(); loupePos = change.position },
                                            onDragEnd = { loupePos = null },
                                            onDragCancel = { loupePos = null },
                                        )
                                    }
                                } else Modifier,
                            ),
                    ) {
                        fun drawOneStroke(s: PdfStroke) {
                            if (s.points.size < 2) return
                            val path = Path()
                            s.points.forEachIndexed { idx, pt ->
                                val x = pt.x * size.width
                                val y = pt.y * size.height
                                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            val strokeColor = if (s.tool == PdfAnnotTool.HIGHLIGHT) {
                                Color(s.colorArgb).copy(alpha = 0.35f)
                            } else {
                                Color(s.colorArgb)
                            }
                            drawPath(
                                path = path,
                                color = strokeColor,
                                style = Stroke(
                                    width = (s.widthNorm * size.width).coerceAtLeast(3f),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }
                        pageStrokes.forEach { drawOneStroke(it) }
                        if (liveStrokePoints.size > 1) {
                            val wNorm = when (activeTool) {
                                PdfAnnotTool.HIGHLIGHT -> 0.026f
                                PdfAnnotTool.UNDERLINE, PdfAnnotTool.STRIKETHROUGH -> 0.0045f
                                else -> 0.006f
                            }
                            drawOneStroke(PdfStroke(activeTool, activeColor.toArgb(), wNorm, liveStrokePoints))
                        }
                    }

                    // Sticky Note Pins & Form-Fill Text Stamps
                    if (canvasSize.width > 0 && canvasSize.height > 0) {
                        pageNotes.forEach { note ->
                            val isForm = note.id.startsWith("form_")
                            if (isForm) {
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                (note.xNorm * canvasSize.width).roundToInt(),
                                                (note.yNorm * canvasSize.height).roundToInt(),
                                            )
                                        }
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.White.copy(alpha = 0.85f))
                                        .border(1.dp, t.accent.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                        .clickable { activeNoteView = note }
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(note.text, color = Color(0xFF0F172A), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                (note.xNorm * canvasSize.width).roundToInt(),
                                                (note.yNorm * canvasSize.height).roundToInt(),
                                            )
                                        }
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFDE047))
                                        .border(1.5.dp, Color(0xFF92400E), CircleShape)
                                        .clickable { activeNoteView = note },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.StickyNote2, "Catatan", tint = Color(0xFF78350F), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Magnifier Loupe Circle (2.4x zoomed preview)
                    val lp = loupePos
                    if (loupeEnabled && lp != null && canvasSize.width > 0 && canvasSize.height > 0) {
                        val loupeSizePx = with(density) { 128.dp.toPx() }
                        val half = loupeSizePx / 2f
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (lp.x - half).roundToInt(),
                                        (lp.y - loupeSizePx - 24f).roundToInt(),
                                    )
                                }
                                .size(128.dp)
                                .clip(CircleShape)
                                .background(currentTheme.bg)
                                .border(2.5.dp, t.accent, CircleShape),
                        ) {
                            Image(
                                bitmap = pageBitmap!!.asImageBitmap(),
                                contentDescription = "Kaca Pembesar",
                                contentScale = if (fitWidthMode) ContentScale.FillWidth else ContentScale.Fit,
                                modifier = Modifier
                                    .size(canvasSize.width.dp.coerceAtMost(400.dp), canvasSize.height.dp.coerceAtMost(600.dp))
                                    .graphicsLayer {
                                        scaleX = 2.4f
                                        scaleY = 2.4f
                                        translationX = -(lp.x - half) * 1.4f
                                        translationY = -(lp.y - half) * 1.4f
                                    },
                            )
                        }
                    }
                }
            }
        }

        // Top Control Bar
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    strong = true,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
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
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "Hal ${pageIndex + 1}/$pageCount · ${(scale * 100).toInt()}%",
                                color = t.palette.muted,
                                fontSize = 10.5.sp,
                            )
                        }
                        IconButton(onClick = { showSearchDialog = true }) {
                            Icon(Icons.Rounded.Search, "Cari Teks PDF", tint = t.palette.text, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { showTocDialog = true }) {
                            Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, "Daftar Halaman", tint = t.palette.text, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { showAnnotToolbar = !showAnnotToolbar; if (!showAnnotToolbar) activeTool = PdfAnnotTool.NONE }) {
                            Icon(Icons.Rounded.Edit, "Editor & Anotasi", tint = if (showAnnotToolbar) t.accent else t.palette.text, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = {
                                val next = if (pageIndex in bookmarkedPages) bookmarkedPages - pageIndex else bookmarkedPages + pageIndex
                                bookmarkedPages = next
                                bmPrefs.edit().putStringSet(bmKey, next.map { it.toString() }.toSet()).apply()
                                Toast.makeText(ctx, if (pageIndex in next) "Halaman ditandai" else "Bookmark dihapus", Toast.LENGTH_SHORT).show()
                            },
                        ) {
                            Icon(
                                if (pageIndex in bookmarkedPages) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                "Bookmark",
                                tint = if (pageIndex in bookmarkedPages) t.accent else t.palette.text,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(onClick = { showToolsDialog = true }) {
                            Icon(Icons.Rounded.Build, "Alat PDF", tint = t.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                // Annotation & Reader Quick Bar
                AnimatedVisibility(visible = showAnnotToolbar) {
                    GlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), strong = true) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            listOf(
                                PdfAnnotTool.NONE to Icons.Rounded.FitScreen,
                                PdfAnnotTool.PEN to Icons.Rounded.Brush,
                                PdfAnnotTool.HIGHLIGHT to Icons.Rounded.Edit,
                                PdfAnnotTool.UNDERLINE to Icons.Rounded.FormatUnderlined,
                                PdfAnnotTool.STRIKETHROUGH to Icons.Rounded.FormatStrikethrough,
                                PdfAnnotTool.NOTE to Icons.Rounded.StickyNote2,
                                PdfAnnotTool.FORM_TEXT to Icons.Rounded.TextFields,
                            ).forEach { (tool, icon) ->
                                IconButton(
                                    onClick = {
                                        activeTool = tool
                                        loupeEnabled = false
                                        if (tool == PdfAnnotTool.HIGHLIGHT) activeColor = Color(0xFFFACC15)
                                    },
                                ) {
                                    Icon(
                                        icon,
                                        contentDescription = tool.label,
                                        tint = if (activeTool == tool) t.accent else t.palette.text,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            // Swatches Warna Anotasi
                            listOf(
                                Color(0xFFEF4444),
                                Color(0xFF8B5CF6),
                                Color(0xFF3B82F6),
                                Color(0xFF10B981),
                                Color(0xFFFACC15),
                                Color(0xFF0F172A),
                            ).forEach { swatch ->
                                val selected = activeColor == swatch
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 3.dp)
                                        .size(if (selected) 22.dp else 18.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .border(if (selected) 2.dp else 1.dp, Color.White, CircleShape)
                                        .clickable { activeColor = swatch },
                                )
                            }
                            IconButton(onClick = { showSignatureDialog = true }) {
                                Icon(Icons.Rounded.Draw, "Tanda Tangan", tint = t.palette.text, modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = {
                                    val list = strokesByPage[pageIndex].orEmpty()
                                    if (list.isNotEmpty()) {
                                        val updated = strokesByPage.toMutableMap()
                                        updated[pageIndex] = list.dropLast(1)
                                        strokesByPage = updated
                                        persistAnnotations()
                                    }
                                },
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, "Undo", tint = t.palette.muted, modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = {
                                    val updated = strokesByPage.toMutableMap()
                                    updated.remove(pageIndex)
                                    strokesByPage = updated
                                    persistAnnotations()
                                },
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, "Hapus Coretan", tint = t.error, modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = {
                                    toolBusy = true
                                    scope.launch {
                                        val out = PdfBatchOps.exportAnnotatedPdf(ctx, file, strokesByPage, notesByPage)
                                        toolBusy = false
                                        Toast.makeText(
                                            ctx,
                                            if (out != null) "Tersimpan: ${out.name}" else "Gagal menyimpan anotasi",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.Save, "Simpan PDF Beranotasi", tint = t.success, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }

        // Bottom Controls: Reader Quick Bar + TTS Player + Page Navigation
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .navigationBarsPadding()
                    .padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Live Auto-Highlight Kalimat yang Sedang Dibacakan TTS
                AnimatedVisibility(visible = PdfTtsController.isActive && PdfTtsController.currentSnippet.isNotBlank()) {
                    GlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), strong = true) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(t.accent.copy(alpha = 0.14f))
                                .border(1.dp, t.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                "Sorotan TTS · Hal ${PdfTtsController.currentPage + 1}/${PdfTtsController.totalPages} · Kalimat ${PdfTtsController.sentenceIndex + 1}/${PdfTtsController.totalSentences.coerceAtLeast(1)}",
                                color = t.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                PdfTtsController.currentSnippet,
                                color = t.palette.text,
                                fontSize = 12.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                // Floating TTS + Reader Mode Bar
                GlassSurface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), strong = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = t.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (isTtsPlaying) "Membacakan…" else "TTS",
                                color = t.palette.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { PdfTtsController.prevSentence() }) {
                                Icon(Icons.Rounded.SkipPrevious, "Kalimat Sebelumnya", tint = t.palette.text, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { if (isTtsPlaying) PdfTtsController.pauseOnly() else speakCurrentPage() }) {
                                Icon(if (isTtsPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause TTS", tint = t.accent, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { PdfTtsController.nextSentence() }) {
                                Icon(Icons.Rounded.SkipNext, "Kalimat Berikutnya", tint = t.palette.text, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { stopTts() }) {
                                Icon(Icons.Rounded.Stop, "Stop TTS", tint = t.palette.muted, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { showTtsSettings = true }) {
                                Icon(Icons.Rounded.Tune, "Setelan TTS", tint = t.palette.text, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    verticalScrollMode = !verticalScrollMode
                                    Toast.makeText(ctx, if (verticalScrollMode) "Mode Scroll Vertikal" else "Mode Geser Horizontal", Toast.LENGTH_SHORT).show()
                                },
                            ) {
                                Icon(
                                    if (verticalScrollMode) Icons.Rounded.SwapVert else Icons.Rounded.SwapHoriz,
                                    "Mode Scroll",
                                    tint = if (verticalScrollMode) t.accent else t.palette.text,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    loupeEnabled = !loupeEnabled
                                    if (loupeEnabled) {
                                        activeTool = PdfAnnotTool.NONE
                                        Toast.makeText(ctx, "Kaca pembesar aktif: geser jari di halaman", Toast.LENGTH_SHORT).show()
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.ZoomIn, "Kaca Pembesar", tint = if (loupeEnabled) t.accent else t.palette.text, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { fitWidthMode = !fitWidthMode; scale = 1f; offsetX = 0f; offsetY = 0f }) {
                                Icon(Icons.Rounded.FitScreen, "Fit Width", tint = if (fitWidthMode) t.accent else t.palette.text, modifier = Modifier.size(18.dp))
                            }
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
                                    "Tema Baca",
                                    tint = t.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                // Page Navigation Bar
                GlassSurface(modifier = Modifier.fillMaxWidth(), shape = CircleShape, strong = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = {
                                if (pageIndex > 0) {
                                    pageIndex--; scale = 1f; offsetX = 0f; offsetY = 0f
                                    if (isTtsPlaying) speakCurrentPage()
                                }
                            },
                            enabled = pageIndex > 0,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateBefore, "Sebelumnya", tint = if (pageIndex > 0) t.accent else t.palette.muted.copy(0.3f))
                        }
                        Text(
                            "${pageIndex + 1} / $pageCount",
                            color = t.palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.clickable { showTocDialog = true }.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                        IconButton(
                            onClick = {
                                if (pageIndex < pageCount - 1) {
                                    pageIndex++; scale = 1f; offsetX = 0f; offsetY = 0f
                                    if (isTtsPlaying) speakCurrentPage()
                                }
                            },
                            enabled = pageIndex < pageCount - 1,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateNext, "Berikutnya", tint = if (pageIndex < pageCount - 1) t.accent else t.palette.muted.copy(0.3f))
                        }
                    }
                }
            }
        }

        if (toolBusy) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(0.45f)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = t.accent)
            }
        }
    }

    // Sticky Note / Form-Fill Text Creator Dialog
    pendingNotePos?.let { (pos, isFormText) ->
        AlertDialog(
            onDismissRequest = { pendingNotePos = null },
            title = {
                Text(
                    if (isFormText) "Isi Teks Formulir" else "Tambah Catatan Tempel",
                    color = t.palette.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
            },
            text = {
                OutlinedTextField(
                    value = noteDraftText,
                    onValueChange = { noteDraftText = it },
                    placeholder = { Text(if (isFormText) "Ketik isi kolom formulir…" else "Tulis catatan…") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            dismissButton = { TextButton(onClick = { pendingNotePos = null }) { Text("Batal", color = t.palette.muted) } },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (noteDraftText.isNotBlank()) {
                            val updated = notesByPage.toMutableMap()
                            val prefix = if (isFormText) "form_" else "note_"
                            val n = PdfStickyNote("$prefix${System.currentTimeMillis()}", pos.x, pos.y, noteDraftText.trim())
                            updated[pageIndex] = updated[pageIndex].orEmpty() + n
                            notesByPage = updated
                            persistAnnotations()
                        }
                        pendingNotePos = null
                    },
                ) { Text("Simpan", color = t.accent, fontWeight = FontWeight.Bold) }
            },
        )
    }

    activeNoteView?.let { note ->
        AlertDialog(
            onDismissRequest = { activeNoteView = null },
            title = { Text("Catatan Halaman ${pageIndex + 1}", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = { Text(note.text, color = t.palette.text, fontSize = 13.sp) },
            dismissButton = {
                TextButton(
                    onClick = {
                        val updated = notesByPage.toMutableMap()
                        updated[pageIndex] = updated[pageIndex].orEmpty().filterNot { it.id == note.id }
                        notesByPage = updated
                        persistAnnotations()
                        activeNoteView = null
                    },
                ) { Text("Hapus", color = t.error) }
            },
            confirmButton = { TextButton(onClick = { activeNoteView = null }) { Text("Tutup", color = t.accent, fontWeight = FontWeight.Bold) } },
        )
    }

    if (showSignatureDialog) {
        PdfSignaturePadDialog(
            onDismiss = { showSignatureDialog = false },
            onSaveStroke = { sigStroke ->
                val updated = strokesByPage.toMutableMap()
                updated[pageIndex] = updated[pageIndex].orEmpty() + sigStroke
                strokesByPage = updated
                persistAnnotations()
                Toast.makeText(ctx, "Tanda tangan ditempel ke halaman ${pageIndex + 1}", Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (showTocDialog) {
        PdfTocDialog(
            pageCount = pageCount,
            currentPage = pageIndex,
            bookmarks = bookmarkedPages,
            onSelectPage = { pageIndex = it.coerceIn(0, pageCount - 1); scale = 1f; offsetX = 0f; offsetY = 0f },
            onDismiss = { showTocDialog = false },
        )
    }

    if (showSearchDialog) {
        val matches = remember(extractedText, searchQuery) {
            if (searchQuery.isBlank() || extractedText.isBlank()) emptyList()
            else {
                val q = searchQuery.trim()
                val found = mutableListOf<Pair<Int, String>>()
                var idx = extractedText.indexOf(q, ignoreCase = true)
                while (idx >= 0 && found.size < 12) {
                    val start = (idx - 24).coerceAtLeast(0)
                    val end = (idx + q.length + 36).coerceAtMost(extractedText.length)
                    val estPage = ((idx.toFloat() / extractedText.length.coerceAtLeast(1)) * pageCount).toInt().coerceIn(0, pageCount - 1)
                    found.add(estPage to "…${extractedText.substring(start, end)}…")
                    idx = extractedText.indexOf(q, idx + q.length, ignoreCase = true)
                }
                found
            }
        }
        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            title = { Text("Cari Teks di PDF (Offline)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Kata kunci…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (extractedText.isBlank()) {
                        Text("PDF ini kemungkinan berupa gambar/scan sehingga tidak memiliki lapisan teks.", color = t.palette.muted, fontSize = 11.5.sp)
                    } else if (searchQuery.isNotBlank() && matches.isEmpty()) {
                        Text("Tidak ada kecocokan untuk \"$searchQuery\".", color = t.palette.muted, fontSize = 12.sp)
                    } else {
                        Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            matches.forEach { (estPage, snippet) ->
                                GlassSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    onClick = {
                                        pageIndex = estPage
                                        showSearchDialog = false
                                    },
                                ) {
                                    Column(Modifier.padding(8.dp)) {
                                        Text("Perkiraan Hal ${estPage + 1}", color = t.accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                        Text(snippet, color = t.palette.text, fontSize = 11.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSearchDialog = false }) { Text("Tutup", color = t.accent, fontWeight = FontWeight.Bold) } },
        )
    }

    if (showTtsSettings) {
        AlertDialog(
            onDismissRequest = { showTtsSettings = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = t.accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Setelan Suara TTS Offline", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Kecepatan Baca (Speech Rate):", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("${"%.1f".format(speechRate)}x", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Slider(
                            value = speechRate,
                            onValueChange = { PdfTtsController.setRate(ctx, it) },
                            valueRange = 0.5f..2.0f,
                        )
                    }
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Nada Suara (Pitch):", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("${"%.1f".format(speechPitch)}x", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Slider(
                            value = speechPitch,
                            onValueChange = { PdfTtsController.setPitch(ctx, it) },
                            valueRange = 0.5f..2.0f,
                        )
                    }
                    TextButton(
                        onClick = { PdfTtsController.resetVoice(ctx) },
                    ) {
                        Icon(Icons.Rounded.RestartAlt, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset Default (1.0x)", fontSize = 12.sp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTtsSettings = false }) { Text("Selesai", color = t.accent, fontWeight = FontWeight.Bold) } },
        )
    }

    if (showToolsDialog) {
        AlertDialog(
            onDismissRequest = { if (!toolBusy) showToolsDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = t.accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Alat PDF Offline Lengkap", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                        onClick = { showToolsDialog = false; showMergeDialog = true },
                    ) {
                        Column(Modifier.padding(11.dp)) {
                            Text("Gabung PDF (Merge)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Satukan 2+ PDF di folder ini menjadi satu dokumen", color = t.palette.muted, fontSize = 11.sp)
                        }
                    }
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                        onClick = { showToolsDialog = false; showCompressDialog = true },
                    ) {
                        Column(Modifier.padding(11.dp)) {
                            Text("Kompres PDF (Rendah / Sedang / Tinggi)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Perkecil ukuran PDF untuk dibagikan lebih cepat", color = t.palette.muted, fontSize = 11.sp)
                        }
                    }
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                        onClick = { showToolsDialog = false; showOrganizeDialog = true },
                    ) {
                        Column(Modifier.padding(11.dp)) {
                            Text("Organize Halaman (Putar / Hapus / Urut)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Susun ulang urutan, rotasi 90°, atau hapus halaman", color = t.palette.muted, fontSize = 11.sp)
                        }
                    }
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                        onClick = {
                            if (toolBusy || pageBitmap == null) return@GlassSurface
                            toolBusy = true
                            scope.launch {
                                val out = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val dir = File(file.parentFile ?: ctx.filesDir, "${file.nameWithoutExtension}_png").apply { mkdirs() }
                                        val dest = File(dir, "halaman_${pageIndex + 1}.png")
                                        FileOutputStream(dest).use { fos -> pageBitmap!!.compress(Bitmap.CompressFormat.PNG, 95, fos) }
                                        dest
                                    }.getOrNull()
                                }
                                toolBusy = false; showToolsDialog = false
                                Toast.makeText(ctx, if (out != null) "Tersimpan: ${out.name}" else "Gagal ekspor PNG", Toast.LENGTH_SHORT).show()
                            }
                        },
                    ) {
                        Column(Modifier.padding(11.dp)) {
                            Text("PDF ke Gambar (PNG)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Ekspor halaman ${pageIndex + 1} menjadi berkas PNG", color = t.palette.muted, fontSize = 11.sp)
                        }
                    }
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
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
                                toolBusy = false; showToolsDialog = false
                                Toast.makeText(ctx, if (out != null) "Halaman dipisah: ${out.name}" else "Gagal memisahkan", Toast.LENGTH_SHORT).show()
                            }
                        },
                    ) {
                        Column(Modifier.padding(11.dp)) {
                            Text("Pisah Halaman Ini (Split PDF)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Simpan halaman ${pageIndex + 1} sebagai PDF terpisah", color = t.palette.muted, fontSize = 11.sp)
                        }
                    }
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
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
                                toolBusy = false; showToolsDialog = false
                                Toast.makeText(ctx, if (out != null) "PDF dibuat: ${out.name}" else "Tidak ada gambar di folder ini", Toast.LENGTH_SHORT).show()
                            }
                        },
                    ) {
                        Column(Modifier.padding(11.dp)) {
                            Text("Gambar di Folder → PDF", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("Gabungkan hingga 20 gambar di folder yang sama ke 1 PDF", color = t.palette.muted, fontSize = 11.sp)
                        }
                    }
                    if (toolBusy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = t.accent)
                }
            },
            confirmButton = {
                TextButton(onClick = { if (!toolBusy) showToolsDialog = false }) {
                    Text("Tutup", color = t.accent, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    if (showMergeDialog) {
        PdfMergeDialog(
            currentFile = file,
            onDismiss = { showMergeDialog = false },
            onMerge = { list ->
                toolBusy = true
                scope.launch {
                    val out = PdfBatchOps.mergePdfs(ctx, list, "gabungan_${System.currentTimeMillis() % 10000}", file.parentFile ?: ctx.filesDir)
                    toolBusy = false
                    Toast.makeText(ctx, if (out != null) "Berhasil digabung: ${out.name}" else "Gagal menggabungkan PDF", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    if (showCompressDialog) {
        PdfCompressDialog(
            onDismiss = { showCompressDialog = false },
            onSelect = { lvl ->
                toolBusy = true
                scope.launch {
                    val out = PdfBatchOps.compressPdf(ctx, file, lvl)
                    toolBusy = false
                    Toast.makeText(ctx, if (out != null) "Dikompres: ${out.name}" else "Gagal mengompres PDF", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    if (showOrganizeDialog) {
        PdfOrganizeDialog(
            pageCount = pageCount,
            onDismiss = { showOrganizeDialog = false },
            onSave = { items ->
                toolBusy = true
                scope.launch {
                    val out = PdfBatchOps.organizePdf(ctx, file, items)
                    toolBusy = false
                    Toast.makeText(ctx, if (out != null) "Disimpan: ${out.name}" else "Gagal mengatur halaman", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }
}
