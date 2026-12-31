package com.nexfm

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.theme.Nx
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import com.nexfm.SafBridge
import com.nexfm.mp.ApkPatchEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

object AxmlDecoder {

    fun isBinaryXml(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        return (b0 == 0x03 && b1 == 0x00 && b2 == 0x08 && b3 == 0x00)
    }

    fun decompile(bytes: ByteArray): String {
        return runCatching {
            if (!isBinaryXml(bytes)) {
                return String(bytes, Charsets.UTF_8)
            }
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

            // Header chunk
            val type = buf.short.toInt() and 0xFFFF
            val headerSize = buf.short.toInt() and 0xFFFF
            val chunkSize = buf.int

            val stringTable = mutableListOf<String>()
            val sb = StringBuilder()
            sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
            var indent = 0

            fun pad(): String = "    ".repeat(indent)

            while (buf.hasRemaining()) {
                val chunkStart = buf.position()
                val chunkType = buf.short.toInt() and 0xFFFF
                val chunkHeadSize = buf.short.toInt() and 0xFFFF
                val size = buf.int
                if (size <= 0) break

                when (chunkType) {
                    0x0001 -> { // String Pool
                        val stringCount = buf.int
                        val styleCount = buf.int
                        val flags = buf.int
                        val stringsStart = buf.int
                        val stylesStart = buf.int

                        val offsets = IntArray(stringCount)
                        for (i in 0 until stringCount) {
                            offsets[i] = buf.int
                        }

                        val isUtf8 = (flags and (1 shl 8)) != 0
                        val poolBase = chunkStart + stringsStart

                        for (i in 0 until stringCount) {
                            val strOffset = poolBase + offsets[i]
                            if (strOffset < bytes.size) {
                                if (isUtf8) {
                                    var pos = strOffset
                                    val len1 = bytes[pos].toInt() and 0xFF
                                    pos += if ((len1 and 0x80) != 0) 2 else 1
                                    val len2 = bytes[pos].toInt() and 0xFF
                                    pos += if ((len2 and 0x80) != 0) 2 else 1
                                    val strBytes = mutableListOf<Byte>()
                                    while (pos < bytes.size && bytes[pos] != 0.toByte()) {
                                        strBytes.add(bytes[pos])
                                        pos++
                                    }
                                    stringTable.add(String(strBytes.toByteArray(), Charsets.UTF_8))
                                } else {
                                    val len = ((bytes[strOffset + 1].toInt() and 0xFF) shl 8) or (bytes[strOffset].toInt() and 0xFF)
                                    val textBytes = ByteArray(len * 2)
                                    System.arraycopy(bytes, strOffset + 2, textBytes, 0, len * 2)
                                    stringTable.add(String(textBytes, Charsets.UTF_16LE))
                                }
                            } else {
                                stringTable.add("")
                            }
                        }
                        buf.position(chunkStart + size)
                    }
                    0x0100 -> { // Start Namespace
                        buf.int // line
                        buf.int // comment
                        val prefix = stringTable.getOrElse(buf.int) { "" }
                        val uri = stringTable.getOrElse(buf.int) { "" }
                        buf.position(chunkStart + size)
                    }
                    0x0101 -> { // End Namespace
                        buf.position(chunkStart + size)
                    }
                    0x0102 -> { // Start Tag
                        buf.int // line
                        buf.int // comment
                        val nsIdx = buf.int
                        val nameIdx = buf.int
                        buf.short // attrStart
                        buf.short // attrSize
                        val attrCount = buf.short.toInt() and 0xFFFF
                        buf.short // idIndex
                        buf.short // classIndex
                        buf.short // styleIndex

                        val tagName = stringTable.getOrElse(nameIdx) { "tag" }
                        sb.append(pad()).append("<").append(tagName)

                        if (indent == 0) {
                            sb.append(" xmlns:android=\"http://schemas.android.com/apk/res/android\"")
                        }

                        for (i in 0 until attrCount) {
                            val aNs = buf.int
                            val aName = buf.int
                            val aRawVal = buf.int
                            val aType = buf.int shr 24
                            val aData = buf.int

                            val attrName = stringTable.getOrElse(aName) { "attr_$i" }
                            val attrVal = if (aRawVal != -1 && aRawVal in stringTable.indices) {
                                stringTable[aRawVal]
                            } else {
                                when (aType) {
                                    0x03 -> stringTable.getOrElse(aData) { "@ref/0x${Integer.toHexString(aData)}" }
                                    0x12 -> if (aData != 0) "true" else "false"
                                    0x01 -> "@ref/0x${Integer.toHexString(aData)}"
                                    0x10 -> aData.toString()
                                    0x11 -> "0x${Integer.toHexString(aData)}"
                                    else -> aData.toString()
                                }
                            }
                            val prefix = if (aNs != -1) "android:" else ""
                            sb.append("\n").append(pad()).append("    ")
                                .append(prefix).append(attrName).append("=\"").append(attrVal).append("\"")
                        }
                        sb.append(">\n")
                        indent++
                        buf.position(chunkStart + size)
                    }
                    0x0103 -> { // End Tag
                        buf.int // line
                        buf.int // comment
                        val nsIdx = buf.int
                        val nameIdx = buf.int
                        val tagName = stringTable.getOrElse(nameIdx) { "tag" }
                        indent = (indent - 1).coerceAtLeast(0)
                        sb.append(pad()).append("</").append(tagName).append(">\n")
                        buf.position(chunkStart + size)
                    }
                    0x0104 -> { // Text
                        buf.int // line
                        buf.int // comment
                        val nameIdx = buf.int
                        val text = stringTable.getOrElse(nameIdx) { "" }
                        if (text.isNotBlank()) {
                            sb.append(pad()).append(text).append("\n")
                        }
                        buf.position(chunkStart + size)
                    }
                    else -> {
                        buf.position(chunkStart + size)
                    }
                }
            }
            sb.toString()
        }.getOrElse {
            "<!-- Gagal mendekompilasi biner AXML: ${it.message} -->\n" + String(bytes, Charsets.UTF_8)
        }
    }
}

private fun highlightAxmlLine(line: String, isMatch: Boolean) = buildAnnotatedString {
    if (isMatch) {
        withStyle(SpanStyle(color = Color(0xFFFDE047), fontWeight = FontWeight.SemiBold)) { append(line) }
        return@buildAnnotatedString
    }
    val trimmed = line.trimStart()
    if (trimmed.startsWith("<!--") || trimmed.startsWith("<?")) {
        withStyle(SpanStyle(color = Color(0xFF94A3B8))) { append(line) }
        return@buildAnnotatedString
    }
    val tokenRegex = Regex("""(</?[\w:.-]+|/?>)|(android:[\w.-]+)|([\w.-]+)(?==)|("[^"]*")""")
    var cursor = 0
    for (m in tokenRegex.findAll(line)) {
        if (m.range.first > cursor) {
            withStyle(SpanStyle(color = Color(0xFFE2E8F0))) { append(line.substring(cursor, m.range.first)) }
        }
        val color = when {
            m.groupValues[1].isNotEmpty() -> Color(0xFFC084FC) // Tag ungu terang
            m.groupValues[2].isNotEmpty() -> Color(0xFF34D399) // android:* zamrud
            m.groupValues[3].isNotEmpty() -> Color(0xFF38BDF8) // Nama atribut biru langit
            m.groupValues[4].isNotEmpty() -> Color(0xFFFBBF24) // Value string amber
            else -> Color(0xFFE2E8F0)
        }
        withStyle(SpanStyle(color = color)) { append(m.value) }
        cursor = m.range.last + 1
    }
    if (cursor < line.length) {
        withStyle(SpanStyle(color = Color(0xFFE2E8F0))) { append(line.substring(cursor)) }
    }
}

@Composable
fun AxmlViewerDialog(
    file: File,
    onDismiss: () -> Unit,
    onExported: (File) -> Unit = {},
) {
    val ctx = LocalContext.current
    val t = Nx.tokens
    val scope = rememberCoroutineScope()
    val saf = remember(ctx) { SafBridge(ctx) }
    var rawOriginalBytes by remember { mutableStateOf<ByteArray?>(null) }
    var decompiledText by remember { mutableStateOf("Mendekompilasi AXML…") }
    var editableText by remember { mutableStateOf("") }
    var isEditing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var isBinarySource by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(file.absolutePath) {
        isLoading = true
        withContext(Dispatchers.IO) {
            val bytes = file.readBytes()
            rawOriginalBytes = bytes
            isBinarySource = AxmlDecoder.isBinaryXml(bytes)
            val txt = AxmlDecoder.decompile(bytes)
            decompiledText = txt
            editableText = txt
        }
        isLoading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(24.dp)),
            strong = true,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Code,
                        contentDescription = null,
                        tint = t.accent,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Pembuka XML Biner (AXML Viewer)",
                            color = t.palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                        )
                        Text(
                            "${file.name} · ${if (isBinarySource) "Biner AXML (0x00080003)" else "XML Teks"}",
                            color = if (isBinarySource) t.accent else t.palette.muted,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = t.palette.muted)
                    }
                }

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari tag, attribute, atau value…", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = t.palette.muted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                )

                // Decompiled Text / Editor Container
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(t.palette.surface)
                        .padding(12.dp),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(color = t.accent, modifier = Modifier.align(Alignment.Center))
                    } else if (isEditing) {
                        val scrollV = rememberScrollState()
                        BasicTextField(
                            value = editableText,
                            onValueChange = { editableText = it },
                            textStyle = TextStyle(
                                color = t.palette.text,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                            ),
                            cursorBrush = SolidColor(t.accent),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollV)
                                .testTag("axml_editor_field"),
                        )
                    } else {
                        val scrollH = rememberScrollState()
                        val scrollV = rememberScrollState()
                        val lines = remember(decompiledText, searchQuery) {
                            decompiledText.lines().mapIndexed { idx, line ->
                                val highlighted = searchQuery.isNotBlank() && line.contains(searchQuery, ignoreCase = true)
                                Triple(idx + 1, line, highlighted)
                            }
                        }

                        SelectionContainer {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(scrollV)
                                    .horizontalScroll(scrollH),
                            ) {
                                lines.forEach { (lineNum, text, isMatch) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isMatch) t.accent.copy(alpha = 0.25f) else Color.Transparent),
                                    ) {
                                        Text(
                                            "$lineNum ".padStart(4, ' '),
                                            color = t.palette.muted,
                                            fontSize = 11.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                        )
                                        Text(
                                            text = remember(text, isMatch) { highlightAxmlLine(text, isMatch) },
                                            fontSize = 11.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                statusMsg?.let { msg ->
                    Text(msg, color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }

                // Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(
                            onClick = {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("AXML", if (isEditing) editableText else decompiledText))
                                statusMsg = "XML berhasil disalin ke papan klip!"
                            },
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Salin", fontSize = 11.5.sp)
                        }

                        TextButton(
                            onClick = { isEditing = !isEditing },
                            modifier = Modifier.testTag("axml_toggle_edit_btn"),
                        ) {
                            Icon(
                                if (isEditing) Icons.Rounded.Visibility else Icons.Rounded.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (isEditing) "Pratinjau" else "Edit XML", fontSize = 11.5.sp)
                        }

                        if (isEditing) {
                            TextButton(
                                enabled = !isSaving,
                                modifier = Modifier.testTag("axml_save_compiled_btn"),
                                onClick = {
                                    isSaving = true
                                    scope.launch {
                                        runCatching {
                                            withContext(Dispatchers.IO) {
                                                val outFile = File(file.parentFile ?: ctx.filesDir, "${file.nameWithoutExtension}_compiled.xml")
                                                val orig = rawOriginalBytes
                                                val outBytes = if (isBinarySource && orig != null) {
                                                    ApkPatchEngine.compileEditedXmlTextToAxml(orig, editableText)
                                                } else {
                                                    editableText.toByteArray(Charsets.UTF_8)
                                                }
                                                saf.openOutput(outFile).use { it.write(outBytes) }
                                                outFile
                                            }
                                        }.onSuccess { out ->
                                            decompiledText = editableText
                                            statusMsg = "AXML dikompilasi & disimpan: ${out.name}"
                                            onExported(out)
                                        }.onFailure { err ->
                                            statusMsg = "Gagal kompilasi AXML: ${err.message}"
                                        }
                                        isSaving = false
                                    }
                                },
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp), tint = t.accent)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isSaving) "Menyimpan…" else "Simpan Biner", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                            }
                        } else {
                            TextButton(
                                onClick = {
                                    val dest = File(file.parentFile ?: ctx.filesDir, "${file.nameWithoutExtension}_decompiled.xml")
                                    saf.openOutput(dest).use { it.write(decompiledText.toByteArray(Charsets.UTF_8)) }
                                    statusMsg = "Diekspor: ${dest.name}"
                                    onExported(dest)
                                },
                            ) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Ekspor", fontSize = 11.5.sp)
                            }
                        }
                    }

                    TextButton(onClick = onDismiss) {
                        Text("Tutup", color = t.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
