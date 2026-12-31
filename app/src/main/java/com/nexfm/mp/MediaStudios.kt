package com.nexfm.mp

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.NinePatch
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.NinePatchDrawable
import android.widget.Toast
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.caverock.androidsvg.SVG
import com.nexfm.SafBridge
import com.nexfm.ui.background.NexoraBackground
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.GZIPInputStream
import kotlin.math.roundToInt

// ---------------- 1. FONT STUDIO ----------------

data class FontMetaInfo(
    val family: String = "",
    val subfamily: String = "",
    val version: String = "",
    val copyright: String = "",
    val numGlyphs: Int = -1,
)

private fun parseTtfMetadata(file: File): FontMetaInfo {
    return runCatching {
        val bytes = file.readBytes()
        if (bytes.size < 12) return FontMetaInfo()
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val numTables = bb.getShort(4).toInt() and 0xFFFF
        var nameOff = -1
        var maxpOff = -1
        for (i in 0 until numTables) {
            val rec = 12 + i * 16
            if (rec + 16 > bytes.size) break
            val tag = String(bytes, rec, 4, Charsets.US_ASCII)
            val off = bb.getInt(rec + 8)
            if (tag == "name") nameOff = off
            if (tag == "maxp") maxpOff = off
        }
        val numGlyphs = if (maxpOff in 0 until (bytes.size - 6)) {
            bb.getShort(maxpOff + 4).toInt() and 0xFFFF
        } else -1

        var family = ""
        var sub = ""
        var ver = ""
        var copy = ""
        if (nameOff in 0 until (bytes.size - 6)) {
            val count = bb.getShort(nameOff + 2).toInt() and 0xFFFF
            val strStorage = nameOff + (bb.getShort(nameOff + 4).toInt() and 0xFFFF)
            for (i in 0 until count) {
                val r = nameOff + 6 + i * 12
                if (r + 12 > bytes.size) break
                val plat = bb.getShort(r).toInt() and 0xFFFF
                val nameId = bb.getShort(r + 6).toInt() and 0xFFFF
                val len = bb.getShort(r + 8).toInt() and 0xFFFF
                val sOff = strStorage + (bb.getShort(r + 10).toInt() and 0xFFFF)
                if (sOff >= 0 && sOff + len <= bytes.size) {
                    val str = if (plat == 3 || plat == 0) {
                        String(bytes, sOff, len, Charsets.UTF_16BE)
                    } else {
                        String(bytes, sOff, len, Charsets.UTF_8)
                    }.trim()
                    when (nameId) {
                        0 -> if (copy.isEmpty()) copy = str
                        1 -> if (family.isEmpty()) family = str
                        2 -> if (sub.isEmpty()) sub = str
                        5 -> if (ver.isEmpty()) ver = str
                    }
                }
            }
        }
        FontMetaInfo(family, sub, ver, copy, numGlyphs)
    }.getOrDefault(FontMetaInfo())
}

@Composable
fun FontStudioScreen(
    file: File,
    onBack: () -> Unit,
) {
    val t = Nx.tokens
    val family = remember(file.path) { runCatching { FontFamily(Typeface.createFromFile(file)) }.getOrNull() ?: FontFamily.Default }
    var sampleText by remember { mutableStateOf("GZ Manager Jize Edition\nABCDEFGHIJKLMNOPQRSTUVWXYZ\nabcdefghijklmnopqrstuvwxyz\n0123456789 !?@#&%+-*/=") }
    var fontSizeSp by remember { mutableFloatStateOf(24f) }
    var isBold by remember { mutableStateOf(false) }
    var isItalic by remember { mutableStateOf(false) }
    var meta by remember(file.path) { mutableStateOf(FontMetaInfo()) }

    LaunchedEffect(file.path) {
        meta = withContext(Dispatchers.IO) { parseTtfMetadata(file) }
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
                Row(Modifier.fillMaxWidth().padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", tint = t.palette.text)
                    }
                    Icon(Icons.Rounded.FontDownload, null, tint = t.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(file.name, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
            }

            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = sampleText,
                        onValueChange = { sampleText = it },
                        label = { Text("Teks Pratinjau Kustom") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("font_sample_input"),
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${fontSizeSp.roundToInt()} sp", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Slider(
                            value = fontSizeSp,
                            onValueChange = { fontSizeSp = it },
                            valueRange = 10f..72f,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isBold,
                            onClick = { isBold = !isBold },
                            label = { Text("Tebal (Bold)", fontSize = 11.sp) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                        FilterChip(
                            selected = isItalic,
                            onClick = { isItalic = !isItalic },
                            label = { Text("Miring (Italic)", fontSize = 11.sp) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }

            GlassSurface(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SelectionContainer {
                        Text(
                            text = sampleText,
                            color = t.palette.text,
                            fontSize = fontSizeSp.sp,
                            fontFamily = family,
                            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                        )
                    }
                    if (meta.family.isNotBlank() || meta.numGlyphs > 0) {
                        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Metadata Font", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                if (meta.family.isNotBlank()) Text("Keluarga: ${meta.family} (${meta.subfamily})", color = t.palette.text, fontSize = 11.sp)
                                if (meta.version.isNotBlank()) Text("Versi: ${meta.version}", color = t.palette.muted, fontSize = 11.sp)
                                if (meta.numGlyphs > 0) Text("Jumlah Glif: ${meta.numGlyphs}", color = t.palette.muted, fontSize = 11.sp)
                                if (meta.copyright.isNotBlank()) Text(meta.copyright, color = t.palette.muted, fontSize = 10.sp)
                            }
                        }
                    }
                    Text(
                        "Glif Sampel: ÀÁÂÃÄÅÆÇÈÉÊË αβγδεζηθλμπσφψω €£¥¢§©®™✓★♪☀⚡",
                        color = t.palette.text,
                        fontSize = 18.sp,
                        fontFamily = family,
                    )
                }
            }
        }
    }
}

// ---------------- 2. SVG STUDIO + PNG EXPORT ----------------

@Composable
fun SvgStudioScreen(
    file: File,
    onBack: () -> Unit,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val saf = remember(ctx) { SafBridge(ctx) }

    var previewBitmap by remember(file.path) { mutableStateOf<ImageBitmap?>(null) }
    var svgInfo by remember(file.path) { mutableStateOf("") }
    var svgSource by remember(file.path) { mutableStateOf("") }
    var showSource by remember { mutableStateOf(false) }
    var checkerboardBg by remember { mutableStateOf(true) }
    var exportSize by remember { mutableIntStateOf(1024) }
    var scale by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(file.path) {
        withContext(Dispatchers.IO) {
            runCatching {
                val rawBytes = readSvgUncompressedBytes(file)
                svgSource = String(rawBytes, Charsets.UTF_8).take(32_000)
                val svg = ByteArrayInputStream(rawBytes).use { SVG.getFromInputStream(it) }
                val w = svg.documentWidth.let { if (it > 0f) it else 512f }
                val h = svg.documentHeight.let { if (it > 0f) it else 512f }
                val vb = svg.documentViewBox
                val kind = if (file.name.lowercase().endsWith(".svgz")) "SVGZ" else "SVG"
                svgInfo = "$kind • ${w.roundToInt()}×${h.roundToInt()} px • viewBox: ${vb ?: "-"}"
                val targetW = 1024
                val targetH = ((targetW * (h / w)).roundToInt()).coerceIn(128, 2048)
                svg.setDocumentWidth(targetW.toFloat())
                svg.setDocumentHeight(targetH.toFloat())
                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                svg.renderToCanvas(canvas)
                previewBitmap = bmp.asImageBitmap()
            }.onFailure {
                svgInfo = "Gagal merender SVG/SVGZ: ${it.message}"
            }
        }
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
                    Column(Modifier.weight(1f)) {
                        Text(file.name, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(svgInfo, color = t.accent, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { checkerboardBg = !checkerboardBg }) {
                        Icon(Icons.Rounded.GridOn, "Ubah latar", tint = t.accent)
                    }
                    IconButton(onClick = { showSource = !showSource }) {
                        Icon(Icons.Rounded.Code, "Lihat XML SVG", tint = t.accent)
                    }
                }
            }

            GlassSurface(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                if (showSource) {
                    SelectionContainer {
                        Text(
                            svgSource,
                            color = t.palette.text,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                        )
                    }
                } else {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, _, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(0.4f, 5f)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (checkerboardBg) {
                            CheckerboardBackground(Modifier.fillMaxSize(), t.palette.surface, t.palette.variant)
                        }
                        previewBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = file.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp)
                                    .graphicsLayer(scaleX = scale, scaleY = scale),
                            )
                        } ?: Text("Memuat vektor SVG…", color = t.palette.muted)
                    }
                }
            }

            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(512, 1024, 2048)) { sz ->
                            FilterChip(
                                selected = exportSize == sz,
                                onClick = { exportSize = sz },
                                label = { Text("${sz}px PNG", fontSize = 11.sp) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = t.accent.copy(alpha = 0.22f),
                                    selectedLabelColor = t.accent,
                                ),
                            )
                        }
                    }
                    PrimaryButton(
                        text = "Ekspor ke PNG (${exportSize}px)",
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("svg_export_png_btn"),
                        onClick = {
                            scope.launch {
                                val outFile = File(file.parentFile ?: ctx.filesDir, "${file.nameWithoutExtension}_${exportSize}px.png")
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        val rawBytes = readSvgUncompressedBytes(file)
                                        val svg = ByteArrayInputStream(rawBytes).use { SVG.getFromInputStream(it) }
                                        val w = svg.documentWidth.let { if (it > 0f) it else 512f }
                                        val h = svg.documentHeight.let { if (it > 0f) it else 512f }
                                        val outH = ((exportSize * (h / w)).roundToInt()).coerceIn(64, 4096)
                                        svg.setDocumentWidth(exportSize.toFloat())
                                        svg.setDocumentHeight(outH.toFloat())
                                        val bmp = Bitmap.createBitmap(exportSize, outH, Bitmap.Config.ARGB_8888)
                                        svg.renderToCanvas(Canvas(bmp))
                                        saf.openOutput(outFile).use { os ->
                                            bmp.compress(Bitmap.CompressFormat.PNG, 100, os)
                                        }
                                    }
                                }.onSuccess {
                                    Toast.makeText(ctx, "Diekspor: ${outFile.name}", Toast.LENGTH_SHORT).show()
                                }.onFailure {
                                    Toast.makeText(ctx, "Gagal ekspor PNG: ${it.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

// ---------------- 3. 9-PATCH (.9.png) EDITOR ----------------

@Composable
fun NinePatchEditorScreen(
    file: File,
    onBack: () -> Unit,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val saf = remember(ctx) { SafBridge(ctx) }

    var contentBitmap by remember(file.path) { mutableStateOf<Bitmap?>(null) }
    var topStart by remember { mutableFloatStateOf(0.25f) }
    var topEnd by remember { mutableFloatStateOf(0.75f) }
    var leftStart by remember { mutableFloatStateOf(0.25f) }
    var leftEnd by remember { mutableFloatStateOf(0.75f) }
    var bottomStart by remember { mutableFloatStateOf(0.15f) }
    var bottomEnd by remember { mutableFloatStateOf(0.85f) }
    var rightStart by remember { mutableFloatStateOf(0.15f) }
    var rightEnd by remember { mutableFloatStateOf(0.85f) }
    var previewMode by remember { mutableIntStateOf(0) } // 0 = Garis Pandu, 1 = Simulasi Lebar, 2 = Simulasi Tinggi

    LaunchedEffect(file.path) {
        withContext(Dispatchers.IO) {
            val raw = BitmapFactory.decodeFile(file.path) ?: return@withContext
            val isNinePatch = file.name.lowercase().endsWith(".9.png") && raw.width >= 3 && raw.height >= 3
            if (isNinePatch) {
                val cw = raw.width - 2
                val ch = raw.height - 2
                val inner = Bitmap.createBitmap(raw, 1, 1, cw, ch)
                contentBitmap = inner

                findBlackSpan(raw, cw, isHorizontal = true, fixedCoord = 0)?.let { (s, e) ->
                    topStart = s.toFloat() / cw; topEnd = e.toFloat() / cw
                }
                findBlackSpan(raw, ch, isHorizontal = false, fixedCoord = 0)?.let { (s, e) ->
                    leftStart = s.toFloat() / ch; leftEnd = e.toFloat() / ch
                }
                findBlackSpan(raw, cw, isHorizontal = true, fixedCoord = raw.height - 1)?.let { (s, e) ->
                    bottomStart = s.toFloat() / cw; bottomEnd = e.toFloat() / cw
                }
                findBlackSpan(raw, ch, isHorizontal = false, fixedCoord = raw.width - 1)?.let { (s, e) ->
                    rightStart = s.toFloat() / ch; rightEnd = e.toFloat() / ch
                }
            } else {
                contentBitmap = raw
            }
        }
    }

    val composedNinePatch = remember(contentBitmap, topStart, topEnd, leftStart, leftEnd, bottomStart, bottomEnd, rightStart, rightEnd) {
        val inner = contentBitmap ?: return@remember null
        buildNinePatchBitmap(inner, topStart, topEnd, leftStart, leftEnd, bottomStart, bottomEnd, rightStart, rightEnd)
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
                    Icon(Icons.Rounded.Tune, null, tint = t.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Editor 9-Patch • ${file.name}", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf(0 to "Garis Pandu", 1 to "Simulasi Lebar", 2 to "Simulasi Tinggi")) { (idx, lbl) ->
                    FilterChip(
                        selected = previewMode == idx,
                        onClick = { previewMode = idx },
                        label = { Text(lbl, fontSize = 11.sp) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            GlassSurface(Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Box(Modifier.fillMaxSize().padding(14.dp), contentAlignment = Alignment.Center) {
                    CheckerboardBackground(Modifier.fillMaxSize(), t.palette.surface, t.palette.variant)
                    val nineBmp = composedNinePatch
                    if (nineBmp != null) {
                        when (previewMode) {
                            0 -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Image(
                                        bitmap = nineBmp.asImageBitmap(),
                                        contentDescription = "Pratinjau 9-Patch",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().padding(16.dp),
                                    )
                                }
                            }
                            else -> {
                                val stretchW = if (previewMode == 1) 1f else 0.52f
                                val stretchH = if (previewMode == 2) 0.92f else 0.36f
                                NinePatchStretchPreview(
                                    ninePatchBitmap = nineBmp,
                                    leftRange = leftStart to leftEnd,
                                    topRange = topStart to topEnd,
                                    modifier = Modifier.fillMaxWidth(stretchW).heightIn(min = 120.dp, max = if (previewMode == 2) 320.dp else 130.dp),
                                )
                            }
                        }
                    } else {
                        Text("Memuat 9-Patch…", color = t.palette.muted)
                    }
                }
            }

            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Batas Stretch Horizontal (Atas): ${(topStart * 100).roundToInt()}% – ${(topEnd * 100).roundToInt()}%", color = t.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Slider(value = topStart, onValueChange = { topStart = it.coerceAtMost(topEnd - 0.05f) }, modifier = Modifier.weight(1f))
                        Slider(value = topEnd, onValueChange = { topEnd = it.coerceAtLeast(topStart + 0.05f) }, modifier = Modifier.weight(1f))
                    }
                    Text("Batas Stretch Vertikal (Kiri): ${(leftStart * 100).roundToInt()}% – ${(leftEnd * 100).roundToInt()}%", color = t.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Slider(value = leftStart, onValueChange = { leftStart = it.coerceAtMost(leftEnd - 0.05f) }, modifier = Modifier.weight(1f))
                        Slider(value = leftEnd, onValueChange = { leftEnd = it.coerceAtLeast(leftStart + 0.05f) }, modifier = Modifier.weight(1f))
                    }
                    PrimaryButton(
                        text = "Simpan sebagai .9.png",
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ninepatch_save_btn"),
                        onClick = {
                            val bmp = composedNinePatch ?: return@PrimaryButton
                            scope.launch {
                                val baseName = file.name.removeSuffix(".9.png").removeSuffix(".png")
                                val outFile = File(file.parentFile ?: ctx.filesDir, "${baseName}_edited.9.png")
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        saf.openOutput(outFile).use { os ->
                                            bmp.compress(Bitmap.CompressFormat.PNG, 100, os)
                                        }
                                    }
                                }.onSuccess {
                                    Toast.makeText(ctx, "Disimpan: ${outFile.name}", Toast.LENGTH_SHORT).show()
                                }.onFailure {
                                    Toast.makeText(ctx, "Gagal menyimpan: ${it.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NinePatchStretchPreview(
    ninePatchBitmap: Bitmap,
    leftRange: Pair<Float, Float>,
    topRange: Pair<Float, Float>,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    Canvas(modifier) {
        val cw = (ninePatchBitmap.width - 2).coerceAtLeast(1)
        val ch = (ninePatchBitmap.height - 2).coerceAtLeast(1)
        val x1 = (topRange.first * cw).roundToInt().coerceIn(0, cw - 1)
        val x2 = (topRange.second * cw).roundToInt().coerceIn(x1 + 1, cw)
        val y1 = (leftRange.first * ch).roundToInt().coerceIn(0, ch - 1)
        val y2 = (leftRange.second * ch).roundToInt().coerceIn(y1 + 1, ch)
        val inner = Bitmap.createBitmap(ninePatchBitmap, 1, 1, cw, ch)
        val chunk = createSimpleNinePatchChunk(x1, x2, y1, y2)
        drawIntoCanvas { canvas ->
            val npd = NinePatchDrawable(ctx.resources, inner, chunk, Rect(), null)
            npd.setBounds(0, 0, size.width.roundToInt(), size.height.roundToInt())
            npd.draw(canvas.nativeCanvas)
        }
    }
}

private fun createSimpleNinePatchChunk(x1: Int, x2: Int, y1: Int, y2: Int): ByteArray {
    // Standard Android AAPT 9-patch chunk with 1 x-div, 1 y-div, 9 colors
    val buf = ByteBuffer.allocate(32 + 8 + 8 + 36).order(ByteOrder.nativeOrder())
    buf.put(1.toByte()) // wasDeserialized
    buf.put(2.toByte()) // numXDivs
    buf.put(2.toByte()) // numYDivs
    buf.put(9.toByte()) // numColors
    buf.putInt(0); buf.putInt(0) // xDivsOffset, yDivsOffset
    buf.putInt(0); buf.putInt(0); buf.putInt(0); buf.putInt(0) // padding
    buf.putInt(0) // colorsOffset
    buf.putInt(x1); buf.putInt(x2)
    buf.putInt(y1); buf.putInt(y2)
    repeat(9) { buf.putInt(1) } // NO_COLOR
    return buf.array()
}

private fun findBlackSpan(bmp: Bitmap, len: Int, isHorizontal: Boolean, fixedCoord: Int): Pair<Int, Int>? {
    var first = -1
    var last = -1
    for (i in 0 until len) {
        val px = if (isHorizontal) bmp.getPixel(i + 1, fixedCoord) else bmp.getPixel(fixedCoord, i + 1)
        val isBlack = AndroidColor.alpha(px) > 128 &&
            AndroidColor.red(px) < 30 && AndroidColor.green(px) < 30 && AndroidColor.blue(px) < 30
        if (isBlack) {
            if (first < 0) first = i
            last = i + 1
        }
    }
    return if (first >= 0 && last > first) first to last else null
}

private fun buildNinePatchBitmap(
    inner: Bitmap,
    topStart: Float,
    topEnd: Float,
    leftStart: Float,
    leftEnd: Float,
    bottomStart: Float,
    bottomEnd: Float,
    rightStart: Float,
    rightEnd: Float,
): Bitmap {
    val w = inner.width
    val h = inner.height
    val out = Bitmap.createBitmap(w + 2, h + 2, Bitmap.Config.ARGB_8888)
    out.eraseColor(AndroidColor.TRANSPARENT)
    val canvas = Canvas(out)
    canvas.drawBitmap(inner, 1f, 1f, null)

    val p = Paint().apply { color = AndroidColor.BLACK; strokeWidth = 1f }
    val tx1 = (1 + (topStart * w).roundToInt()).coerceIn(1, w)
    val tx2 = (1 + (topEnd * w).roundToInt()).coerceIn(tx1, w)
    for (x in tx1..tx2) out.setPixel(x, 0, AndroidColor.BLACK)

    val ly1 = (1 + (leftStart * h).roundToInt()).coerceIn(1, h)
    val ly2 = (1 + (leftEnd * h).roundToInt()).coerceIn(ly1, h)
    for (y in ly1..ly2) out.setPixel(0, y, AndroidColor.BLACK)

    val bx1 = (1 + (bottomStart * w).roundToInt()).coerceIn(1, w)
    val bx2 = (1 + (bottomEnd * w).roundToInt()).coerceIn(bx1, w)
    for (x in bx1..bx2) out.setPixel(x, h + 1, AndroidColor.BLACK)

    val ry1 = (1 + (rightStart * h).roundToInt()).coerceIn(1, h)
    val ry2 = (1 + (rightEnd * h).roundToInt()).coerceIn(ry1, h)
    for (y in ry1..ry2) out.setPixel(w + 1, y, AndroidColor.BLACK)

    return out
}

@Composable
internal fun CheckerboardBackground(
    modifier: Modifier,
    colorA: Color,
    colorB: Color,
) {
    Canvas(modifier) {
        val cell = 14.dp.toPx()
        val cols = (size.width / cell).toInt() + 1
        val rows = (size.height / cell).toInt() + 1
        val c1 = colorA.copy(alpha = 0.55f)
        val c2 = colorB.copy(alpha = 0.55f)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                drawRect(
                    color = if ((r + c) % 2 == 0) c1 else c2,
                    topLeft = Offset(c * cell, r * cell),
                    size = Size(cell, cell),
                )
            }
        }
    }
}

private fun readSvgUncompressedBytes(file: File): ByteArray {
    val raw = file.readBytes()
    val isGzip = file.name.lowercase().endsWith(".svgz") ||
        (raw.size >= 2 && raw[0] == 0x1F.toByte() && raw[1] == 0x8B.toByte())
    if (!isGzip) return raw
    return GZIPInputStream(ByteArrayInputStream(raw)).use { it.readBytes() }
}
