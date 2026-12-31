package com.nexfm

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipFile

private const val TEXT_CHUNK_BYTES = 32 * 1024
private const val HEX_PAGE_BYTES = 2 * 1024

@Composable
fun UniversalReaderContent(
    file: File,
    initialTab: Int,
    ops: Ops,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    var tab by remember(file.path) { mutableIntStateOf(initialTab) }
    var page by remember(file.path, tab) { mutableIntStateOf(0) }
    var charsetIdx by remember(file.path) { mutableStateOf(0) }
    var fontSp by remember { mutableIntStateOf(12) }
    var showLineNumbers by remember { mutableStateOf(true) }
    var searchQuery by remember(file.path) { mutableStateOf("") }
    var loadedText by remember(file.path) { mutableStateOf("Memuat…") }
    var infoRows by remember(file.path) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }

    val charsets = listOf(
        "UTF-8" to StandardCharsets.UTF_8,
        "ISO-8859-1" to StandardCharsets.ISO_8859_1,
        "UTF-16LE" to StandardCharsets.UTF_16LE,
    )
    val fileLen = remember(file.path) { maxOf(0L, file.length()) }
    val totalTextPages = remember(fileLen) { maxOf(1, ((fileLen + TEXT_CHUNK_BYTES - 1) / TEXT_CHUNK_BYTES).toInt()) }
    val totalHexPages = remember(fileLen) { maxOf(1, ((fileLen + HEX_PAGE_BYTES - 1) / HEX_PAGE_BYTES).toInt()) }
    val activeTotalPages = if (tab == 0) totalTextPages else totalHexPages

    LaunchedEffect(file.path, tab, page, charsetIdx) {
        withContext(Dispatchers.IO) {
            when (tab) {
                0 -> {
                    val text = runCatching {
                        val offset = page.toLong() * TEXT_CHUNK_BYTES
                        if (!file.canRead()) {
                            "File tidak dapat dibaca langsung (${file.path})"
                        } else if (fileLen == 0L) {
                            "(File kosong)"
                        } else {
                            RandomAccessFile(file, "r").use { raf ->
                                raf.seek(offset.coerceAtMost(maxOf(0L, fileLen - 1)))
                                val toRead = minOf(TEXT_CHUNK_BYTES.toLong(), fileLen - offset).toInt().coerceAtLeast(0)
                                val buf = ByteArray(toRead)
                                raf.readFully(buf)
                                String(buf, charsets[charsetIdx].second)
                            }
                        }
                    }.getOrElse { "Gagal membaca: ${it.message}" }
                    loadedText = text
                }
                1 -> {
                    val hex = runCatching {
                        val offset = page.toLong() * HEX_PAGE_BYTES
                        if (!file.canRead()) {
                            "File tidak dapat dibaca langsung"
                        } else if (fileLen == 0L) {
                            "(0 byte)"
                        } else {
                            RandomAccessFile(file, "r").use { raf ->
                                raf.seek(offset.coerceAtMost(maxOf(0L, fileLen - 1)))
                                val toRead = minOf(HEX_PAGE_BYTES.toLong(), fileLen - offset).toInt().coerceAtLeast(0)
                                val buf = ByteArray(toRead)
                                raf.readFully(buf)
                                formatHexDump(buf, offset)
                            }
                        }
                    }.getOrElse { "Gagal membaca hex: ${it.message}" }
                    loadedText = hex
                }
                else -> {
                    val sdf = SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale.getDefault())
                    val rows = mutableListOf(
                        "Nama" to file.name,
                        "Path" to file.path,
                        "Tipe/Header" to FastEngine.readFileMagicAndType(file),
                        "Ukuran" to "${Formatter.formatShortFileSize(ctx, fileLen)} ($fileLen B)",
                        "Izin" to FastEngine.formatPerms(file),
                        "Diubah" to sdf.format(Date(file.lastModified())),
                    )
                    if (Ops.isZip(file.name)) {
                        runCatching {
                            ZipFile(file).use { z ->
                                rows += "Entry Arsip" to "${z.size()} item"
                            }
                        }
                    }
                    infoRows = rows
                }
            }
        }
    }

    Column(Modifier.fillMaxWidth().heightIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    file.name,
                    color = t.palette.text,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${Formatter.formatShortFileSize(ctx, fileLen)} · ${FastEngine.readFileMagicAndType(file)}",
                    color = t.accent,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (tab != 2) {
                TextButton(onClick = { fontSp = (fontSp - 1).coerceAtLeast(8) }) {
                    Text("A-", color = t.palette.text, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { fontSp = (fontSp + 1).coerceAtMost(24) }) {
                    Text("A+", color = t.accent, fontWeight = FontWeight.Bold)
                }
            }
            IconButton(onClick = { ops.dismissModal() }) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = t.palette.muted)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Teks", "Hex / Biner", "Info").forEachIndexed { idx, lbl ->
                FilterChip(
                    selected = tab == idx,
                    onClick = { tab = idx },
                    label = { Text(lbl, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = t.accent.copy(alpha = 0.22f),
                        selectedLabelColor = t.accent,
                    ),
                )
            }
            Spacer(Modifier.weight(1f))
            if (tab == 0) {
                IconButton(onClick = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(file.name, loadedText))
                    ops.toast("Teks disalin ke clipboard")
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin teks", tint = t.accent, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (tab == 0) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = { Text("Saring baris di halaman ini…", fontSize = 11.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = t.palette.muted, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { charsetIdx = (charsetIdx + 1) % charsets.size }) {
                    Text(charsets[charsetIdx].first, color = t.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { showLineNumbers = !showLineNumbers }) {
                    Text(if (showLineNumbers) "#On" else "#Off", color = t.palette.muted, fontSize = 11.sp)
                }
            }
        }

        GlassSurface(Modifier.weight(1f, fill = false).fillMaxWidth().heightIn(min = 220.dp, max = 340.dp)) {
            if (tab == 1) {
                StreamingHexEditorPane(
                    file = file,
                    modifier = Modifier.fillMaxSize(),
                    fontSizeSp = fontSp,
                    onMessage = { ops.toast(it) },
                )
            } else if (tab == 2) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    infoRows.forEach { (k, v) ->
                        Column {
                            Text(k, color = t.palette.muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            SelectionContainer {
                                Text(v, color = t.palette.text, fontSize = 12.sp)
                            }
                        }
                    }
                }
            } else {
                val displayText = remember(loadedText, tab, searchQuery, showLineNumbers) {
                    if (tab == 1) {
                        loadedText
                    } else {
                        val q = searchQuery.trim().lowercase()
                        val lines = loadedText.lines()
                        val filtered = if (q.isEmpty()) lines.withIndex().toList()
                        else lines.withIndex().filter { it.value.lowercase().contains(q) }
                        if (filtered.isEmpty()) "(Tidak ada baris cocok dengan \"$searchQuery\")"
                        else filtered.joinToString("\n") { (idx, ln) ->
                            if (showLineNumbers) "${(idx + 1).toString().padStart(4, ' ')} | $ln" else ln
                        }
                    }
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp),
                ) {
                    SelectionContainer {
                        Text(
                            displayText,
                            color = t.palette.text,
                            fontFamily = FontFamily.Monospace,
                            fontSize = fontSp.sp,
                            lineHeight = (fontSp + 4).sp,
                        )
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            if (tab == 0 && activeTotalPages > 1) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (page > 0) page-- }, enabled = page > 0) {
                        Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Halaman sebelumnya", tint = if (page > 0) t.accent else t.palette.muted.copy(0.4f))
                    }
                    Text("Hal ${page + 1}/$activeTotalPages", color = t.palette.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    IconButton(onClick = { if (page + 1 < activeTotalPages) page++ }, enabled = page + 1 < activeTotalPages) {
                        Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Halaman berikutnya", tint = if (page + 1 < activeTotalPages) t.accent else t.palette.muted.copy(0.4f))
                    }
                }
            } else {
                Spacer(Modifier.size(1.dp))
            }
            Row {
                TextButton(onClick = {
                    ops.dismissModal()
                    ops.onOpenEditor?.invoke(file)
                }) {
                    Icon(Icons.Rounded.Edit, null, tint = t.accent, modifier = Modifier.size(16.dp))
                    Text(" Editor", color = t.accent, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = {
                    ops.dismissModal()
                    ops.viewExternal(file)
                }) {
                    Text("App Lain", color = t.palette.muted)
                }
            }
        }
    }
}

private fun formatHexDump(bytes: ByteArray, baseOffset: Long): String {
    val sb = StringBuilder(bytes.size * 5)
    var i = 0
    while (i < bytes.size) {
        sb.append("%08X  ".format(baseOffset + i))
        val lineEnd = minOf(i + 16, bytes.size)
        for (j in i until i + 16) {
            if (j < lineEnd) sb.append("%02X ".format(bytes[j].toInt() and 0xFF))
            else sb.append("   ")
            if (j == i + 7) sb.append(' ')
        }
        sb.append(" |")
        for (j in i until lineEnd) {
            val c = bytes[j].toInt() and 0xFF
            sb.append(if (c in 32..126) c.toChar() else '.')
        }
        sb.append("|\n")
        i += 16
    }
    return sb.toString()
}
