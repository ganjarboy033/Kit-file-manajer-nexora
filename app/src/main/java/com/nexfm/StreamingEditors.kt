package com.nexfm

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.engine.HexStreamEngine
import com.nexfm.engine.LargeTextEngine
import com.nexfm.engine.Line
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

private const val TEXT_WINDOW_SIZE = 64
private const val HEX_BLOCK_SIZE = 4096

/**
 * Editor teks streaming berbasis [LargeTextEngine] dengan LazyColumn per jendela baris.
 * Baris terpotong (`truncated = true`) tampil read-only, sorotan pencarian hanya pada baris terlihat,
 * dan penyimpanan memakai konfirmasi + atomic replace lalu buka ulang engine.
 */
@Composable
fun StreamingTextEditorPane(
    file: File,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 12,
    onStatus: (String) -> Unit = {},
    onSaved: () -> Unit = {},
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val backGuard = rememberDoubleBackGuard()
    val scope = rememberCoroutineScope()
    var engine by remember(file.path) { mutableStateOf<LargeTextEngine?>(null) }
    var loadError by remember(file.path) { mutableStateOf<String?>(null) }
    var lineCount by remember(file.path) { mutableIntStateOf(0) }
    var version by remember(file.path) { mutableIntStateOf(0) }
    var dirty by remember(file.path) { mutableStateOf(false) }
    var saving by remember(file.path) { mutableStateOf(false) }
    var saveJob by remember(file.path) { mutableStateOf<Job?>(null) }
    var highlightQuery by remember(file.path) { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var confirmSave by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<Pair<Int, String>?>(null) }
    val windowCache = remember(file.path, version) { mutableStateMapOf<Int, List<Line>>() }

    BackHandler(enabled = saving) {
        backGuard.onBackPress(ctx, onStatus) {
            saveJob?.cancel()
            saveJob = null
            saving = false
        }
    }

    suspend fun reopenEngine() {
        engine?.let { runCatching { it.close() } }
        engine = null
        loadError = null
        try {
            val e = LargeTextEngine.open(file)
            engine = e
            lineCount = e.lineCount
            version++
            onStatus("Mode Streaming · ${e.lineCount} baris · ${file.length()} B")
        } catch (ex: Exception) {
            loadError = ex.message ?: "Gagal membuka file"
        }
    }

    LaunchedEffect(file.path) {
        reopenEngine()
    }

    DisposableEffect(engine) {
        val current = engine
        onDispose { runCatching { current?.close() } }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(t.palette.variant.copy(alpha = 0.28f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (dirty) "Streaming · *Belum disimpan" else "Streaming · $lineCount baris",
                color = if (dirty) t.accent else t.palette.muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = { showSearch = !showSearch },
                modifier = Modifier.testTag("stream_text_search_btn"),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = "Sorot baris terlihat", tint = t.palette.text, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = {
                    val e = engine ?: return@IconButton
                    scope.launch {
                        e.undo()
                        lineCount = e.lineCount
                        version++
                        dirty = true
                    }
                },
                enabled = engine != null && !saving,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = t.palette.text, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = {
                    val e = engine ?: return@IconButton
                    scope.launch {
                        e.redo()
                        lineCount = e.lineCount
                        version++
                        dirty = true
                    }
                },
                enabled = engine != null && !saving,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", tint = t.palette.text, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = { confirmSave = true },
                enabled = engine != null && dirty && !saving,
                modifier = Modifier.testTag("stream_text_save_btn"),
            ) {
                Icon(
                    Icons.Rounded.Save,
                    contentDescription = "Simpan atomik",
                    tint = if (dirty) t.accent else t.palette.muted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        if (showSearch) {
            OutlinedTextField(
                value = highlightQuery,
                onValueChange = { highlightQuery = it },
                singleLine = true,
                placeholder = { Text("Sorot teks (baris terlihat saja)…", fontSize = 11.sp) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }

        when {
            loadError != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(loadError!!, color = t.error, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
            }
            engine == null || saving -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = t.accent)
                    Text(if (saving) "Menyimpan secara atomik…" else "Mengindeks file…", color = t.palette.muted, fontSize = 12.sp)
                }
            }
            else -> {
                val activeEngine = engine!!
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                ) {
                    items(count = lineCount, key = { "${version}_$it" }) { idx ->
                        val blockIdx = idx / TEXT_WINDOW_SIZE
                        val blockLines = windowCache[blockIdx]
                        LaunchedEffect(activeEngine, blockIdx, version) {
                            if (windowCache[blockIdx] == null) {
                                val start = blockIdx * TEXT_WINDOW_SIZE
                                val count = minOf(TEXT_WINDOW_SIZE, lineCount - start).coerceAtLeast(0)
                                windowCache[blockIdx] = activeEngine.lines(start, count)
                            }
                        }
                        val lineObj = blockLines?.getOrNull(idx % TEXT_WINDOW_SIZE)
                        val lineText = lineObj?.text ?: "…"
                        val isTruncated = lineObj?.truncated == true

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = lineObj != null && !isTruncated) {
                                    editTarget = idx to lineText
                                }
                                .padding(vertical = 2.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = (idx + 1).toString().padStart(5, ' '),
                                color = t.palette.muted.copy(alpha = 0.7f),
                                fontFamily = FontFamily.Monospace,
                                fontSize = fontSizeSp.sp,
                            )
                            Spacer(Modifier.width(8.dp))
                            if (isTruncated) {
                                Text(
                                    text = "[RO] ",
                                    color = t.error,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = fontSizeSp.sp,
                                )
                            }
                            val q = highlightQuery.trim()
                            val annotated = remember(lineText, q, t.accent, t.onAccent) {
                                if (q.isEmpty()) null else buildAnnotatedString {
                                    append(lineText)
                                    var from = 0
                                    while (true) {
                                        val at = lineText.indexOf(q, startIndex = from, ignoreCase = true)
                                        if (at < 0) break
                                        addStyle(
                                            SpanStyle(background = t.accent.copy(alpha = 0.35f), color = t.palette.text, fontWeight = FontWeight.Bold),
                                            at,
                                            at + q.length,
                                        )
                                        from = at + q.length
                                    }
                                }
                            }
                            if (annotated != null) {
                                Text(
                                    text = annotated,
                                    color = t.palette.text,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp + 4).sp,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Text(
                                    text = lineText,
                                    color = t.palette.text,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp + 4).sp,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editTarget?.let { (lineIdx, original) ->
        var value by remember(lineIdx, original) { mutableStateOf(original) }
        AlertDialog(
            onDismissRequest = { editTarget = null },
            containerColor = t.palette.surface,
            title = { Text("Edit Baris ${lineIdx + 1}", color = t.palette.text, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val e = engine ?: return@TextButton
                        editTarget = null
                        scope.launch {
                            runCatching {
                                e.replace(lineIdx, 1, value.split('\n'))
                                lineCount = e.lineCount
                                version++
                                dirty = true
                            }.onFailure { onStatus("Gagal edit: ${it.message}") }
                        }
                    },
                ) { Text("Terapkan", color = t.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editTarget = null }) { Text("Batal", color = t.palette.muted) }
            },
        )
    }

    if (confirmSave) {
        AlertDialog(
            onDismissRequest = { confirmSave = false },
            containerColor = t.palette.surface,
            title = { Text("Simpan Perubahan?", color = t.palette.text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "File \"${file.name}\" akan ditulis ke file sementara lalu diganti secara atomik.",
                    color = t.palette.muted,
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val e = engine ?: return@TextButton
                        confirmSave = false
                        saving = true
                        saveJob = scope.launch {
                            try {
                                e.saveAndClose()
                                dirty = false
                                reopenEngine()
                                onStatus("Tersimpan atomik: ${file.name}")
                                onSaved()
                            } catch (_: CancellationException) {
                                onStatus("Penyimpanan dibatalkan")
                            } catch (ex: Exception) {
                                loadError = "Gagal menyimpan: ${ex.message}"
                            } finally {
                                saving = false
                                saveJob = null
                            }
                        }
                    },
                ) { Text("SIMPAN", color = t.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSave = false }) { Text("BATAL", color = t.palette.muted) }
            },
        )
    }
}

/**
 * Penampil/editor Hex streaming berbasis [HexStreamEngine].
 * Baris 16-byte dimuat per jendela 4KB, patch byte disimpan di memori sampai commit atomik.
 */
@Composable
fun StreamingHexEditorPane(
    file: File,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 11,
    onMessage: (String) -> Unit = {},
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val backGuard = rememberDoubleBackGuard()
    val scope = rememberCoroutineScope()
    var engine by remember(file.path) { mutableStateOf<HexStreamEngine?>(null) }
    var length by remember(file.path) { mutableStateOf(0L) }
    var version by remember(file.path) { mutableIntStateOf(0) }
    var dirty by remember(file.path) { mutableStateOf(false) }
    var saving by remember(file.path) { mutableStateOf(false) }
    var saveJob by remember(file.path) { mutableStateOf<Job?>(null) }
    var error by remember(file.path) { mutableStateOf<String?>(null) }
    var confirmSave by remember { mutableStateOf(false) }
    var patchOffset by remember { mutableStateOf<Long?>(null) }
    var patchHex by remember { mutableStateOf("") }
    val blocks = remember(file.path, version) { mutableStateMapOf<Long, ByteArray>() }

    BackHandler(enabled = saving) {
        backGuard.onBackPress(ctx, onMessage) {
            saveJob?.cancel()
            saveJob = null
            saving = false
        }
    }

    fun reopen() {
        engine?.let { runCatching { it.close() } }
        engine = null
        error = null
        runCatching {
            val e = HexStreamEngine(file)
            engine = e
            length = e.length
            dirty = e.dirty
            version++
        }.onFailure { error = it.message ?: "Gagal membuka hex" }
    }

    LaunchedEffect(file.path) { reopen() }

    DisposableEffect(engine) {
        val current = engine
        onDispose { runCatching { current?.close() } }
    }

    val rowCount = remember(length) { ((length + 15L) / 16L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(t.palette.variant.copy(alpha = 0.28f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (dirty) "Hex Stream · *Perubahan belum disimpan" else "Hex Stream · $length B",
                color = if (dirty) t.accent else t.palette.muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            IconButton(
                onClick = { if (length > 0L) { patchOffset = 0L; patchHex = "00" } },
                enabled = engine != null && length > 0L && !saving,
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = "Patch byte", tint = t.palette.text, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = { confirmSave = true },
                enabled = engine != null && dirty && !saving,
                modifier = Modifier.testTag("stream_hex_save_btn"),
            ) {
                Icon(
                    Icons.Rounded.Save,
                    contentDescription = "Commit hex",
                    tint = if (dirty) t.accent else t.palette.muted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        when {
            error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(error!!, color = t.error, fontSize = 12.sp, modifier = Modifier.padding(12.dp))
            }
            engine == null || saving -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = t.accent)
            }
            rowCount == 0 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("(0 byte)", color = t.palette.muted, fontSize = 12.sp)
            }
            else -> {
                val activeEngine = engine!!
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                ) {
                    items(count = rowCount, key = { "${version}_$it" }) { rowIdx ->
                        val rowOffset = rowIdx.toLong() * 16L
                        val blockOffset = (rowOffset / HEX_BLOCK_SIZE) * HEX_BLOCK_SIZE
                        LaunchedEffect(activeEngine, blockOffset, version) {
                            if (blocks[blockOffset] == null) {
                                blocks[blockOffset] = activeEngine.window(blockOffset, HEX_BLOCK_SIZE)
                            }
                        }
                        val block = blocks[blockOffset]
                        val lineStr = remember(block, rowOffset, blockOffset) {
                            if (block == null) {
                                "%08X  …".format(rowOffset)
                            } else {
                                val start = (rowOffset - blockOffset).toInt()
                                val end = minOf(start + 16, block.size)
                                val sb = StringBuilder()
                                sb.append("%08X  ".format(rowOffset))
                                for (i in start until start + 16) {
                                    if (i < end) sb.append("%02X ".format(block[i].toInt() and 0xFF))
                                    else sb.append("   ")
                                    if (i == start + 7) sb.append(' ')
                                }
                                sb.append('|')
                                for (i in start until end) {
                                    val c = block[i].toInt() and 0xFF
                                    sb.append(if (c in 32..126) c.toChar() else '.')
                                }
                                sb.append('|')
                                sb.toString()
                            }
                        }
                        Text(
                            text = lineStr,
                            color = t.palette.text,
                            fontFamily = FontFamily.Monospace,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp + 4).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .clickable {
                                    val firstByte = block?.getOrNull((rowOffset - blockOffset).toInt())?.toInt()?.and(0xFF) ?: 0
                                    patchOffset = rowOffset
                                    patchHex = "%02X".format(firstByte)
                                }
                                .padding(vertical = 1.dp, horizontal = 2.dp),
                        )
                    }
                }
            }
        }
    }

    patchOffset?.let { off ->
        var offText by remember(off) { mutableStateOf(off.toString()) }
        var byteText by remember(off, patchHex) { mutableStateOf(patchHex) }
        AlertDialog(
            onDismissRequest = { patchOffset = null },
            containerColor = t.palette.surface,
            title = { Text("Patch Byte Hex", color = t.palette.text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = offText,
                        onValueChange = { offText = it },
                        label = { Text("Offset desimal (0..${maxOf(0L, length - 1)})") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = byteText,
                        onValueChange = { byteText = it.take(2) },
                        label = { Text("Nilai Hex (00–FF)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val e = engine ?: return@TextButton
                        val parsedOff = offText.trim().toLongOrNull()
                        val parsedByte = byteText.trim().toIntOrNull(16)
                        if (parsedOff == null || parsedOff !in 0 until length || parsedByte == null || parsedByte !in 0..255) {
                            onMessage("Offset atau nilai hex tidak valid")
                            return@TextButton
                        }
                        e.patch(parsedOff, parsedByte.toByte())
                        dirty = e.dirty
                        version++
                        patchOffset = null
                        onMessage("Byte @$parsedOff diubah ke %02X (belum disimpan)".format(parsedByte))
                    },
                ) { Text("Patch", color = t.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { patchOffset = null }) { Text("Batal", color = t.palette.muted) }
            },
        )
    }

    if (confirmSave) {
        AlertDialog(
            onDismissRequest = { confirmSave = false },
            containerColor = t.palette.surface,
            title = { Text("Simpan Patch Hex?", color = t.palette.text, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Semua patch byte pada \"${file.name}\" akan ditulis secara atomik (ukuran file tetap).",
                    color = t.palette.muted,
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val e = engine ?: return@TextButton
                        confirmSave = false
                        saving = true
                        saveJob = scope.launch {
                            try {
                                e.commitAndClose()
                                reopen()
                                onMessage("Patch hex disimpan: ${file.name}")
                            } catch (_: CancellationException) {
                                onMessage("Penyimpanan patch hex dibatalkan")
                            } catch (ex: Exception) {
                                error = "Gagal commit hex: ${ex.message}"
                            } finally {
                                saving = false
                                saveJob = null
                            }
                        }
                    },
                ) { Text("SIMPAN", color = t.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSave = false }) { Text("BATAL", color = t.palette.muted) }
            },
        )
    }
}
