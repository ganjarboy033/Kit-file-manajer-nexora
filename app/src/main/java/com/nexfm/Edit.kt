package com.nexfm

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.method.TextKeyListener
import android.view.Gravity
import android.widget.EditText
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.nexfm.ui.background.NexoraBackground
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.theme.NexoraTheme
import com.nexfm.ui.theme.Nx
import android.text.Spannable
import android.text.style.ForegroundColorSpan
import android.util.Base64
import androidx.compose.material.icons.rounded.Code
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.ArrayDeque

class Edit : ComponentActivity() {
    class UndoEdit(val at: Int, val before: String, val after: String)
    class Tab(var file: File) {
        var text: String = ""
        var cs: Charset = StandardCharsets.UTF_8
        var crlf: Boolean = false
        var dirty: Boolean = false
        var ro: Boolean = false
        var streamMode: Boolean = false
        var cursor: Int = 0
        val undo = ArrayDeque<UndoEdit>()
        val redo = ArrayDeque<UndoEdit>()
    }

    companion object {
        val tabs = mutableListOf<Tab>()
        var current = 0
        val CHARSETS = listOf("UTF-8", "UTF-16LE", "UTF-16BE", "ISO-8859-1", "windows-1252", "US-ASCII")
        const val DEFAULT_CUSTOM_SYNTAX_JSON = """{"keywords":["fun","val","var","class","object","if","else","when","for","while","return","import","package","public","private","void","int","true","false","null",".class",".method",".end",".locals"],"keywordColor":"#38BDF8","stringColor":"#FBBF24","commentColor":"#94A3B8"}"""
    }

    private var editRef: EditText? = null
    private var loading = false
    private var replaying = false

    private var statusText by mutableStateOf("")
    private var showDrawer by mutableStateOf(false)
    private var showFind by mutableStateOf(false)
    private var wrap by mutableStateOf(true)
    private var fontSize by mutableIntStateOf(13)
    private var tabTick by mutableIntStateOf(0)
    private var activeModal by mutableStateOf<EditModal>(EditModal.None)

    private sealed interface EditModal {
        data object None : EditModal
        data object LineMenu : EditModal
        data object MainMenu : EditModal
        data object FileMenu : EditModal
        data object CharsetReload : EditModal
        data object CharsetSave : EditModal
        data object Linebreak : EditModal
        data object FontSize : EditModal
        data object TextTools : EditModal
        data object SyntaxConfig : EditModal
        data class Stats(val msg: String) : EditModal
        data class Confirm(val msg: String, val onOk: () -> Unit) : EditModal
        data class Ask(val title: String, val initial: String, val onOk: (String) -> Unit) : EditModal
    }

    private var customSyntaxJson by mutableStateOf("")
    private var syntaxEnabled by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val sp = getSharedPreferences("set", 0)
        fontSize = sp.getInt("edit_font_sp", 13).coerceIn(8, 28)
        syntaxEnabled = sp.getBoolean("edit_syntax_enabled", true)
        customSyntaxJson = sp.getString("edit_custom_syntax", DEFAULT_CUSTOM_SYNTAX_JSON).orEmpty()

        val path = intent.getStringExtra("path")
        val found = tabs.indexOfFirst { it.file.path == path }
        if (found >= 0) {
            current = found
        } else if (path != null) {
            val t = Tab(File(path))
            if (readTab(t, null)) {
                tabs.add(t)
                current = tabs.lastIndex
            }
        }
        if (tabs.isEmpty()) {
            finish()
            return
        }

        val store = App.theme(this)
        setContent {
            NexoraTheme(store) {
                val tk = Nx.tokens
                var findQuery by remember { mutableStateOf("") }
                var replaceQuery by remember { mutableStateOf("") }

                BackHandler {
                    when {
                        activeModal !is EditModal.None -> activeModal = EditModal.None
                        showFind -> showFind = false
                        showDrawer -> showDrawer = false
                        else -> finish()
                    }
                }

                Box(Modifier.fillMaxSize()) {
                    NexoraBackground()
                    Column(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .imePadding(),
                    ) {
                        GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), shape = CircleShape, strong = true) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { finish() }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", tint = tk.palette.text)
                                }
                                IconButton(onClick = { keep(); showDrawer = !showDrawer }) {
                                    Icon(Icons.Rounded.Menu, "Daftar Tab", tint = tk.palette.text)
                                }
                                val isStreamActive = tabs.getOrNull(current)?.streamMode == true
                                IconButton(onClick = { undoRedo(false) }, enabled = !isStreamActive) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, "Undo", tint = if (isStreamActive) tk.palette.muted.copy(alpha = 0.35f) else tk.palette.text)
                                }
                                IconButton(onClick = { undoRedo(true) }, enabled = !isStreamActive) {
                                    Icon(Icons.AutoMirrored.Rounded.Redo, "Redo", tint = if (isStreamActive) tk.palette.muted.copy(alpha = 0.35f) else tk.palette.text)
                                }
                                IconButton(onClick = { tab()?.let { save(it) } }, enabled = !isStreamActive) {
                                    Icon(Icons.Rounded.Save, "Simpan", tint = if (isStreamActive) tk.palette.muted.copy(alpha = 0.35f) else tk.accent)
                                }
                                IconButton(onClick = { activeModal = EditModal.LineMenu }, enabled = !isStreamActive) {
                                    Icon(Icons.Rounded.EditNote, "Edit Baris", tint = if (isStreamActive) tk.palette.muted.copy(alpha = 0.35f) else tk.palette.text)
                                }
                                TextButton(
                                    onClick = {
                                        val cur = tab() ?: return@TextButton
                                        if (cur.streamMode && cur.file.length() > 1048576L) {
                                            toast("File > 1 MB wajib memakai mode Streaming")
                                            return@TextButton
                                        }
                                        cur.streamMode = !cur.streamMode
                                        tabTick++
                                    },
                                ) {
                                    val isStream = tabs.getOrNull(current)?.streamMode == true
                                    Text(if (isStream) "Penuh" else "Stream", color = tk.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                IconButton(onClick = { activeModal = EditModal.MainMenu }) {
                                    Icon(Icons.Rounded.MoreVert, "Menu", tint = tk.palette.text)
                                }
                            }
                        }

                        Text(
                            text = statusText,
                            color = tk.palette.muted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                        )

                        if (showDrawer) {
                            GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), strong = true) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    tabs.forEachIndexed { idx, t ->
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (idx == current) tk.accent.copy(0.18f) else androidx.compose.ui.graphics.Color.Transparent)
                                                .clickable {
                                                    keep()
                                                    current = idx
                                                    showDrawer = false
                                                    tabTick++
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                (if (t.dirty) "*" else "") + t.file.name,
                                                color = tk.palette.text,
                                                fontWeight = if (idx == current) FontWeight.Bold else FontWeight.Normal,
                                                fontSize = 13.sp,
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(onClick = { closeTab(idx) }) {
                                                Icon(Icons.Rounded.Close, "Tutup tab", tint = tk.palette.muted, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val activeTab = tabs.getOrNull(current)
                        val textArgb = tk.palette.text.toArgb()
                        // Force recomposition when tabTick changes
                        val _tick = tabTick
                        GlassSurface(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)) {
                            if (activeTab != null && activeTab.streamMode) {
                                StreamingTextEditorPane(
                                    file = activeTab.file,
                                    modifier = Modifier.fillMaxSize().padding(4.dp),
                                    fontSizeSp = fontSize,
                                    onStatus = { statusText = it },
                                    onSaved = { toast("Tersimpan: ${activeTab.file.name}") },
                                )
                            } else {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize().padding(10.dp),
                                    factory = { ctx ->
                                        object : EditText(ctx) {
                                            override fun onSelectionChanged(selStart: Int, selEnd: Int) {
                                                super.onSelectionChanged(selStart, selEnd)
                                                updateStatus()
                                            }
                                        }.apply {
                                            gravity = Gravity.TOP or Gravity.START
                                            typeface = Typeface.MONOSPACE
                                            setBackgroundColor(AndroidColor.TRANSPARENT)
                                            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                                            addTextChangedListener(object : TextWatcher {
                                                var pending: UndoEdit? = null
                                                override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
                                                    if (loading || replaying) return
                                                    pending = UndoEdit(start, s.subSequence(start, start + count).toString(), "")
                                                }
                                                override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
                                                    val t = tab()
                                                    if (loading || t == null) return
                                                    val p = pending
                                                    if (!replaying && p != null) {
                                                        val afterStr = s.subSequence(start, start + count).toString()
                                                        if (afterStr != p.before) {
                                                            t.undo.push(UndoEdit(p.at, p.before, afterStr))
                                                            if (t.undo.size > 200) t.undo.removeLast()
                                                            t.redo.clear()
                                                            t.dirty = true
                                                        }
                                                    }
                                                    updateStatus()
                                                }
                                                override fun afterTextChanged(s: Editable) {
                                                    if (!loading && !replaying && syntaxEnabled) {
                                                        applySyntaxHighlighting(s, tab()?.file?.extension.orEmpty())
                                                    }
                                                }
                                            })
                                            editRef = this
                                            applyTabToEdit(this)
                                        }
                                    },
                                    update = { et ->
                                        et.setTextColor(textArgb)
                                        et.textSize = fontSize.toFloat()
                                        et.setHorizontallyScrolling(!wrap)
                                        if (et.tag != _tick) {
                                            et.tag = _tick
                                            applyTabToEdit(et)
                                        }
                                    },
                                )
                            }
                        }

                        if (showFind) {
                            GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), strong = true) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedTextField(findQuery, { findQuery = it }, label = { Text("Cari") }, singleLine = true, modifier = Modifier.weight(1f))
                                        OutlinedTextField(replaceQuery, { replaceQuery = it }, label = { Text("Ganti") }, singleLine = true, modifier = Modifier.weight(1f))
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { search(findQuery, false) }) { Text("Prev", color = tk.accent) }
                                        TextButton(onClick = { search(findQuery, true) }) { Text("Next", color = tk.accent) }
                                        TextButton(onClick = { replaceOne(findQuery, replaceQuery) }) { Text("Ganti", color = tk.accent) }
                                        TextButton(onClick = { replaceAll(findQuery, replaceQuery) }) { Text("Semua", color = tk.accent) }
                                        IconButton(onClick = { showFind = false }) { Icon(Icons.Rounded.Close, "Tutup", tint = tk.palette.muted) }
                                    }
                                }
                            }
                        }

                        GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), shape = CircleShape) {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOf(
                                    "TAB", "{", "}", "(", ")", "[", "]", "<", ">",
                                    ";", ":", "\"", "'", "=", "/", "\\", "_", "->", "=>", "+", "-", "*",
                                ).forEach { sym ->
                                    TextButton(onClick = { insertText(if (sym == "TAB") "\t" else sym) }) {
                                        Text(sym, color = tk.palette.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    MiniAudioCard(
                        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 66.dp),
                    )

                    EditModalHost(activeModal, onDismiss = { activeModal = EditModal.None })
                }
            }
        }
    }

    @Composable
    private fun EditModalHost(modal: EditModal, onDismiss: () -> Unit) {
        if (modal is EditModal.None) return
        val tk = Nx.tokens
        Dialog(onDismissRequest = onDismiss) {
            GlassSurface(Modifier.fillMaxWidth().heightIn(max = 500.dp), strong = true) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (modal) {
                        EditModal.None -> Unit
                        EditModal.LineMenu -> {
                            val opts = listOf(
                                "Salin baris", "Potong baris", "Hapus baris", "Kosongkan baris",
                                "Ganti baris (clipboard)", "Duplikat baris", "Huruf besar", "Huruf kecil",
                                "Tambah indentasi", "Kurangi indentasi",
                            )
                            Text("Operasi Baris", color = tk.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                                itemsIndexed(opts) { idx, lbl ->
                                    TextButton(onClick = { onDismiss(); applyLineOp(idx) }, modifier = Modifier.fillMaxWidth()) {
                                        Text(lbl, color = tk.palette.text, modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                        EditModal.MainMenu -> {
                            Text("Menu Editor", color = tk.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            val t = tab() ?: return@Column
                            val items: List<Pair<String, () -> Unit>> = listOf(
                                "File" to { activeModal = EditModal.FileMenu },
                                "Cari & ganti" to { onDismiss(); showFind = true },
                                "Langsung ke baris" to {
                                    activeModal = EditModal.Ask("Nomor baris", "") { v ->
                                        if (v.matches(Regex("\\d{1,7}"))) {
                                            val et = editRef ?: return@Ask
                                            val s = et.text.toString()
                                            var at = 0
                                            var i = 1
                                            val target = v.toInt()
                                            while (i < target) {
                                                val nxt = s.indexOf('\n', at)
                                                if (nxt < 0) break
                                                at = nxt + 1
                                                i++
                                            }
                                            et.requestFocus()
                                            et.setSelection(at)
                                        }
                                    }
                                },
                                ((if (wrap) "✓ " else "") + "Bungkus kata") to { onDismiss(); wrap = !wrap; keep(); tabTick += 1 },
                                ((if (t.ro) "✓ " else "") + "Mode hanya baca") to { onDismiss(); keep(); t.ro = !t.ro; tabTick += 1 },
                                "Ukuran huruf ($fontSize)" to { activeModal = EditModal.FontSize },
                                "Alat Teks (Base64 / Hash / JSON)" to { activeModal = EditModal.TextTools },
                                ((if (syntaxEnabled) "✓ " else "") + "Sintaks Kustom & Warna") to { activeModal = EditModal.SyntaxConfig },
                                "Tutup file" to { onDismiss(); closeTab(current) },
                            )
                            items.forEach { (lbl, act) ->
                                TextButton(onClick = act, modifier = Modifier.fillMaxWidth()) {
                                    Text(lbl, color = tk.palette.text, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                        EditModal.FileMenu -> {
                            val t = tab() ?: return@Column
                            Text("File", color = tk.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            val items: List<Pair<String, () -> Unit>> = listOf(
                                "Simpan sebagai" to {
                                    activeModal = EditModal.Ask("Simpan sebagai", t.file.path) { path ->
                                        if (path.isNotEmpty()) {
                                            val to = File(path)
                                            val go: () -> Unit = {
                                                keep()
                                                if (writeTab(t, to)) {
                                                    t.file = to; t.dirty = false; t.ro = false; tabTick += 1; toast("Tersimpan")
                                                }
                                            }
                                            if (to.exists()) activeModal = EditModal.Confirm("Timpa ${to.name}?", go) else go()
                                        }
                                    }
                                },
                                "Muat ulang file" to { onDismiss(); reload(t, t.cs) },
                                "Muat ulang dengan charset" to { activeModal = EditModal.CharsetReload },
                                "Setel penyandian disimpan" to { activeModal = EditModal.CharsetSave },
                                "Linebreak" to { activeModal = EditModal.Linebreak },
                                "Statistik" to {
                                    val s = editRef?.text?.toString() ?: ""
                                    val words = s.trim()
                                    val msg = "Baris: ${s.length - s.replace("\n", "").length + 1}\nKata: ${if (words.isEmpty()) 0 else words.split(Regex("\\s+")).size}\nKarakter: ${s.length}"
                                    activeModal = EditModal.Stats(msg)
                                },
                            )
                            items.forEach { (lbl, act) ->
                                TextButton(onClick = act, modifier = Modifier.fillMaxWidth()) {
                                    Text(lbl, color = tk.palette.text, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                        EditModal.CharsetReload -> {
                            Text("Muat Ulang Charset", color = tk.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            CHARSETS.forEach { cs ->
                                TextButton(onClick = { onDismiss(); tab()?.let { reload(it, Charset.forName(cs)) } }, modifier = Modifier.fillMaxWidth()) {
                                    Text(cs, color = tk.palette.text, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                        EditModal.CharsetSave -> {
                            Text("Simpan Sebagai Charset", color = tk.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            CHARSETS.forEach { cs ->
                                TextButton(onClick = {
                                    onDismiss()
                                    tab()?.let { it.cs = Charset.forName(cs); it.dirty = true; updateStatus() }
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text(cs, color = tk.palette.text, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                        EditModal.Linebreak -> {
                            Text("Linebreak", color = tk.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            listOf("LF (Unix)" to false, "CRLF (Windows)" to true).forEach { (lbl, crlf) ->
                                TextButton(onClick = {
                                    onDismiss()
                                    tab()?.let { it.crlf = crlf; it.dirty = true; updateStatus() }
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text(lbl, color = tk.palette.text, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                        EditModal.FontSize -> {
                            Text("Ukuran Huruf Editor (${fontSize} sp)", color = tk.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            androidx.compose.material3.Slider(
                                value = fontSize.toFloat(),
                                onValueChange = {
                                    fontSize = it.toInt().coerceIn(8, 28)
                                    getSharedPreferences("set", 0).edit().putInt("edit_font_sp", fontSize).apply()
                                },
                                valueRange = 8f..28f,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(10, 12, 14, 17, 21).forEach { sz ->
                                    TextButton(
                                        onClick = {
                                            fontSize = sz
                                            getSharedPreferences("set", 0).edit().putInt("edit_font_sp", sz).apply()
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("$sz", color = if (fontSize == sz) tk.accent else tk.palette.text, fontWeight = if (fontSize == sz) FontWeight.Bold else FontWeight.Normal)
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = onDismiss) { Text("Selesai", color = tk.accent, fontWeight = FontWeight.Bold) }
                            }
                        }
                        EditModal.TextTools -> {
                            Text("Alat Teks, Encoding & Hash", color = tk.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            val tools = listOf<Pair<String, () -> Unit>>(
                                "Base64 Encode (Teks terpilih / Semua)" to { transformSelectionOrAll { Base64.encodeToString(it.toByteArray(Charsets.UTF_8), Base64.NO_WRAP) } },
                                "Base64 Decode (Teks terpilih / Semua)" to { transformSelectionOrAll { String(Base64.decode(it.trim(), Base64.DEFAULT), Charsets.UTF_8) } },
                                "URL Encode" to { transformSelectionOrAll { URLEncoder.encode(it, "UTF-8") } },
                                "URL Decode" to { transformSelectionOrAll { URLDecoder.decode(it, "UTF-8") } },
                                "Rapikan JSON (Pretty Print)" to { transformSelectionOrAll { prettyFormatJson(it) } },
                                "Minifikasi JSON" to { transformSelectionOrAll { minifyJson(it) } },
                                "Hitung Hash (MD5 / SHA-1 / SHA-256)" to {
                                    val src = selectedOrAllText()
                                    val report = buildString {
                                        append("MD5:\n").append(hashText(src, "MD5")).append("\n\n")
                                        append("SHA-1:\n").append(hashText(src, "SHA-1")).append("\n\n")
                                        append("SHA-256:\n").append(hashText(src, "SHA-256"))
                                    }
                                    activeModal = EditModal.Stats(report)
                                },
                            )
                            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                                itemsIndexed(tools) { _, (lbl, act) ->
                                    TextButton(
                                        onClick = {
                                            if (lbl.contains("Hash")) act()
                                            else {
                                                onDismiss()
                                                act()
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(lbl, color = tk.palette.text, modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                        EditModal.SyntaxConfig -> {
                            var jsonDraft by remember { mutableStateOf(customSyntaxJson) }
                            var enabledDraft by remember { mutableStateOf(syntaxEnabled) }
                            Text("Profil Sintaks Kustom (JSON)", color = tk.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Aktifkan Pewarnaan Sintaks", color = tk.palette.text, fontSize = 13.sp)
                                androidx.compose.material3.Switch(checked = enabledDraft, onCheckedChange = { enabledDraft = it })
                            }
                            OutlinedTextField(
                                value = jsonDraft,
                                onValueChange = { jsonDraft = it },
                                label = { Text("Aturan JSON (keywords, keywordColor, stringColor, commentColor)") },
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                TextButton(onClick = { jsonDraft = DEFAULT_CUSTOM_SYNTAX_JSON }) {
                                    Text("Reset Default", color = tk.palette.muted)
                                }
                                Row {
                                    TextButton(onClick = onDismiss) { Text("Batal", color = tk.palette.muted) }
                                    TextButton(onClick = {
                                        syntaxEnabled = enabledDraft
                                        customSyntaxJson = jsonDraft
                                        getSharedPreferences("set", 0).edit()
                                            .putBoolean("edit_syntax_enabled", syntaxEnabled)
                                            .putString("edit_custom_syntax", customSyntaxJson)
                                            .apply()
                                        editRef?.text?.let { applySyntaxHighlighting(it, tab()?.file?.extension.orEmpty()) }
                                        onDismiss()
                                        toast("Profil sintaks diterapkan")
                                    }) { Text("Terapkan", color = tk.accent, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                        is EditModal.Stats -> {
                            Text("Statistik", color = tk.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            Text(modal.msg, color = tk.palette.muted, fontSize = 13.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = onDismiss) { Text("OK", color = tk.accent) }
                            }
                        }
                        is EditModal.Confirm -> {
                            Text("Konfirmasi", color = tk.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            Text(modal.msg, color = tk.palette.muted, fontSize = 13.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = onDismiss) { Text("Batal", color = tk.palette.muted) }
                                TextButton(onClick = { onDismiss(); modal.onOk() }) { Text("Ya", color = tk.accent, fontWeight = FontWeight.Bold) }
                            }
                        }
                        is EditModal.Ask -> {
                            var v by remember { mutableStateOf(modal.initial) }
                            Text(modal.title, color = tk.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            OutlinedTextField(v, { v = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = onDismiss) { Text("Batal", color = tk.palette.muted) }
                                TextButton(onClick = { onDismiss(); modal.onOk(v.trim()) }) { Text("OK", color = tk.accent, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onPause() {
        keep()
        super.onPause()
    }

    private fun tab(): Tab? = tabs.getOrNull(current)
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun readTab(t: Tab, forced: Charset?): Boolean {
        return try {
            if (t.file.length() > 1048576L) {
                t.streamMode = true
                t.text = ""
                t.cs = forced ?: StandardCharsets.UTF_8
                t.ro = false
                t.dirty = false
                t.undo.clear()
                t.redo.clear()
                toast("File besar (>1 MB) dibuka dalam mode Streaming")
                return true
            }
            t.streamMode = false
            val data = ByteArray(t.file.length().toInt())
            DataInputStream(FileInputStream(t.file)).use { it.readFully(data) }
            t.cs = forced ?: StandardCharsets.UTF_8
            t.ro = t.file.path.startsWith(cacheDir.path)
            val s: String = try {
                t.cs.newDecoder().decode(ByteBuffer.wrap(data)).toString().also {
                    if ('\u0000' in it) t.ro = true
                }
            } catch (_: CharacterCodingException) {
                t.ro = true
                toast("Encoding tidak cocok, dibuka hanya baca")
                String(data, t.cs)
            }
            t.crlf = "\r\n" in s
            t.text = s.replace("\r\n", "\n")
            t.cursor = 0
            t.dirty = false
            t.undo.clear()
            t.redo.clear()
            true
        } catch (e: IOException) {
            toast("Gagal membaca: ${e.message}")
            false
        }
    }

    private fun keep() {
        val t = tab() ?: return
        if (t.streamMode) return
        val et = editRef ?: return
        t.text = et.text.toString()
        t.cursor = maxOf(0, et.selectionStart)
    }

    private fun applyTabToEdit(et: EditText) {
        val t = tab() ?: return
        loading = true
        et.setText(t.text)
        et.setSelection(minOf(t.cursor, et.length()))
        et.keyListener = if (t.ro) null else TextKeyListener.getInstance()
        if (!t.ro) et.setRawInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        et.setTextIsSelectable(t.ro)
        if (syntaxEnabled) applySyntaxHighlighting(et.text, t.file.extension)
        loading = false
        updateStatus()
    }

    private fun updateStatus() {
        val t = tab() ?: return
        val et = editRef ?: return
        val s = et.text.toString()
        val at = et.selectionStart.coerceIn(0, s.length)
        var line = 1
        var start = 0
        for (i in 0 until at) {
            if (s[i] == '\n') {
                line++
                start = i + 1
            }
        }
        statusText = (if (t.dirty) "*" else "") + t.file.name + "   " + line + ":" + (at - start + 1) +
            "   " + t.cs.name() + (if (t.crlf) "  CRLF" else "  LF") + (if (t.ro) "  (hanya baca)" else "")
    }

    private fun closeTab(n: Int) {
        val go: () -> Unit = {
            val keepTab = tab()
            val gone = tabs.removeAt(n)
            showDrawer = false
            if (tabs.isEmpty()) {
                current = 0
                finish()
            } else {
                current = if (keepTab == gone) minOf(n, tabs.lastIndex) else tabs.indexOf(keepTab).coerceAtLeast(0)
                tabTick += 1
            }
        }
        keep()
        if (!tabs[n].dirty) go()
        else activeModal = EditModal.Confirm("Tutup tanpa menyimpan perubahan?", go)
    }

    private fun save(t: Tab) {
        if (t.streamMode) { toast("Gunakan tombol Simpan di bilah Streaming"); return }
        if (t.ro) { toast("Mode hanya baca"); return }
        keep()
        if (writeTab(t, t.file)) {
            t.dirty = false
            updateStatus()
            toast("Tersimpan")
        }
    }

    private fun writeTab(t: Tab, to: File): Boolean {
        val tmp = File(to.path + ".tmp~")
        try {
            val s = if (t.crlf) t.text.replace("\n", "\r\n") else t.text
            val data = t.cs.newEncoder().encode(CharBuffer.wrap(s))
            FileOutputStream(tmp).use { it.write(data.array(), 0, data.limit()) }
            if (!tmp.renameTo(to)) throw IOException("tidak bisa mengganti file")
            return true
        } catch (_: CharacterCodingException) {
            toast("Ada karakter yang tidak didukung ${t.cs.name()}")
        } catch (e: IOException) {
            toast("Gagal menyimpan: ${e.message}")
        }
        tmp.delete()
        return false
    }

    private fun insertText(s: String) {
        val t = tab() ?: return
        if (t.streamMode || t.ro) return
        val et = editRef ?: return
        val a = maxOf(0, et.selectionStart)
        val z = maxOf(0, et.selectionEnd)
        et.text.replace(minOf(a, z), maxOf(a, z), s)
    }

    private fun undoRedo(redo: Boolean) {
        val t = tab() ?: return
        if (t.streamMode || t.ro) return
        val et = editRef ?: return
        val from = if (redo) t.redo else t.undo
        val to = if (redo) t.undo else t.redo
        if (from.isEmpty()) return
        val e = from.pop()
        val old = if (redo) e.before else e.after
        val neu = if (redo) e.after else e.before
        replaying = true
        et.text.replace(e.at, e.at + old.length, neu)
        et.setSelection(e.at + neu.length)
        replaying = false
        to.push(e)
        t.dirty = true
        updateStatus()
    }

    private fun applyLineOp(w: Int) {
        val t = tab() ?: return
        val et = editRef ?: return
        if (t.ro && w != 0) { toast("Mode hanya baca"); return }
        val ed = et.text
        val s = ed.toString()
        val a = maxOf(0, et.selectionStart)
        val z = maxOf(0, et.selectionEnd)
        val lo = minOf(a, z)
        var hi = maxOf(a, z)
        if (hi > lo && s[hi - 1] == '\n') hi--
        val from = if (lo == 0) 0 else s.lastIndexOf('\n', lo - 1) + 1
        var to = s.indexOf('\n', hi)
        if (to < 0) to = s.length
        val line = s.substring(from, to)
        val clip = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        if (w <= 1) clip.setPrimaryClip(ClipData.newPlainText("baris", line))
        if (w == 1 || w == 2) {
            if (to < s.length) ed.delete(from, to + 1)
            else ed.delete(maxOf(0, from - 1), to)
        }
        if (w == 3) ed.replace(from, to, "")
        if (w == 4) {
            val c = clip.primaryClip
            if (c != null && c.itemCount > 0) ed.replace(from, to, c.getItemAt(0).coerceToText(this))
        }
        if (w == 5) ed.insert(to, "\n$line")
        if (w == 6) ed.replace(from, to, line.uppercase())
        if (w == 7) ed.replace(from, to, line.lowercase())
        if (w == 8) ed.replace(from, to, "    " + line.replace("\n", "\n    "))
        if (w == 9) ed.replace(from, to, line.replace(Regex("(?m)^( {1,4}|\t)"), ""))
    }

    private fun search(q: String, forward: Boolean) {
        val et = editRef ?: return
        val s = et.text.toString()
        if (q.isEmpty()) return
        val i = if (forward) {
            s.indexOf(q, maxOf(0, et.selectionEnd)).let { if (it < 0) s.indexOf(q) else it }
        } else {
            val before = et.selectionStart - 1
            (if (before < 0) -1 else s.lastIndexOf(q, before)).let { if (it < 0) s.lastIndexOf(q) else it }
        }
        if (i < 0) toast("Tidak ditemukan")
        else {
            et.requestFocus()
            et.setSelection(i, i + q.length)
        }
    }

    private fun replaceOne(q: String, rep: String) {
        val t = tab() ?: return
        val et = editRef ?: return
        if (t.ro) return
        val a = et.selectionStart
        val z = et.selectionEnd
        if (a >= 0 && z > a && et.text.subSequence(a, z).toString() == q) {
            et.text.replace(a, z, rep)
        }
        search(q, true)
    }

    private fun replaceAll(q: String, rep: String) {
        val t = tab() ?: return
        val et = editRef ?: return
        val s = et.text.toString()
        if (t.ro || q.isEmpty() || q !in s) return
        et.text.replace(0, s.length, s.replace(q, rep))
    }

    private fun reload(t: Tab, cs: Charset) {
        val go = { if (readTab(t, cs)) { tabTick++ } }
        if (t.dirty) activeModal = EditModal.Confirm("Buang perubahan dan muat ulang?", go) else go()
    }

    private fun selectedOrAllText(): String {
        val et = editRef ?: return ""
        val a = minOf(et.selectionStart, et.selectionEnd).coerceAtLeast(0)
        val z = maxOf(et.selectionStart, et.selectionEnd).coerceAtLeast(a)
        val s = et.text.toString()
        return if (z > a) s.substring(a, z) else s
    }

    private fun transformSelectionOrAll(transform: (String) -> String) {
        val t = tab() ?: return
        if (t.streamMode || t.ro) { toast("Mode baca-saja / streaming"); return }
        val et = editRef ?: return
        val a = minOf(et.selectionStart, et.selectionEnd).coerceAtLeast(0)
        val z = maxOf(et.selectionStart, et.selectionEnd).coerceAtLeast(a)
        val full = et.text.toString()
        val hasSel = z > a
        val target = if (hasSel) full.substring(a, z) else full
        runCatching { transform(target) }
            .onSuccess { res ->
                if (hasSel) et.text.replace(a, z, res) else et.text.replace(0, et.length(), res)
                toast("Transformasi diterapkan")
            }
            .onFailure { toast("Gagal memproses: ${it.message}") }
    }

    private fun prettyFormatJson(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("[")) JSONArray(trimmed).toString(2) else JSONObject(trimmed).toString(2)
    }

    private fun minifyJson(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("[")) JSONArray(trimmed).toString() else JSONObject(trimmed).toString()
    }

    private fun hashText(input: String, algo: String): String =
        MessageDigest.getInstance(algo).digest(input.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun applySyntaxHighlighting(editable: Editable, ext: String) {
        val text = editable.toString()
        if (text.length > 60_000) return // Jaga kelancaran UI di berkas besar
        editable.getSpans(0, editable.length, ForegroundColorSpan::class.java).forEach { editable.removeSpan(it) }
        if (!syntaxEnabled) return

        val profile = runCatching { JSONObject(customSyntaxJson.ifBlank { DEFAULT_CUSTOM_SYNTAX_JSON }) }.getOrNull()
        val kwColor = runCatching { AndroidColor.parseColor(profile?.optString("keywordColor", "#38BDF8")) }.getOrDefault(AndroidColor.CYAN)
        val strColor = runCatching { AndroidColor.parseColor(profile?.optString("stringColor", "#FBBF24")) }.getOrDefault(AndroidColor.YELLOW)
        val cmtColor = runCatching { AndroidColor.parseColor(profile?.optString("commentColor", "#94A3B8")) }.getOrDefault(AndroidColor.GRAY)

        val kws = mutableListOf<String>()
        val arr = profile?.optJSONArray("keywords")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val w = arr.optString(i).trim()
                if (w.isNotEmpty()) kws.add(Regex.escape(w))
            }
        }
        if (kws.isNotEmpty()) {
            val kwRegex = Regex("(?:^|(?<=[^\\w.]))(${kws.joinToString("|")})(?=[^\\w]|$)")
            for (m in kwRegex.findAll(text)) {
                editable.setSpan(ForegroundColorSpan(kwColor), m.range.first, m.range.last + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        val strRegex = Regex("\"([^\"\\\\]|\\\\.)*\"")
        for (m in strRegex.findAll(text)) {
            editable.setSpan(ForegroundColorSpan(strColor), m.range.first, m.range.last + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val cmtRegex = if (ext.equals("xml", true) || ext.equals("html", true)) {
            Regex("<!--[\\s\\S]*?-->")
        } else {
            Regex("(//|#).*")
        }
        for (m in cmtRegex.findAll(text)) {
            editable.setSpan(ForegroundColorSpan(cmtColor), m.range.first, m.range.last + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
