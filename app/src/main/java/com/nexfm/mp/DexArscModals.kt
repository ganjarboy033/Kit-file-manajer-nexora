package com.nexfm.mp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import com.nexfm.TaskKind
import com.nexfm.TaskQueueManager
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.Ops
import com.nexfm.SafBridge
import com.nexfm.rememberDoubleBackGuard
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun DexExplorerModalContent(
    file: File,
    ops: Ops,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val backGuard = rememberDoubleBackGuard()

    var loading by remember(file.path) { mutableStateOf(true) }
    var error by remember(file.path) { mutableStateOf<String?>(null) }
    var overview by remember(file.path) { mutableStateOf<DexContainerOverview?>(null) }
    var selectedDexIdx by remember(file.path) { mutableIntStateOf(0) }
    var query by remember(file.path) { mutableStateOf("") }

    var activeClass by remember { mutableStateOf<DexClassSummary?>(null) }
    var activeDexName by remember { mutableStateOf("classes.dex") }
    var smaliCode by remember { mutableStateOf<String?>(null) }
    var editableSmali by remember { mutableStateOf("") }
    var editingSmali by remember { mutableStateOf(false) }
    var compilingSmali by remember { mutableStateOf(false) }
    var compileStatus by remember { mutableStateOf("") }
    var loadingSmali by remember { mutableStateOf(false) }
    var disasmJob by remember { mutableStateOf<Job?>(null) }
    val saf = remember(ctx) { SafBridge(ctx) }

    BackHandler(enabled = activeClass != null || loading || compilingSmali) {
        if (loading || loadingSmali || compilingSmali) {
            backGuard.onBackPress(ctx, onToast = { ops.toast(it) }) {
                disasmJob?.cancel()
                compilingSmali = false
                ops.dismissModal()
            }
        } else {
            activeClass = null
            smaliCode = null
            editingSmali = false
            compileStatus = ""
        }
    }

    LaunchedEffect(file.path) {
        loading = true
        error = null
        runCatching { DexArscEngine.loadDexOverview(file) }
            .onSuccess { overview = it }
            .onFailure { error = it.message ?: "Gagal membaca berkas DEX" }
        loading = false
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (activeClass != null) {
                    IconButton(onClick = { activeClass = null; smaliCode = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali ke daftar kelas", tint = t.accent)
                    }
                } else {
                    Icon(Icons.Rounded.DataObject, "Penjelajah DEX", tint = t.accent, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        activeClass?.simpleName ?: "Penjelajah DEX & Smali",
                        color = t.palette.text,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        activeClass?.className ?: file.name,
                        color = t.palette.muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (smaliCode != null) {
                IconButton(
                    onClick = {
                        editingSmali = !editingSmali
                        if (editingSmali && editableSmali.isEmpty()) editableSmali = smaliCode ?: ""
                    },
                    modifier = Modifier.testTag("dex_edit_smali_btn"),
                ) {
                    Icon(
                        if (editingSmali) Icons.Rounded.Visibility else Icons.Rounded.Edit,
                        if (editingSmali) "Mode Baca" else "Edit Smali",
                        tint = t.accent,
                    )
                }
                IconButton(onClick = {
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(activeClass?.simpleName ?: "smali", if (editingSmali) editableSmali else (smaliCode ?: "")))
                    ops.toast("Smali disalin")
                }) {
                    Icon(Icons.Rounded.ContentCopy, "Salin Smali", tint = t.accent)
                }
            }
            IconButton(onClick = { if (!compilingSmali) ops.dismissModal() }) {
                Icon(Icons.Rounded.Close, "Tutup", tint = t.palette.muted)
            }
        }

        if (loading) {
            Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = t.accent)
                    Text("Memuat kelas & metode DEX…", color = t.palette.muted, fontSize = 12.sp)
                }
            }
        } else if (error != null) {
            Text(error ?: "", color = t.error, fontSize = 12.sp)
        } else if (activeClass != null) {
            if (loadingSmali) {
                Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = t.accent)
                }
            } else if (editingSmali) {
                val cls = activeClass!!
                val isApkSrc = file.name.lowercase().endsWith(".apk")
                if (compileStatus.isNotBlank()) {
                    Text(compileStatus, color = if (compileStatus.startsWith("Gagal")) t.error else t.accent, fontSize = 11.sp)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 330.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(t.palette.surface)
                        .padding(10.dp),
                ) {
                    val scrollV = rememberScrollState()
                    BasicTextField(
                        value = editableSmali,
                        onValueChange = { editableSmali = it },
                        textStyle = TextStyle(
                            color = t.palette.text,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                        ),
                        cursorBrush = SolidColor(t.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scrollV)
                            .testTag("dex_smali_editor_field"),
                    )
                }
                PrimaryButton(
                    text = if (compilingSmali) "Merakit & Menandatangani…" else if (isApkSrc) "Rakit Smali → APK Baru (Auto-Sign)" else "Rakit Smali → DEX Baru",
                    enabled = !compilingSmali,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dex_compile_smali_btn"),
                    onClick = {
                        compilingSmali = true
                        compileStatus = "Memulai kompilasi Smali…"
                        val parent = file.parentFile ?: ops.activeDir()
                        val outFile = if (isApkSrc) {
                            File(parent, "${file.nameWithoutExtension}_smali_patched.apk")
                        } else {
                            File(parent, "${file.nameWithoutExtension}_smali_patched.dex")
                        }
                        disasmJob = scope.launch {
                            val task = TaskQueueManager.registerExternal(TaskKind.COMPRESS, "Smali → ${outFile.name}")
                            try {
                                ApkPatchEngine.compileSmaliAndSave(
                                    context = ctx,
                                    saf = saf,
                                    sourceFile = file,
                                    dexEntryName = activeDexName,
                                    targetClassDescriptor = cls.descriptor,
                                    smaliSource = editableSmali,
                                    outputFile = outFile,
                                    saveAsNewSignedApk = isApkSrc,
                                ) { p, m ->
                                    compileStatus = m
                                    TaskQueueManager.updateExternal(task.id, (p * 100).toInt(), 100, m, p)
                                }
                                smaliCode = editableSmali
                                compileStatus = "Tersimpan: ${outFile.name}"
                                TaskQueueManager.finishExternal(task.id)
                                ops.toast("Berhasil dirakit ke ${outFile.name}")
                                ops.refresh()
                            } catch (_: CancellationException) {
                                TaskQueueManager.finishExternal(task.id, cancelled = true)
                                compileStatus = "Dibatalkan"
                            } catch (e: Exception) {
                                TaskQueueManager.finishExternal(task.id, error = e.message)
                                compileStatus = "Gagal: ${e.message}"
                                ops.toast("Gagal rakit Smali")
                            } finally {
                                compilingSmali = false
                            }
                        }
                    },
                )
            } else {
                val lines = remember(smaliCode) { (smaliCode ?: "").lines() }
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(lines) { idx, line ->
                        SelectionContainer {
                            Text(
                                "${idx + 1}: $line",
                                color = if (line.trimStart().startsWith(".method") || line.trimStart().startsWith(".class")) t.accent else t.palette.text,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }
        } else {
            val ov = overview
            if (ov != null && ov.entries.isNotEmpty()) {
                val curDex = ov.entries.getOrNull(selectedDexIdx) ?: ov.entries.first()
                if (ov.entries.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(ov.entries) { idx, entry ->
                            FilterChip(
                                selected = selectedDexIdx == idx,
                                onClick = { selectedDexIdx = idx },
                                label = { Text("${entry.dexName} (${entry.classCount})", fontSize = 11.sp) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = t.accent.copy(alpha = 0.22f),
                                    selectedLabelColor = t.accent,
                                ),
                            )
                        }
                    }
                }
                Text(
                    "${curDex.classCount} Kelas • ${curDex.methodCount} Metode • ${curDex.fieldCount} Field",
                    color = t.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Cari nama kelas atau paket…", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dex_search_input"),
                )
                val filtered = remember(curDex, query) {
                    val q = query.trim().lowercase()
                    val list = if (q.isEmpty()) curDex.classes else curDex.classes.filter {
                        it.className.lowercase().contains(q)
                    }
                    list.take(300)
                }
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 330.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered, key = { it.descriptor }) { cls ->
                        GlassSurface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                activeClass = cls
                                activeDexName = curDex.dexName
                                loadingSmali = true
                                editingSmali = false
                                compileStatus = ""
                                smaliCode = null
                                editableSmali = ""
                                disasmJob = scope.launch {
                                    try {
                                        val res = DexArscEngine.disassembleClassToSmali(file, curDex.dexName, cls.descriptor)
                                        smaliCode = res
                                        editableSmali = res
                                    } catch (_: CancellationException) {
                                    } catch (e: Exception) {
                                        smaliCode = "// Gagal mendekompilasi Smali: ${e.message}"
                                    } finally {
                                        loadingSmali = false
                                    }
                                }
                            },
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(cls.simpleName, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(cls.packageName, color = t.accent, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${cls.accessText} • extends ${cls.superClass.substringAfterLast('.')} • ${cls.methodCount}M/${cls.fieldCount}F",
                                    color = t.palette.muted,
                                    fontSize = 10.5.sp,
                                )
                            }
                        }
                    }
                }
            } else {
                Text("Tidak ada berkas DEX yang dapat dibaca.", color = t.palette.muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun ArscEditorModalContent(
    file: File,
    ops: Ops,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val saf = remember(ctx) { SafBridge(ctx) }
    val backGuard = rememberDoubleBackGuard()

    var loading by remember(file.path) { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember(file.path) { mutableStateOf<String?>(null) }
    var model by remember(file.path) { mutableStateOf<ArscParsedModel?>(null) }
    val edits = remember(file.path) { mutableStateMapOf<Int, String>() }
    var query by remember(file.path) { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var saveJob by remember { mutableStateOf<Job?>(null) }

    BackHandler(enabled = saving) {
        backGuard.onBackPress(ctx, onToast = { ops.toast(it) }) {
            saveJob?.cancel()
            saving = false
        }
    }

    LaunchedEffect(file.path) {
        loading = true
        error = null
        runCatching { DexArscEngine.parseArsc(file) }
            .onSuccess { model = it }
            .onFailure { error = it.message ?: "Gagal membaca resources.arsc" }
        loading = false
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.TableChart, "Inspektor & Editor ARSC", tint = t.accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text("Editor resources.arsc", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text(file.name, color = t.palette.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = { if (!saving) ops.dismissModal() }) {
                Icon(Icons.Rounded.Close, "Tutup", tint = t.palette.muted)
            }
        }

        if (loading) {
            Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = t.accent)
            }
        } else if (error != null) {
            Text(error ?: "", color = t.error, fontSize = 12.sp)
        } else {
            val m = model
            if (m != null) {
                if (m.packages.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(m.packages) { pkg ->
                            GlassSurface(shape = RoundedCornerShape(10.dp)) {
                                Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                    Text("${pkg.name} (0x${pkg.id.toString(16)})", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Text("${pkg.typeNames.size} tipe • ${pkg.keyCount} kunci", color = t.palette.muted, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }

                Text(
                    "StringPool (${if (m.isUtf8) "UTF-8" else "UTF-16"}): ${m.strings.size} string • Diubah: ${edits.size}",
                    color = t.palette.muted,
                    fontSize = 11.sp,
                )

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter string resource…", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("arsc_search_input"),
                )

                val visibleStrings = remember(m, query, edits.size) {
                    val q = query.trim().lowercase()
                    m.strings.filter { item ->
                        val cur = edits[item.index] ?: item.current
                        q.isEmpty() || cur.lowercase().contains(q)
                    }.take(300)
                }

                editingItem?.let { (idx, initialVal) ->
                    var editVal by remember(idx) { mutableStateOf(initialVal) }
                    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), strong = true) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Ubah String #$idx", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            OutlinedTextField(
                                value = editVal,
                                onValueChange = { editVal = it },
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 4,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { editingItem = null }) { Text("Batal", color = t.palette.muted) }
                                TextButton(onClick = {
                                    edits[idx] = editVal
                                    editingItem = null
                                }) { Text("Terapkan", color = t.accent, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }

                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(visibleStrings, key = { it.index }) { item ->
                        val cur = edits[item.index] ?: item.current
                        val modified = edits.containsKey(item.index) && edits[item.index] != item.original
                        GlassSurface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            onClick = { editingItem = item.index to cur },
                        ) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("#${item.index}", color = if (modified) t.accent else t.palette.muted, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
                                Text(cur.ifEmpty { "(kosong)" }, color = t.palette.text, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Icon(Icons.Rounded.Edit, "Edit string", tint = t.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                if (edits.isNotEmpty()) {
                    PrimaryButton(
                        text = if (saving) "Menyimpan & Menandatangani…" else "Simpan Perubahan (${edits.size})",
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("arsc_save_btn"),
                        onClick = {
                            saving = true
                            val parent = file.parentFile ?: ops.activeDir()
                            val outName = if (m.isInsideApk) "${file.nameWithoutExtension}_arsc_edited.apk" else "${file.nameWithoutExtension}_edited.arsc"
                            val outFile = File(parent, outName)
                            val updatedList = m.strings.map { edits[it.index] ?: it.current }
                            saveJob = scope.launch {
                                try {
                                    DexArscEngine.saveEditedArsc(ctx, saf, m, updatedList, outFile)
                                    ops.toast("Disimpan ke ${outFile.name}")
                                    ops.refresh()
                                    ops.dismissModal()
                                } catch (_: CancellationException) {
                                } catch (e: Exception) {
                                    ops.toast("Gagal menyimpan ARSC: ${e.message}")
                                } finally {
                                    saving = false
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}
