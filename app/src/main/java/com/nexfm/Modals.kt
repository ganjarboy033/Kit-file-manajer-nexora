package com.nexfm

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ChromeReaderMode
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.East
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.SavedSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.West
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.loaders.NxLoader
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.NxThemeStore
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun OpposingActionIcon(
    icon: ImageVector,
    toRight: Boolean,
    tint: Color,
    mirrorIcon: Boolean = false,
    iconSize: Dp = 18.dp,
) {
    val arrow = if (toRight) Icons.Rounded.East else Icons.Rounded.West
    val mainMod = if (!toRight && mirrorIcon) {
        Modifier.size(iconSize).graphicsLayer(scaleX = -1f)
    } else {
        Modifier.size(iconSize)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (!toRight) {
            Icon(arrow, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        }
        Icon(icon, contentDescription = null, tint = tint, modifier = mainMod)
        if (toRight) {
            Icon(arrow, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
fun BusyOverlay(state: BusyState, onCancel: () -> Unit) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val hasByteProgress = !state.countingPhase && state.totalBytes > 0L
    val hasItemProgress = !state.countingPhase && state.totalItems > 0
    val progress = when {
        hasByteProgress -> (state.doneBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
        hasItemProgress -> (state.doneItems.toFloat() / state.totalItems.toFloat()).coerceIn(0f, 1f)
        else -> null
    }
    val pct = progress?.let { (it * 100f).roundToInt().coerceIn(0, 100) }

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.48f)),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(Modifier.fillMaxWidth().padding(24.dp), strong = true) {
            Column(
                Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NxLoader(size = 36.dp)
                    Column(Modifier.weight(1f)) {
                        Text(state.title, color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (state.currentItem.isNotEmpty()) {
                            Text(state.currentItem, color = t.palette.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (pct != null) {
                        Text("$pct%", color = t.accent, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                }

                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = t.accent,
                        trackColor = t.palette.variant.copy(alpha = 0.55f),
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = t.accent,
                        trackColor = t.palette.variant.copy(alpha = 0.55f),
                    )
                }

                if (state.countingPhase) {
                    Text(
                        "Memindai: ${state.scannedFolders} folder · ${state.scannedFiles} file (${Formatter.formatShortFileSize(ctx, state.totalBytes)})",
                        color = t.palette.muted,
                        fontSize = 11.sp,
                    )
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        val byteText = if (state.totalBytes > 0L) {
                            "${Formatter.formatShortFileSize(ctx, state.doneBytes)} / ${Formatter.formatShortFileSize(ctx, state.totalBytes)}"
                        } else ""
                        val itemText = if (state.totalItems > 0) "${state.doneItems}/${state.totalItems} item" else ""
                        Text(listOf(byteText, itemText).filter { it.isNotEmpty() }.joinToString(" · "), color = t.palette.text, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        val speedStr = if (state.speedBps > 0L) "${Formatter.formatShortFileSize(ctx, state.speedBps)}/d" else ""
                        val etaStr = if (state.etaSeconds >= 0L) "Sisa ${state.etaSeconds}d" else ""
                        Text(listOf(speedStr, etaStr).filter { it.isNotEmpty() }.joinToString(" · "), color = t.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) {
                        Text("Batal", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ModalHost(ui: OpsUi, ops: Ops, store: NxThemeStore, onFinishApp: () -> Unit) {
    val modal = ui.modal
    if (modal is ActiveModal.None) return
    val t = Nx.tokens
    val ctx = LocalContext.current

    val isFullSearch = (modal as? ActiveModal.SearchResults)?.isFullscreen == true

    Dialog(
        onDismissRequest = { ops.dismissModal() },
        properties = DialogProperties(usePlatformDefaultWidth = !isFullSearch),
    ) {
        val surfaceMod = if (isFullSearch) {
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(8.dp)
        } else {
            Modifier.fillMaxWidth().heightIn(max = 580.dp)
        }
        GlassSurface(surfaceMod, strong = true) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (modal) {
                    ActiveModal.None -> Unit

                    is ActiveModal.ActionSheet -> {
                        val pane = ui.panes[modal.paneIdx]
                        val items = modal.items
                        val first = items.first()
                        val one = items.size == 1
                        val toRight = modal.paneIdx == 0
                        val targetLabel = if (toRight) "Kanan" else "Kiri"
                        val dirSubtitle = if (toRight) "Panel Kiri → Panel Kanan" else "Panel Kanan ← Panel Kiri"

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                if (one) first.name else "${items.size} item dipilih",
                                color = t.palette.text,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                (if (pane.zip != null) "Arsip ZIP · " else "") + dirSubtitle,
                                color = t.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (pane.items.isNotEmpty()) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (pane.sel.size < pane.items.size) {
                                        GlassSurface(
                                            Modifier.weight(1f).heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            onClick = { ops.selectAllForSheet(modal.paneIdx) },
                                        ) {
                                            Row(
                                                Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(Icons.Rounded.SelectAll, contentDescription = null, tint = t.accent, modifier = Modifier.size(16.dp))
                                                Text("Pilih semua (${pane.items.size})", color = t.palette.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                    if (pane.sel.isNotEmpty()) {
                                        GlassSurface(
                                            Modifier.weight(1f).heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            onClick = {
                                                ops.clearSelection(modal.paneIdx)
                                                ops.dismissModal()
                                            },
                                        ) {
                                            Row(
                                                Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = null, tint = t.palette.muted, modifier = Modifier.size(16.dp))
                                                Text("Batal pilih", color = t.palette.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (pane.zip != null) {
                            val zipActions: List<Triple<ImageVector, String, () -> Unit>> = buildList {
                                add(Triple(Icons.Rounded.Unarchive, "Ekstrak ke $targetLabel") { ops.extractFromZip(modal.paneIdx, items) })
                                add(Triple(Icons.Rounded.ContentCopy, "Salin ke $targetLabel") { ops.extractFromZip(modal.paneIdx, items) })
                                if (one) {
                                    add(Triple(Icons.Rounded.DriveFileRenameOutline, "Ganti nama") { ops.promptRenameZipEntry(modal.paneIdx, first) })
                                }
                                add(Triple(Icons.Rounded.DeleteOutline, "Hapus dari arsip") { ops.promptDeleteFromZip(modal.paneIdx, items) })
                                if (one && !first.dir) {
                                    add(Triple(Icons.Rounded.Info, "Buka internal") { ops.openZipEntryExternal(modal.paneIdx, first, internalViewer = true) })
                                    add(Triple(Icons.AutoMirrored.Rounded.OpenInNew, "Buka dengan…") { ops.openZipEntryExternal(modal.paneIdx, first, internalViewer = false) })
                                }
                                add(Triple(Icons.Rounded.Info, "Ukuran & Properti") { ops.computeZipProperties(modal.paneIdx, items) })
                            }
                            LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(zipActions.chunked(2)) { pair ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        pair.forEach { (ic, lbl, act) ->
                                            val directional = ic == Icons.Rounded.Unarchive || ic == Icons.Rounded.ContentCopy
                                            GlassSurface(Modifier.weight(1f), shape = RoundedCornerShape(14.dp), onClick = act) {
                                                Row(
                                                    Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    if (directional) {
                                                        OpposingActionIcon(ic, toRight = toRight, tint = t.accent, iconSize = 18.dp)
                                                    } else {
                                                        Icon(ic, contentDescription = null, tint = t.accent, modifier = Modifier.size(18.dp))
                                                    }
                                                    Text(lbl, color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            val files = items.mapNotNull { it.file }
                            val oppHasZip = ui.panes[1 - modal.paneIdx].zip != null
                            val copyLbl = if (oppHasZip) "Tambah ke ZIP" else "Salin ke $targetLabel"
                            val moveLbl = if (oppHasZip) "Pindah ke ZIP" else "Pindah ke $targetLabel"

                            val transferActions = listOf(
                                Triple(Icons.Rounded.ContentCopy, false, copyLbl) to { ops.copyOrMove(modal.paneIdx, files, false) },
                                Triple(Icons.AutoMirrored.Rounded.DriveFileMove, true, moveLbl) to { ops.copyOrMove(modal.paneIdx, files, true) },
                                Triple(Icons.Rounded.Link, false, "Tautan ke $targetLabel") to { ops.createSymlinks(modal.paneIdx, files) },
                                Triple(Icons.Rounded.Archive, false, "Kompres ke $targetLabel") to { ops.compressFiles(modal.paneIdx, files) },
                            )
                            val standardActions = listOf(
                                Triple(Icons.Rounded.DriveFileRenameOutline, "Ganti nama") { ops.promptRename(modal.paneIdx, files) },
                                Triple(Icons.Rounded.DeleteOutline, "Hapus") { ops.promptDelete(modal.paneIdx, files) },
                                Triple(Icons.Rounded.Info, "Properti") { ops.computeProperties(modal.paneIdx, files) },
                                Triple(Icons.Rounded.Share, "Bagikan") { ops.shareFiles(modal.paneIdx, files) },
                                Triple(Icons.Rounded.Unarchive, "Ekstrak ke…") {
                                    if (one && !first.dir && Ops.isZip(first.name)) ops.promptExtractTo(modal.paneIdx, first.file!!)
                                    else ops.toast("Hanya untuk satu file ZIP/APK/JAR")
                                },
                                Triple(Icons.Rounded.BookmarkAdd, "Bookmark") { ops.addBookmarks(modal.paneIdx, files) },
                                Triple(Icons.Rounded.ChromeReaderMode, "Baca Semua") {
                                    if (one && !first.dir && first.file != null) {
                                        ops.clearSelection(modal.paneIdx)
                                        ops.openUniversalReader(first.file)
                                    } else ops.toast("Pilih satu file untuk dibaca")
                                },
                                Triple(Icons.AutoMirrored.Rounded.OpenInNew, "Buka dengan…") {
                                    if (one && !first.dir) {
                                        ops.clearSelection(modal.paneIdx)
                                        ops.viewExternal(first.file!!)
                                        ops.dismissModal()
                                    } else ops.toast("Hanya untuk satu file")
                                },
                            )
                            LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(transferActions.chunked(2)) { pair ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        pair.forEach { (meta, act) ->
                                            val (ic, mirror, lbl) = meta
                                            GlassSurface(Modifier.weight(1f), shape = RoundedCornerShape(14.dp), onClick = act) {
                                                Row(
                                                    Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    OpposingActionIcon(ic, toRight = toRight, tint = t.accent, mirrorIcon = mirror, iconSize = 18.dp)
                                                    Text(lbl, color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                                items(standardActions.chunked(2)) { pair ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        pair.forEach { (ic, lbl, act) ->
                                            GlassSurface(Modifier.weight(1f), shape = RoundedCornerShape(14.dp), onClick = act) {
                                                Row(
                                                    Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    Icon(ic, contentDescription = null, tint = t.accent, modifier = Modifier.size(18.dp))
                                                    Text(lbl, color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    is ActiveModal.ApkChoice -> {
                        ModalTitle(modal.file.name)
                        ModalRow(Icons.Rounded.Android, "Info APK") { ops.dismissModal(); ops.onOpenViewer?.invoke(modal.file) }
                        ModalRow(Icons.Rounded.Unarchive, "Lihat isi arsip") { ops.dismissModal(); ops.openZip(modal.paneIdx, modal.file) }
                        ModalRow(Icons.AutoMirrored.Rounded.OpenInNew, "Pasang APK") { ops.dismissModal(); ops.viewExternal(modal.file) }
                    }

                    is ActiveModal.ScriptChoice -> {
                        ModalTitle(modal.file.name)
                        ModalRow(Icons.Rounded.DriveFileRenameOutline, "Edit skrip") { ops.dismissModal(); ops.onOpenEditor?.invoke(modal.file) }
                        ModalRow(Icons.AutoMirrored.Rounded.OpenInNew, "Jalankan skrip") { ops.dismissModal(); ops.onOpenViewer?.invoke(modal.file) }
                    }

                    is ActiveModal.OpenWithChoice -> {
                        ModalTitle(modal.file.name)
                        ModalRow(Icons.Rounded.ChromeReaderMode, "Baca Semua (Teks / Hex / Info)") {
                            ops.openUniversalReader(modal.file, 0)
                        }
                        ModalRow(Icons.Rounded.DriveFileRenameOutline, "Editor teks") { ops.dismissModal(); ops.onOpenEditor?.invoke(modal.file) }
                        ModalRow(Icons.AutoMirrored.Rounded.OpenInNew, "Penampil internal") { ops.dismissModal(); ops.onOpenViewer?.invoke(modal.file) }
                        ModalRow(Icons.Rounded.Share, "Aplikasi lain") { ops.dismissModal(); ops.viewExternal(modal.file) }
                    }

                    is ActiveModal.UniversalReader -> {
                        UniversalReaderContent(file = modal.file, initialTab = modal.initialTab, ops = ops)
                    }

                    is ActiveModal.CreateMenu -> {
                        var isFolder by remember { mutableStateOf<Boolean?>(null) }
                        var newName by remember { mutableStateOf("") }
                        if (isFolder == null) {
                            ModalTitle("Buat Baru")
                            ModalRow(Icons.Rounded.CreateNewFolder, "Folder baru") { isFolder = true }
                            ModalRow(Icons.Rounded.NoteAdd, "File baru") { isFolder = false }
                        } else {
                            ModalTitle(if (isFolder == true) "Folder Baru" else "File Baru")
                            OutlinedTextField(newName, { newName = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { ops.dismissModal() }) { Text("Batal", color = t.palette.muted) }
                                TextButton(onClick = {
                                    ops.dismissModal()
                                    ops.createFolderOrFile(modal.dir, isFolder == true, newName.trim())
                                }) { Text("Buat", color = t.accent, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }

                    is ActiveModal.InputPrompt -> {
                        var value by remember { mutableStateOf(modal.initial) }
                        ModalTitle(modal.title)
                        OutlinedTextField(
                            value = value,
                            onValueChange = { value = it },
                            singleLine = true,
                            placeholder = { if (modal.hint.isNotEmpty()) Text(modal.hint) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) { Text("Batal", color = t.palette.muted) }
                            TextButton(onClick = {
                                val s = value.trim()
                                if (!modal.allowPath && (s.contains("/") || s == ".." || s == ".")) {
                                    ops.toast("Nama tidak valid")
                                } else {
                                    ops.dismissModal()
                                    modal.onOk(s)
                                }
                            }) { Text("OK", color = t.accent, fontWeight = FontWeight.Bold) }
                        }
                    }

                    is ActiveModal.MultiRename -> {
                        var prefix by remember { mutableStateOf("") }
                        var suffix by remember { mutableStateOf("") }
                        var find by remember { mutableStateOf("") }
                        var replace by remember { mutableStateOf("") }
                        var startNo by remember { mutableStateOf("") }
                        ModalTitle("Multi-rename ${modal.files.size} item")
                        Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(prefix, { prefix = it }, label = { Text("Awalan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(suffix, { suffix = it }, label = { Text("Akhiran") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(find, { find = it }, label = { Text("Cari kata") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(replace, { replace = it }, label = { Text("Ganti dengan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(startNo, { startNo = it }, label = { Text("Nomor mulai (kosong = tanpa nomor)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) { Text("Batal", color = t.palette.muted) }
                            TextButton(onClick = { ops.applyMultiRename(modal.files, prefix, suffix, find, replace, startNo) }) {
                                Text("OK", color = t.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is ActiveModal.Properties -> {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val allCopyText = buildString {
                            append(modal.title).append("\nPath: ").append(modal.path)
                            append("\nTotal: ").append(Formatter.formatShortFileSize(ctx, modal.totalBytes)).append(" (${modal.totalBytes} B)")
                            append("\nFile: ").append(modal.fileCount).append(", Folder: ").append(modal.folderCount)
                            modal.summary.forEach { (k, v) -> append("\n$k: $v") }
                            modal.hashes.forEach { (k, v) -> append("\n$k: $v") }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                ModalTitle(modal.title)
                                Text(modal.path, color = t.palette.muted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = {
                                cm.setPrimaryClip(ClipData.newPlainText(modal.title, allCopyText))
                                ops.toast("Semua detail disalin")
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin semua", tint = t.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (modal.counting) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                color = t.accent,
                                trackColor = t.palette.variant.copy(0.45f),
                            )
                        }
                        LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            if (modal.counting) "Menghitung ukuran & isi…" else "Ringkasan Ukuran & Isi",
                                            color = t.accent,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                        )
                                        Text(
                                            "${Formatter.formatShortFileSize(ctx, modal.totalBytes)} (${modal.totalBytes} B)",
                                            color = t.palette.text,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.sp,
                                        )
                                        Text(
                                            "${modal.fileCount} berkas · ${modal.folderCount} folder",
                                            color = t.palette.muted,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                            }
                            items(modal.summary) { (k, v) ->
                                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(k, color = t.palette.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.32f))
                                    SelectionContainer(Modifier.weight(0.68f)) {
                                        Text(v, color = t.palette.text, fontSize = 11.sp)
                                    }
                                }
                            }
                            if (modal.hashes.isNotEmpty()) {
                                item {
                                    Text("Checksum", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                                }
                                items(modal.hashes) { (algo, digest) ->
                                    GlassSurface(
                                        Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        onClick = {
                                            cm.setPrimaryClip(ClipData.newPlainText(algo, digest))
                                            ops.toast("$algo disalin")
                                        },
                                    ) {
                                        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(algo, color = t.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                Text(digest, color = t.palette.text, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                            }
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin $algo", tint = t.palette.muted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) { Text("Tutup", color = t.accent, fontWeight = FontWeight.Bold) }
                        }
                    }

                    ActiveModal.SortMenu -> {
                        ModalTitle("Urutkan Berkas")
                        listOf("Nama", "Ukuran", "Tanggal", "Tipe").forEachIndexed { idx, lbl ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = ui.sort == idx, onClick = { ops.setSort(idx) })
                                Text(lbl, color = t.palette.text, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }

                    ActiveModal.MainMenu -> {
                        val activePane = ui.panes[ui.activePane]
                        val selCount = activePane.sel.size
                        ModalTitle("Menu NexFM")
                        LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (selCount > 0) {
                                item {
                                    ModalRow(Icons.Rounded.DoneAll, "Aksi $selCount item terpilih") {
                                        ops.openActionSheetForPane(ui.activePane)
                                    }
                                }
                                item {
                                    ModalRow(Icons.Rounded.Close, "Batal pilih ($selCount)") {
                                        ops.dismissModal()
                                        ops.clearSelection(ui.activePane)
                                    }
                                }
                            }
                            item {
                                ModalRow(
                                    Icons.Rounded.SelectAll,
                                    if (selCount == activePane.items.size && activePane.items.isNotEmpty()) "Batal pilih semua" else "Pilih semua di panel ini",
                                ) {
                                    ops.dismissModal()
                                    ops.selectAll(ui.activePane)
                                }
                            }
                            item {
                                ModalRow(
                                    Icons.Rounded.FormatSize,
                                    "Ukuran Font & Kepadatan (${"%.1f".format(ui.densityConfig.rowTextSp)} sp)",
                                ) { ops.openFontSettings() }
                            }
                            item {
                                ModalRow(
                                    Icons.Rounded.FilterList,
                                    if (ui.globalFilter.isNotEmpty()) "Saring file (Aktif: ${ui.globalFilter})" else "Saring file (.ekstensi / >MB)",
                                ) { ops.promptGlobalFilter() }
                            }
                            ui.lastSearch?.let { last ->
                                item {
                                    ModalRow(
                                        Icons.Rounded.SavedSearch,
                                        "Hasil Pencarian (${last.hits.size})" + if (last.scanning) " · Memindai…" else "",
                                    ) { ops.reopenLastSearch() }
                                }
                            }
                            item { ModalRow(Icons.Rounded.Refresh, "Segarkan panel") { ops.dismissModal(); ops.refresh() } }
                            item { ModalRow(Icons.Rounded.CleaningServices, "Alat (Sampah, Terbaru, Analisis)") { ops.showToolsMenu() } }
                            item { ModalRow(Icons.Rounded.Bookmarks, "Bookmark & Penyimpanan") { ops.openPlaces() } }
                            item { ModalRow(Icons.Rounded.BookmarkAdd, "Bookmark folder ini") { ops.bookmarkHere() } }
                            item { ModalRow(Icons.Rounded.Home, "Setel sebagai homepage") { ops.setHomeHere() } }
                            item {
                                ModalRow(
                                    if (ui.hidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    if (ui.hidden) "Sembunyikan berkas tersembunyi" else "Tampilkan berkas tersembunyi",
                                ) { ops.toggleHidden() }
                            }
                            item { ModalRow(Icons.Rounded.PowerSettingsNew, "Keluar aplikasi") { ops.dismissModal(); onFinishApp() } }
                        }
                    }

                    ActiveModal.FontSettings -> {
                        val dc = ui.densityConfig
                        val curScale = store.textScale ?: 1f
                        ModalTitle("Ukuran Font & Kepadatan")
                        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Font daftar file: ${"%.1f".format(dc.rowTextSp)} sp",
                                    color = t.palette.text,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { ops.setRowTextSp(dc.rowTextSp - 0.5f) }) { Text("-0.5", color = t.accent) }
                                TextButton(onClick = { ops.setRowTextSp(dc.rowTextSp + 0.5f) }) { Text("+0.5", color = t.accent) }
                            }
                            Slider(
                                value = dc.rowTextSp,
                                onValueChange = { ops.setRowTextSp(it) },
                                valueRange = 8.5f..22f,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf(10f, 11.5f, 13f, 15.5f, 18f)) { sp ->
                                    FilterChip(
                                        selected = abs(dc.rowTextSp - sp) < 0.3f,
                                        onClick = { ops.setRowTextSp(sp) },
                                        label = { Text("${sp}sp", fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = t.accent.copy(0.22f),
                                            selectedLabelColor = t.accent,
                                        ),
                                    )
                                }
                            }

                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Skala font UI & dialog: ${(curScale * 100).roundToInt()}%",
                                    color = t.palette.text,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { store.setCustomTextScale(null) }) {
                                    Text("Reset", color = t.accent, fontSize = 11.sp)
                                }
                            }
                            Slider(
                                value = curScale,
                                onValueChange = { store.setCustomTextScale(it) },
                                valueRange = 0.80f..1.45f,
                            )

                            Text("Padding baris: ${dc.rowPaddingDp} dp", color = t.palette.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Slider(
                                value = dc.rowPaddingDp.toFloat(),
                                onValueChange = { ops.setRowPaddingDp(it.roundToInt()) },
                                valueRange = 1f..14f,
                            )

                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Mode Padat (MT Style)", color = t.palette.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Switch(checked = dc.compactMode, onCheckedChange = { ops.setCompactPreset(it) })
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Tampilkan jumlah item folder", color = t.palette.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Switch(checked = dc.showFolderCounts, onCheckedChange = { ops.setShowFolderCounts(it) })
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) { Text("Selesai", color = t.accent, fontWeight = FontWeight.Bold) }
                        }
                    }

                    ActiveModal.ToolsMenu -> {
                        ModalTitle("Alat File")
                        ModalRow(Icons.Rounded.DeleteOutline, "Tempat sampah") { ops.openTrash() }
                        ModalRow(Icons.Rounded.History, "File terbaru") { ops.openRecent() }
                        ModalRow(Icons.Rounded.PieChart, "Ukuran isi folder ini") { ops.analyzeSizes() }
                        ModalRow(Icons.Rounded.CleaningServices, "Cari duplikat & sampah") { ops.scanJunk() }
                    }

                    is ActiveModal.TrashDialog -> {
                        var selected by remember { mutableStateOf<TrashEntry?>(null) }
                        ModalTitle(if (selected == null) "Tempat Sampah (${modal.entries.size})" else selected!!.data.name)
                        if (selected == null) {
                            LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(modal.entries) { e ->
                                    ModalRow(Icons.Rounded.RestoreFromTrash, e.origin) { selected = e }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                TextButton(onClick = {
                                    val slots = modal.entries.map { it.slot }
                                    ops.dismissModal()
                                    ops.erasePermanent(slots)
                                }) { Text("Kosongkan", color = Color(0xFFEF4444)) }
                                TextButton(onClick = { ops.dismissModal() }) { Text("Tutup", color = t.palette.muted) }
                            }
                        } else {
                            val item = selected!!
                            Text(item.origin, color = t.palette.muted, fontSize = 12.sp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { selected = null }) { Text("Kembali", color = t.palette.muted) }
                                TextButton(onClick = { ops.erasePermanent(listOf(item.slot)) }) { Text("Hapus Permanen", color = Color(0xFFEF4444)) }
                                TextButton(onClick = { ops.restoreTrash(item) }) { Text("Pulihkan", color = t.accent, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }

                    is ActiveModal.RecentDialog -> {
                        ModalTitle("File Terbaru")
                        LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(modal.paths) { path ->
                                ModalRow(Icons.AutoMirrored.Rounded.InsertDriveFile, File(path).name + "\n" + path) {
                                    ops.dismissModal()
                                    ops.openFile(File(path))
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { ops.clearRecent() }) { Text("Bersihkan Riwayat", color = t.accent) }
                            TextButton(onClick = { ops.dismissModal() }) { Text("Tutup", color = t.palette.muted) }
                        }
                    }

                    is ActiveModal.SearchPrompt -> {
                        var query by remember { mutableStateOf(modal.initialFilter) }
                        var scope by remember { mutableStateOf(SearchScope.FOLDER) }
                        var includeHidden by remember { mutableStateOf(true) }
                        var searchContent by remember { mutableStateOf(false) }
                        var searchZip by remember { mutableStateOf(false) }

                        val targetRoot = when (scope) {
                            SearchScope.FOLDER -> modal.dir
                            SearchScope.STORAGE -> modal.storageRoot
                            SearchScope.ROOT -> File("/")
                        }

                        ModalTitle(if (modal.isZip) "Cari di Arsip ZIP" else "Cari Cepat Tanpa Batas")
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            placeholder = { Text("Nama berkas, folder, atau .ekstensi") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (!modal.isZip) {
                            Text("Lingkup pencarian:", color = t.palette.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SearchScope.entries.forEach { sc ->
                                    FilterChip(
                                        selected = scope == sc,
                                        onClick = { scope = sc },
                                        label = { Text(sc.label, fontSize = 11.sp, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = t.accent.copy(alpha = 0.22f),
                                            selectedLabelColor = t.accent,
                                        ),
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = includeHidden, onCheckedChange = { includeHidden = it })
                                Text("Sertakan folder & file tersembunyi (.)", color = t.palette.text, fontSize = 12.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = searchContent, onCheckedChange = { searchContent = it })
                                Text("Cari di dalam isi teks (maks. 1 MB)", color = t.palette.text, fontSize = 12.sp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = searchZip, onCheckedChange = { searchZip = it })
                                Text("Cari sampai isi arsip ZIP/APK", color = t.palette.text, fontSize = 12.sp)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) { Text("Batal", color = t.palette.muted) }
                            TextButton(onClick = {
                                ops.runSearch(
                                    root = targetRoot,
                                    query = query,
                                    searchContent = searchContent,
                                    includeHidden = includeHidden,
                                    searchZip = searchZip,
                                    isZipPane = modal.isZip,
                                )
                            }) {
                                Text("Cari", color = t.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is ActiveModal.SearchResults -> {
                        var localFilter by remember { mutableStateOf("") }
                        val shownHits = remember(modal.hits, localFilter) {
                            val f = localFilter.trim().lowercase()
                            if (f.isEmpty()) modal.hits
                            else modal.hits.filter {
                                it.name.lowercase().contains(f) || (it.file?.path?.lowercase()?.contains(f) == true)
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${modal.hits.size} hasil · ${if (modal.scanning) "memindai…" else "selesai"}",
                                    color = t.palette.text,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                )
                                Text(
                                    "${modal.scannedDirs} folder · ketuk item untuk tunjukkan lokasi",
                                    color = t.palette.muted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (modal.scanning) {
                                NxLoader(size = 22.dp)
                            }
                            IconButton(onClick = { ops.toggleSearchFullscreen() }) {
                                Icon(
                                    if (modal.isFullscreen) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                                    contentDescription = if (modal.isFullscreen) "Mode modal" else "Layar penuh",
                                    tint = t.accent,
                                )
                            }
                        }
                        OutlinedTextField(
                            value = localFilter,
                            onValueChange = { localFilter = it },
                            singleLine = true,
                            placeholder = { Text("Saring di hasil (${shownHits.size})…") },
                            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = t.palette.muted, modifier = Modifier.size(18.dp)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val listMod = if (modal.isFullscreen) Modifier.weight(1f) else Modifier.heightIn(max = 310.dp)
                        LazyColumn(listMod, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(shownHits, key = { it.key }) { item ->
                                val displayPath = if (item.entry.isNotEmpty()) {
                                    "${item.file?.path ?: ""} → ${item.entry}"
                                } else {
                                    item.file?.path ?: item.name
                                }
                                GlassSurface(
                                    Modifier.fillMaxWidth().combinedClickable(
                                        onClick = { ops.revealSearchHit(item) },
                                        onLongClick = { ops.openSearchHitDirect(item) },
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Row(
                                        Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            when {
                                                item.entry.isNotEmpty() -> Icons.Rounded.FolderZip
                                                item.dir -> Icons.Rounded.Folder
                                                else -> Icons.AutoMirrored.Rounded.InsertDriveFile
                                            },
                                            contentDescription = null,
                                            tint = t.accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(item.name, color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(displayPath, color = t.palette.muted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (!item.dir && item.entry.isEmpty()) {
                                            IconButton(onClick = { ops.openSearchHitDirect(item) }) {
                                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Buka langsung", tint = t.palette.muted, modifier = Modifier.size(17.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            if (modal.scanning) {
                                TextButton(onClick = { ops.stopSearch() }) {
                                    Text("Hentikan", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                                }
                            }
                            TextButton(onClick = { ops.dismissModal() }) {
                                Text(if (modal.scanning) "Minimize" else "Tutup", color = t.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is ActiveModal.FolderSizes -> {
                        val total = modal.totalBytes.coerceAtLeast(1L)
                        ModalTitle("Analisis: ${modal.dir.name.ifEmpty { "/" }}")
                        Text(
                            buildString {
                                append("Total: ${Formatter.formatShortFileSize(ctx, modal.totalBytes)}")
                                if (modal.calculating) append(" · Menghitung (${modal.doneEntries}/${modal.totalEntries})…")
                                else append(" · ${modal.entries.size} item")
                            },
                            color = t.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (modal.calculating) {
                            val frac = if (modal.totalEntries > 0) (modal.doneEntries.toFloat() / modal.totalEntries).coerceIn(0f, 1f) else 0f
                            LinearProgressIndicator(
                                progress = { frac },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                color = t.accent,
                                trackColor = t.palette.variant.copy(0.45f),
                            )
                        }
                        LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            items(modal.entries, key = { it.file.path }) { e ->
                                val ratio = (e.bytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                val pct = (ratio * 100f).roundToInt()
                                GlassSurface(
                                    Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    onClick = {
                                        if (e.file.isDirectory) {
                                            ops.jumpTo(e.file)
                                            ops.analyzeSizes(e.file)
                                        }
                                    },
                                ) {
                                    Box(Modifier.fillMaxWidth()) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth(ratio.coerceAtLeast(0.02f))
                                                .matchParentSize()
                                                .background(t.accent.copy(alpha = 0.14f)),
                                        )
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                if (e.file.isDirectory) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.InsertDriveFile,
                                                contentDescription = null,
                                                tint = t.accent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Column(Modifier.weight(1f)) {
                                                Text(e.file.name, color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                val sub = if (e.file.isDirectory) "${e.files} file · ${e.folders} folder · $pct%" else "$pct%"
                                                Text(sub, color = t.palette.muted, fontSize = 10.sp)
                                            }
                                            Text(Formatter.formatShortFileSize(ctx, e.bytes), color = t.palette.text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) { Text("Tutup", color = t.accent, fontWeight = FontWeight.Bold) }
                        }
                    }

                    is ActiveModal.JunkResults -> {
                        val checked = remember(modal.entries) { mutableStateListOf(*BooleanArray(modal.entries.size).toTypedArray()) }
                        ModalTitle("${modal.entries.size} temuan sampah/duplikat")
                        LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            itemsIndexed(modal.entries) { idx, e ->
                                val rel = e.file.path.removePrefix(modal.root.path + "/")
                                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = checked[idx], onCheckedChange = { checked[idx] = it })
                                    Column(Modifier.weight(1f)) {
                                        Text(rel, color = t.palette.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            e.reason + if (e.file.isFile) " · ${Formatter.formatShortFileSize(ctx, e.file.length())}" else "",
                                            color = t.palette.muted, fontSize = 11.sp,
                                        )
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { ops.moveToTrash(modal.entries.map { it.file }) }) {
                                Text("Bersihkan Semua", color = t.accent, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = {
                                val pick = modal.entries.filterIndexed { i, _ -> checked[i] }.map { it.file }
                                if (pick.isNotEmpty()) ops.promptDelete(ui.activePane, pick)
                            }) { Text("Hapus Dipilih", color = Color(0xFFEF4444)) }
                        }
                    }

                    is ActiveModal.PlacesDialog -> {
                        ModalTitle("Penyimpanan & Bookmark")
                        LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(modal.volumes) { v ->
                                ModalRow(Icons.Rounded.Storage, if (v == "/") "Akar Sistem (/)" else v) { ops.jumpTo(File(v)) }
                            }
                            items(modal.bookmarks) { b ->
                                GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), onClick = { ops.jumpTo(File(b)) }) {
                                    Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Bookmarks, contentDescription = null, tint = t.accent, modifier = Modifier.size(18.dp))
                                        Text(b, color = t.palette.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                                        IconButton(onClick = { ops.removeBookmark(b) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus bookmark", tint = t.palette.muted, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is ActiveModal.DeleteDialog -> {
                        ModalTitle("Hapus ${modal.files.size} item")
                        Text(
                            if (modal.inBin) "Hapus permanen item ini?" else "Pindahkan ke tempat sampah atau hapus permanen?",
                            color = t.palette.muted, fontSize = 13.sp,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) { Text("Batal", color = t.palette.muted) }
                            TextButton(onClick = { ops.erasePermanent(modal.files) }) { Text("Permanen", color = Color(0xFFEF4444)) }
                            if (!modal.inBin) {
                                TextButton(onClick = { ops.moveToTrash(modal.files) }) {
                                    Text("Ke Sampah", color = t.accent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    is ActiveModal.ConfirmDialog -> {
                        ModalTitle(modal.title)
                        Text(modal.message, color = t.palette.muted, fontSize = 13.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) { Text("Batal", color = t.palette.muted) }
                            TextButton(onClick = { ops.dismissModal(); modal.onConfirm() }) {
                                Text(modal.confirmLabel, color = t.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModalTitle(text: String) {
    Text(text, color = Nx.tokens.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun ModalRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val t = Nx.tokens
    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), onClick = onClick) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = t.accent, modifier = Modifier.size(20.dp))
            Text(label, color = t.palette.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
