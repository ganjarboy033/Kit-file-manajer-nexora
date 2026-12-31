package com.nexfm.mp

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.nexfm.ui.background.NexoraBackground
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

// ---------------- 1. EPUB READER ----------------

@Composable
fun EpubReaderScreen(
    file: File,
    onBack: () -> Unit,
) {
    val t = Nx.tokens
    var loading by remember(file.path) { mutableStateOf(true) }
    var error by remember(file.path) { mutableStateOf<String?>(null) }
    var book by remember(file.path) { mutableStateOf<EpubBook?>(null) }
    var chapterIndex by remember(file.path) { mutableIntStateOf(0) }
    var showToc by remember { mutableStateOf(false) }
    var fontSizeSp by remember { mutableFloatStateOf(16f) }

    LaunchedEffect(file.path) {
        loading = true
        error = null
        runCatching { BookComicEngine.loadEpub(file) }
            .onSuccess { book = it }
            .onFailure { error = it.message ?: "Gagal membuka berkas EPUB" }
        loading = false
    }

    Box(Modifier.fillMaxSize()) {
        NexoraBackground()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassSurface(Modifier.fillMaxWidth(), shape = CircleShape, strong = true) {
                Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", tint = t.palette.text)
                    }
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, null, tint = t.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text(book?.title ?: file.name, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val sub = book?.let { b ->
                            val ch = b.chapters.getOrNull(chapterIndex)
                            if (ch != null) "Bab ${chapterIndex + 1}/${b.chapters.size} • ${ch.title}" else b.author
                        } ?: "Memuat EPUB…"
                        Text(sub, color = t.accent, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(
                        onClick = { showToc = !showToc },
                        modifier = Modifier.testTag("epub_toc_btn"),
                    ) {
                        Icon(Icons.Rounded.FormatListBulleted, "Daftar Isi", tint = t.accent)
                    }
                }
            }

            if (loading) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = t.accent)
                }
            } else if (error != null) {
                GlassSurface(Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
                        Text(error ?: "", color = t.error)
                    }
                }
            } else {
                val b = book
                if (b != null) {
                    if (showToc) {
                        GlassSurface(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            LazyColumn(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    Text("Daftar Bab (${b.chapters.size})", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                itemsIndexed(b.chapters) { idx, ch ->
                                    GlassSurface(
                                        Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        strong = idx == chapterIndex,
                                        onClick = {
                                            chapterIndex = idx
                                            showToc = false
                                        },
                                    ) {
                                        Text(
                                            "${idx + 1}. ${ch.title}",
                                            color = if (idx == chapterIndex) t.accent else t.palette.text,
                                            fontWeight = if (idx == chapterIndex) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 13.sp,
                                            modifier = Modifier.padding(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val chapter = b.chapters.getOrNull(chapterIndex)
                        GlassSurface(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                            if (chapter != null) {
                                val scroll = rememberScrollState()
                                LaunchedEffect(chapterIndex) { scroll.scrollTo(0) }
                                SelectionContainer {
                                    Column(
                                        Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 18.dp, vertical = 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Text(chapter.title, color = t.accent, fontWeight = FontWeight.ExtraBold, fontSize = (fontSizeSp + 4f).sp)
                                        chapter.plainParagraphs.forEach { para ->
                                            Text(
                                                para,
                                                color = t.palette.text,
                                                fontSize = fontSizeSp.sp,
                                                lineHeight = (fontSizeSp * 1.55f).sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), strong = true) {
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                IconButton(onClick = { if (chapterIndex > 0) chapterIndex-- }, enabled = chapterIndex > 0) {
                                    Icon(Icons.AutoMirrored.Rounded.NavigateBefore, "Bab sebelumnya", tint = if (chapterIndex > 0) t.accent else t.palette.muted.copy(0.4f))
                                }
                                Text("${fontSizeSp.roundToInt()} sp", color = t.palette.muted, fontSize = 11.sp)
                                Slider(
                                    value = fontSizeSp,
                                    onValueChange = { fontSizeSp = it },
                                    valueRange = 12f..28f,
                                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                )
                                IconButton(onClick = { if (chapterIndex + 1 < b.chapters.size) chapterIndex++ }, enabled = chapterIndex + 1 < b.chapters.size) {
                                    Icon(Icons.AutoMirrored.Rounded.NavigateNext, "Bab berikutnya", tint = if (chapterIndex + 1 < b.chapters.size) t.accent else t.palette.muted.copy(0.4f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- 2. COMIC READER (CBZ / CBR) ----------------

@Composable
fun ComicReaderScreen(
    file: File,
    onBack: () -> Unit,
) {
    val t = Nx.tokens
    var loading by remember(file.path) { mutableStateOf(true) }
    var error by remember(file.path) { mutableStateOf<String?>(null) }
    var comic by remember(file.path) { mutableStateOf<ComicBook?>(null) }
    var pageIdx by remember(file.path) { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pageLoading by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(file.path) {
        loading = true
        error = null
        runCatching { BookComicEngine.loadComicBook(file) }
            .onSuccess { comic = it }
            .onFailure { error = it.message ?: "Gagal membuka arsip komik" }
        loading = false
    }

    LaunchedEffect(comic, pageIdx) {
        val c = comic ?: return@LaunchedEffect
        val pg = c.pages.getOrNull(pageIdx) ?: return@LaunchedEffect
        pageLoading = true
        scale = 1f
        pageBitmap = runCatching { BookComicEngine.loadComicPageBitmap(c, pg) }.getOrNull()
        pageLoading = false
    }

    Box(Modifier.fillMaxSize()) {
        NexoraBackground()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassSurface(Modifier.fillMaxWidth(), shape = CircleShape, strong = true) {
                Row(Modifier.fillMaxWidth().padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", tint = t.palette.text)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(file.name, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val total = comic?.pages?.size ?: 0
                        val curName = comic?.pages?.getOrNull(pageIdx)?.displayName.orEmpty()
                        Text(
                            if (total > 0) "Halaman ${pageIdx + 1} / $total • $curName" else "Pembaca Komik CBZ/CBR",
                            color = t.accent,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            GlassSurface(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                when {
                    loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = t.accent) }
                    error != null -> Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) { Text(error ?: "", color = t.error) }
                    comic?.pages.isNullOrEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Tidak ada halaman gambar ditemukan di arsip komik", color = t.palette.muted)
                    }
                    else -> {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, _, zoom, _ ->
                                        scale = (scale * zoom).coerceIn(1f, 4f)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (pageLoading) {
                                CircularProgressIndicator(color = t.accent)
                            } else {
                                pageBitmap?.let { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Halaman komik ${pageIdx + 1}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer(scaleX = scale, scaleY = scale),
                                    )
                                } ?: Text("Halaman tidak dapat didekode", color = t.palette.muted)
                            }
                        }
                    }
                }
            }

            val totalPages = comic?.pages?.size ?: 0
            if (totalPages > 0) {
                GlassSurface(Modifier.fillMaxWidth(), shape = CircleShape, strong = true) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (pageIdx > 0) pageIdx-- }, enabled = pageIdx > 0) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateBefore, "Halaman sebelumnya", tint = if (pageIdx > 0) t.accent else t.palette.muted.copy(0.4f))
                        }
                        Slider(
                            value = pageIdx.toFloat(),
                            onValueChange = { pageIdx = it.roundToInt().coerceIn(0, (totalPages - 1).coerceAtLeast(0)) },
                            valueRange = 0f..(totalPages - 1).coerceAtLeast(1).toFloat(),
                            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                        )
                        IconButton(onClick = { if (pageIdx + 1 < totalPages) pageIdx++ }, enabled = pageIdx + 1 < totalPages) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateNext, "Halaman berikutnya", tint = if (pageIdx + 1 < totalPages) t.accent else t.palette.muted.copy(0.4f))
                        }
                    }
                }
            }
        }
    }
}

// ---------------- 3. LOTTIE PLAYER (JSON / TGS) ----------------

@Composable
fun LottiePlayerScreen(
    file: File,
    onBack: () -> Unit,
) {
    val t = Nx.tokens
    var jsonStr by remember(file.path) { mutableStateOf<String?>(null) }
    var loadErr by remember(file.path) { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var speed by remember { mutableFloatStateOf(1f) }
    var loop by remember { mutableStateOf(true) }
    var checkerBg by remember { mutableStateOf(true) }

    LaunchedEffect(file.path) {
        runCatching {
            withContext(Dispatchers.IO) { BookComicEngine.readLottieJsonString(file) }
        }.onSuccess { jsonStr = it }.onFailure { loadErr = it.message }
    }

    val compResult = rememberLottieComposition(
        spec = LottieCompositionSpec.JsonString(jsonStr ?: "{}"),
    )
    val progress by animateLottieCompositionAsState(
        composition = compResult.value,
        isPlaying = isPlaying && jsonStr != null,
        iterations = if (loop) LottieConstants.IterateForever else 1,
        speed = speed,
    )

    Box(Modifier.fillMaxSize()) {
        NexoraBackground()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassSurface(Modifier.fillMaxWidth(), shape = CircleShape, strong = true) {
                Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", tint = t.palette.text)
                    }
                    Icon(Icons.Rounded.Animation, null, tint = t.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text(file.name, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val comp = compResult.value
                        val info = if (comp != null) "${comp.bounds.width()}×${comp.bounds.height()} • ${String.format("%.1fs", comp.duration / 1000f)}" else "Lottie Player"
                        Text(info, color = t.accent, fontSize = 10.5.sp)
                    }
                    IconButton(onClick = { checkerBg = !checkerBg }) {
                        Icon(Icons.Rounded.GridOn, "Ubah latar", tint = t.accent)
                    }
                }
            }

            GlassSurface(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (checkerBg) {
                        CheckerboardBackground(Modifier.fillMaxSize(), t.palette.surface, t.palette.variant)
                    }
                    if (loadErr != null) {
                        Text("Gagal memuat Lottie: $loadErr", color = t.error, modifier = Modifier.padding(16.dp))
                    } else if (compResult.value != null) {
                        LottieAnimation(
                            composition = compResult.value,
                            progress = { progress },
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                        )
                    } else {
                        CircularProgressIndicator(color = t.accent)
                    }
                }
            }

            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), strong = true) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = { isPlaying = !isPlaying },
                            modifier = Modifier.testTag("lottie_play_pause_btn"),
                        ) {
                            Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (isPlaying) "Jeda" else "Putar", tint = t.accent)
                        }
                        Text("${(progress * 100).roundToInt()}%", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { loop = !loop }) {
                            Icon(Icons.Rounded.Repeat, "Ulang", tint = if (loop) t.accent else t.palette.muted)
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(0.5f, 1.0f, 1.5f, 2.0f)) { spd ->
                            FilterChip(
                                selected = speed == spd,
                                onClick = { speed = spd },
                                label = { Text("${spd}x", fontSize = 11.sp) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = t.accent.copy(alpha = 0.22f),
                                    selectedLabelColor = t.accent,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
