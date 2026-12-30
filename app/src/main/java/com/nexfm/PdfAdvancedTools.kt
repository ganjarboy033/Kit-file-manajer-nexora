package com.nexfm

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix as AndroidMatrix
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.InflaterInputStream

enum class PdfAnnotTool(val label: String) {
    NONE("Lihat"),
    PEN("Pena"),
    HIGHLIGHT("Highlight"),
    UNDERLINE("Garis Bawah"),
    STRIKETHROUGH("Coret"),
    NOTE("Catatan"),
    FORM_TEXT("Isi Form"),
    SIGNATURE("Tanda Tangan"),
}

data class NormPoint(val x: Float, val y: Float)

data class PdfStroke(
    val tool: PdfAnnotTool,
    val colorArgb: Int,
    val widthNorm: Float,
    val points: List<NormPoint>,
)

data class PdfStickyNote(
    val id: String,
    val xNorm: Float,
    val yNorm: Float,
    val text: String,
)

data class PdfPageOrganizeItem(
    val originalIndex: Int,
    val rotationDeg: Int = 0,
)

enum class PdfCompressLevel(val label: String, val desc: String, val scale: Float, val jpegQuality: Int) {
    LOW("Rendah (Ukuran Kecil)", "Ideal untuk kirim cepat lewat chat", 0.65f, 45),
    MEDIUM("Sedang (Seimbang)", "Kualitas tetap jelas dengan ukuran lebih hemat", 0.85f, 68),
    HIGH("Tinggi (Tajam)", "Kualitas tinggi dengan kompresi ringan", 1.0f, 84),
}

object PdfAnnotationStore {
    private const val PREF_NAME = "gz_pdf_annotations"

    fun load(ctx: Context, filePath: String): Pair<Map<Int, List<PdfStroke>>, Map<Int, List<PdfStickyNote>>> {
        val raw = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString("ann_${filePath.hashCode()}", null) ?: return emptyMap<Int, List<PdfStroke>>() to emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val strokesMap = mutableMapOf<Int, List<PdfStroke>>()
            val sObj = root.optJSONObject("strokes")
            sObj?.keys()?.forEach { pKey ->
                val page = pKey.toIntOrNull() ?: return@forEach
                val arr = sObj.optJSONArray(pKey) ?: return@forEach
                val list = mutableListOf<PdfStroke>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val tool = runCatching { PdfAnnotTool.valueOf(o.optString("tool", "PEN")) }.getOrDefault(PdfAnnotTool.PEN)
                    val color = o.optInt("color", Color(0xFFEF4444).toArgb())
                    val width = o.optDouble("width", 0.005).toFloat()
                    val ptsArr = o.optJSONArray("pts") ?: JSONArray()
                    val pts = mutableListOf<NormPoint>()
                    for (j in 0 until ptsArr.length()) {
                        val pt = ptsArr.optJSONObject(j) ?: continue
                        pts.add(NormPoint(pt.optDouble("x").toFloat(), pt.optDouble("y").toFloat()))
                    }
                    if (pts.isNotEmpty()) list.add(PdfStroke(tool, color, width, pts))
                }
                strokesMap[page] = list
            }
            val notesMap = mutableMapOf<Int, List<PdfStickyNote>>()
            val nObj = root.optJSONObject("notes")
            nObj?.keys()?.forEach { pKey ->
                val page = pKey.toIntOrNull() ?: return@forEach
                val arr = nObj.optJSONArray(pKey) ?: return@forEach
                val list = mutableListOf<PdfStickyNote>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    list.add(
                        PdfStickyNote(
                            id = o.optString("id", "$page-$i"),
                            xNorm = o.optDouble("x", 0.5).toFloat(),
                            yNorm = o.optDouble("y", 0.5).toFloat(),
                            text = o.optString("text", ""),
                        ),
                    )
                }
                notesMap[page] = list
            }
            strokesMap to notesMap
        }.getOrElse { emptyMap<Int, List<PdfStroke>>() to emptyMap() }
    }

    fun save(
        ctx: Context,
        filePath: String,
        strokes: Map<Int, List<PdfStroke>>,
        notes: Map<Int, List<PdfStickyNote>>,
    ) {
        runCatching {
            val root = JSONObject()
            val sObj = JSONObject()
            strokes.forEach { (page, list) ->
                if (list.isEmpty()) return@forEach
                val arr = JSONArray()
                list.forEach { s ->
                    val o = JSONObject().apply {
                        put("tool", s.tool.name)
                        put("color", s.colorArgb)
                        put("width", s.widthNorm.toDouble())
                        val ptsArr = JSONArray()
                        s.points.forEach { p ->
                            ptsArr.put(JSONObject().put("x", p.x.toDouble()).put("y", p.y.toDouble()))
                        }
                        put("pts", ptsArr)
                    }
                    arr.put(o)
                }
                sObj.put(page.toString(), arr)
            }
            val nObj = JSONObject()
            notes.forEach { (page, list) ->
                if (list.isEmpty()) return@forEach
                val arr = JSONArray()
                list.forEach { n ->
                    arr.put(
                        JSONObject()
                            .put("id", n.id)
                            .put("x", n.xNorm.toDouble())
                            .put("y", n.yNorm.toDouble())
                            .put("text", n.text),
                    )
                }
                nObj.put(page.toString(), arr)
            }
            root.put("strokes", sObj)
            root.put("notes", nObj)
            ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("ann_${filePath.hashCode()}", root.toString())
                .apply()
        }
    }
}

/**
 * Ekstraktor teks offline ringan untuk dokumen PDF berbasis teks (BT..ET, Tj/TJ, FlateDecode).
 * Mengembalikan teks per chunk/halaman yang dapat dibaca oleh pencarian offline dan TTS.
 */
object PdfTextExtractor {
    private val streamRegex = Regex("""stream\r?\n([\s\S]*?)\r?\nendstream""")
    private val tjLiteralRegex = Regex("""\(([^()]*)\)\s*Tj""")
    private val tjArrayRegex = Regex("""\[([^\]]*)\]\s*TJ""")
    private val innerParenRegex = Regex("""\(([^()]*)\)""")

    fun extractReadableText(file: File, maxBytes: Int = 2 * 1024 * 1024): String = runCatching {
        if (!file.isFile || file.length() == 0L) return ""
        val bytes = file.inputStream().use { inp ->
            val cap = minOf(file.length(), maxBytes.toLong()).toInt()
            val buf = ByteArray(cap)
            val n = inp.read(buf)
            if (n > 0) buf.copyOf(n) else ByteArray(0)
        }
        val rawLatin = String(bytes, Charsets.ISO_8859_1)
        val out = StringBuilder()

        fun parsePdfTextOperators(content: String) {
            if (!content.contains("BT") && !content.contains("Tj") && !content.contains("TJ")) return
            for (m in tjLiteralRegex.findAll(content)) {
                val cleaned = unescapePdfLiteral(m.groupValues[1]).trim()
                if (cleaned.isNotEmpty()) out.append(cleaned).append(' ')
            }
            for (m in tjArrayRegex.findAll(content)) {
                val sb = StringBuilder()
                for (im in innerParenRegex.findAll(m.groupValues[1])) {
                    sb.append(unescapePdfLiteral(im.groupValues[1]))
                }
                val cleaned = sb.toString().trim()
                if (cleaned.isNotEmpty()) out.append(cleaned).append(' ')
            }
        }

        // 1) Parse uncompressed text operators
        parsePdfTextOperators(rawLatin)

        // 2) Try inflating FlateDecode streams
        for (m in streamRegex.findAll(rawLatin)) {
            if (out.length > 16000) break
            val streamBytes = m.groupValues[1].toByteArray(Charsets.ISO_8859_1)
            val inflated = runCatching {
                InflaterInputStream(ByteArrayInputStream(streamBytes)).use { it.readBytes() }
            }.getOrNull() ?: continue
            val text = String(inflated, Charsets.ISO_8859_1)
            parsePdfTextOperators(text)
        }

        out.toString()
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(16000)
    }.getOrDefault("")

    private fun unescapePdfLiteral(s: String): String = s
        .replace("\\n", "\n")
        .replace("\\r", " ")
        .replace("\\t", " ")
        .replace("\\(", "(")
        .replace("\\)", ")")
        .replace("\\\\", "\\")
}

object PdfBatchOps {
    suspend fun exportAnnotatedPdf(
        ctx: Context,
        sourceFile: File,
        strokesByPage: Map<Int, List<PdfStroke>>,
        notesByPage: Map<Int, List<PdfStickyNote>>,
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val pfd = ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val doc = PdfDocument()
            try {
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val w = (page.width * 2).coerceAtMost(1800)
                        val h = (page.height * 2).coerceAtMost(2600)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        val c = AndroidCanvas(bmp)
                        strokesByPage[i].orEmpty().forEach { s ->
                            val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                color = s.colorArgb
                                style = AndroidPaint.Style.STROKE
                                strokeCap = AndroidPaint.Cap.ROUND
                                strokeJoin = AndroidPaint.Join.ROUND
                                strokeWidth = (s.widthNorm * w).coerceAtLeast(2f)
                                if (s.tool == PdfAnnotTool.HIGHLIGHT) alpha = 95
                            }
                            val path = AndroidPath()
                            s.points.forEachIndexed { idx, pt ->
                                val px = pt.x * w
                                val py = pt.y * h
                                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                            }
                            c.drawPath(path, paint)
                        }
                        notesByPage[i].orEmpty().forEach { n ->
                            val nx = n.xNorm * w
                            val ny = n.yNorm * h
                            if (n.id.startsWith("form_")) {
                                val formPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                    color = AndroidColor.rgb(15, 23, 42)
                                    textSize = (w * 0.022f).coerceIn(16f, 32f)
                                }
                                c.drawText(n.text, nx, ny + 22f, formPaint)
                            } else {
                                val bgPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                    color = AndroidColor.rgb(254, 240, 138)
                                }
                                val textPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                                    color = AndroidColor.rgb(30, 41, 59)
                                    textSize = (w * 0.018f).coerceIn(14f, 26f)
                                }
                                val label = n.text.take(28)
                                val boxW = textPaint.measureText(label) + 20f
                                c.drawRoundRect(nx, ny, (nx + boxW).coerceAtMost(w.toFloat()), (ny + 36f).coerceAtMost(h.toFloat()), 8f, 8f, bgPaint)
                                c.drawText(label, nx + 10f, ny + 24f, textPaint)
                            }
                        }

                        val info = PdfDocument.PageInfo.Builder(w, h, i + 1).create()
                        val pg = doc.startPage(info)
                        pg.canvas.drawBitmap(bmp, 0f, 0f, null)
                        doc.finishPage(pg)
                        bmp.recycle()
                    }
                }
                val dest = File(
                    sourceFile.parentFile ?: ctx.filesDir,
                    "${sourceFile.nameWithoutExtension}_annotated.pdf",
                )
                FileOutputStream(dest).use { doc.writeTo(it) }
                dest
            } finally {
                doc.close()
                renderer.close()
                pfd.close()
            }
        }.getOrNull()
    }

    suspend fun mergePdfs(ctx: Context, files: List<File>, outputName: String, outDir: File): File? = withContext(Dispatchers.IO) {
        if (files.isEmpty()) return@withContext null
        runCatching {
            val doc = PdfDocument()
            var outPageNum = 1
            try {
                files.forEach { f ->
                    val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(pfd)
                    try {
                        for (i in 0 until renderer.pageCount) {
                            renderer.openPage(i).use { page ->
                                val w = (page.width * 2).coerceAtMost(1600)
                                val h = (page.height * 2).coerceAtMost(2400)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(AndroidColor.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val info = PdfDocument.PageInfo.Builder(w, h, outPageNum++).create()
                                val pg = doc.startPage(info)
                                pg.canvas.drawBitmap(bmp, 0f, 0f, null)
                                doc.finishPage(pg)
                                bmp.recycle()
                            }
                        }
                    } finally {
                        renderer.close()
                        pfd.close()
                    }
                }
                val dest = File(outDir, if (outputName.endsWith(".pdf", true)) outputName else "$outputName.pdf")
                FileOutputStream(dest).use { doc.writeTo(it) }
                dest
            } finally {
                doc.close()
            }
        }.getOrNull()
    }

    suspend fun compressPdf(ctx: Context, sourceFile: File, level: PdfCompressLevel): File? = withContext(Dispatchers.IO) {
        runCatching {
            val pfd = ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val doc = PdfDocument()
            try {
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val w = (page.width * level.scale * 1.5f).toInt().coerceIn(300, 1600)
                        val h = (page.height * level.scale * 1.5f).toInt().coerceIn(400, 2200)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        val baos = ByteArrayOutputStream()
                        bmp.compress(Bitmap.CompressFormat.JPEG, level.jpegQuality, baos)
                        val bytes = baos.toByteArray()
                        val compressedBmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: bmp

                        val info = PdfDocument.PageInfo.Builder(compressedBmp.width, compressedBmp.height, i + 1).create()
                        val pg = doc.startPage(info)
                        pg.canvas.drawBitmap(compressedBmp, 0f, 0f, null)
                        doc.finishPage(pg)
                        if (compressedBmp !== bmp) compressedBmp.recycle()
                        bmp.recycle()
                    }
                }
                val dest = File(
                    sourceFile.parentFile ?: ctx.filesDir,
                    "${sourceFile.nameWithoutExtension}_compressed_${level.name.lowercase(Locale.ROOT)}.pdf",
                )
                FileOutputStream(dest).use { doc.writeTo(it) }
                dest
            } finally {
                doc.close()
                renderer.close()
                pfd.close()
            }
        }.getOrNull()
    }

    suspend fun organizePdf(
        ctx: Context,
        sourceFile: File,
        items: List<PdfPageOrganizeItem>,
    ): File? = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext null
        runCatching {
            val pfd = ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val doc = PdfDocument()
            try {
                items.forEachIndexed { outIdx, item ->
                    if (item.originalIndex !in 0 until renderer.pageCount) return@forEachIndexed
                    renderer.openPage(item.originalIndex).use { page ->
                        val w = (page.width * 2).coerceAtMost(1800)
                        val h = (page.height * 2).coerceAtMost(2400)
                        val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        raw.eraseColor(AndroidColor.WHITE)
                        page.render(raw, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        val mat = AndroidMatrix().apply { postRotate(item.rotationDeg.toFloat()) }
                        val finalBmp = if (item.rotationDeg % 360 != 0) {
                            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, mat, true)
                        } else raw

                        val info = PdfDocument.PageInfo.Builder(finalBmp.width, finalBmp.height, outIdx + 1).create()
                        val pg = doc.startPage(info)
                        pg.canvas.drawBitmap(finalBmp, 0f, 0f, null)
                        doc.finishPage(pg)
                        if (finalBmp !== raw) finalBmp.recycle()
                        raw.recycle()
                    }
                }
                val dest = File(
                    sourceFile.parentFile ?: ctx.filesDir,
                    "${sourceFile.nameWithoutExtension}_organized.pdf",
                )
                FileOutputStream(dest).use { doc.writeTo(it) }
                dest
            } finally {
                doc.close()
                renderer.close()
                pfd.close()
            }
        }.getOrNull()
    }
}

@Composable
fun PdfSignaturePadDialog(
    onDismiss: () -> Unit,
    onSaveStroke: (PdfStroke) -> Unit,
) {
    val t = Nx.tokens
    val points = remember { mutableStateListOf<NormPoint>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tanda Tangan Digital Lokal", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Goreskan tanda tangan di kotak putih di bawah.", color = t.palette.muted, fontSize = 12.sp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.dp, t.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .pointerInput(Unit) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                points.add(NormPoint(nx, ny))
                            }
                        },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        if (points.size > 1) {
                            val p = Path()
                            points.forEachIndexed { idx, pt ->
                                val x = pt.x * size.width
                                val y = pt.y * size.height
                                if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                            }
                            drawPath(
                                p,
                                color = Color(0xFF1E293B),
                                style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                    }
                }
                TextButton(onClick = { points.clear() }) { Text("Bersihkan", color = t.error, fontSize = 12.sp) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal", color = t.palette.muted) }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (points.size > 1) {
                        // Place signature near lower-right of active page
                        val placed = points.map { NormPoint(0.55f + it.x * 0.35f, 0.72f + it.y * 0.16f) }
                        onSaveStroke(
                            PdfStroke(
                                tool = PdfAnnotTool.SIGNATURE,
                                colorArgb = Color(0xFF0F172A).toArgb(),
                                widthNorm = 0.0055f,
                                points = placed,
                            ),
                        )
                    }
                    onDismiss()
                },
            ) {
                Text("Tempel ke Halaman", color = t.accent, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
fun PdfTocDialog(
    pageCount: Int,
    currentPage: Int,
    bookmarks: Set<Int>,
    onSelectPage: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = Nx.tokens
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daftar Halaman & Bookmark", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (bookmarks.isNotEmpty()) {
                    Text("Bookmark Tersimpan:", color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        bookmarks.sorted().take(8).forEach { bp ->
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(t.accent.copy(alpha = 0.18f))
                                    .clickable { onSelectPage(bp); onDismiss() }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Bookmark, null, tint = t.accent, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("${bp + 1}", color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Text("Lompat ke Halaman:", color = t.palette.muted, fontSize = 12.sp)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(5),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items((0 until pageCount).toList()) { idx ->
                        val isCur = idx == currentPage
                        val isBm = idx in bookmarks
                        Box(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        isCur -> t.accent
                                        isBm -> t.accent.copy(alpha = 0.22f)
                                        else -> t.palette.variant.copy(alpha = 0.4f)
                                    },
                                )
                                .clickable { onSelectPage(idx); onDismiss() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${idx + 1}",
                                color = if (isCur) t.onAccent else t.palette.text,
                                fontWeight = if (isCur || isBm) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = t.accent, fontWeight = FontWeight.Bold) } },
    )
}

@Composable
fun PdfMergeDialog(
    currentFile: File,
    onMerge: (List<File>) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = Nx.tokens
    val siblingPdfs = remember(currentFile.parent) {
        currentFile.parentFile?.listFiles { f ->
            f.isFile && f.extension.equals("pdf", true)
        }?.sortedBy { it.name.lowercase(Locale.ROOT) } ?: listOf(currentFile)
    }
    var selected by remember { mutableStateOf(setOf(currentFile.absolutePath)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gabung PDF (Merge)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Pilih 2+ berkas PDF di folder ini:", color = t.palette.muted, fontSize = 12.sp)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
                    itemsIndexed(siblingPdfs) { _, pdf ->
                        val checked = pdf.absolutePath in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (checked) selected - pdf.absolutePath else selected + pdf.absolutePath
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selected = if (checked) selected - pdf.absolutePath else selected + pdf.absolutePath
                                },
                            )
                            Text(pdf.name, color = t.palette.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = t.palette.muted) } },
        confirmButton = {
            TextButton(
                enabled = selected.size >= 2,
                onClick = {
                    val chosen = siblingPdfs.filter { it.absolutePath in selected }
                    onMerge(chosen)
                    onDismiss()
                },
            ) {
                Text("Gabungkan (${selected.size})", color = if (selected.size >= 2) t.accent else t.palette.muted, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
fun PdfCompressDialog(
    onSelect: (PdfCompressLevel) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = Nx.tokens
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kompres PDF", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PdfCompressLevel.entries.forEach { lvl ->
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        onClick = { onSelect(lvl); onDismiss() },
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(lvl.label, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(lvl.desc, color = t.palette.muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Batal", color = t.palette.muted) } },
    )
}

@Composable
fun PdfOrganizeDialog(
    pageCount: Int,
    onSave: (List<PdfPageOrganizeItem>) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = Nx.tokens
    val pages = remember(pageCount) {
        mutableStateListOf<PdfPageOrganizeItem>().apply {
            repeat(pageCount) { add(PdfPageOrganizeItem(it, 0)) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Organize Halaman (${pages.size})", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(pages) { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(t.palette.variant.copy(alpha = 0.35f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Hal ${item.originalIndex + 1} (${item.rotationDeg}°)",
                            color = t.palette.text,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { pages[idx] = item.copy(rotationDeg = (item.rotationDeg + 90) % 360) },
                        ) { Icon(Icons.Rounded.RotateRight, "Putar", tint = t.accent, modifier = Modifier.size(18.dp)) }
                        IconButton(
                            enabled = idx > 0,
                            onClick = {
                                if (idx > 0) {
                                    val tmp = pages.removeAt(idx)
                                    pages.add(idx - 1, tmp)
                                }
                            },
                        ) { Icon(Icons.Rounded.ArrowUpward, "Naik", tint = if (idx > 0) t.palette.text else t.palette.muted.copy(0.3f), modifier = Modifier.size(18.dp)) }
                        IconButton(
                            enabled = idx < pages.lastIndex,
                            onClick = {
                                if (idx < pages.lastIndex) {
                                    val tmp = pages.removeAt(idx)
                                    pages.add(idx + 1, tmp)
                                }
                            },
                        ) { Icon(Icons.Rounded.ArrowDownward, "Turun", tint = if (idx < pages.lastIndex) t.palette.text else t.palette.muted.copy(0.3f), modifier = Modifier.size(18.dp)) }
                        IconButton(
                            enabled = pages.size > 1,
                            onClick = { if (pages.size > 1) pages.removeAt(idx) },
                        ) { Icon(Icons.Rounded.Delete, "Hapus", tint = if (pages.size > 1) t.error else t.palette.muted.copy(0.3f), modifier = Modifier.size(18.dp)) }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = t.palette.muted) } },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(pages.toList())
                    onDismiss()
                },
            ) {
                Icon(Icons.Rounded.Check, null, tint = t.accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Simpan PDF Baru", color = t.accent, fontWeight = FontWeight.Bold)
            }
        },
    )
}
