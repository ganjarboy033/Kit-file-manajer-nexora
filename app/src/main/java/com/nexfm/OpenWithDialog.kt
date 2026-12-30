package com.nexfm

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.NxThemeStore
import com.nexfm.ui.theme.skinIcon
import java.io.File
import java.util.Locale

enum class ToolCategory(val label: String) {
    ALL("Semua"),
    BUILT_IN("Built-in"),
    ARCHIVE("Arsip"),
    TEXT("Teks"),
    IMAGE("Gambar"),
    VIDEO("Video"),
    AUDIO("Audio"),
    SYSTEM_SUGGESTION("Sistem"),
}

data class OpenWithTool(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val iconBgColor: Color,
    val category: ToolCategory,
    val supportedFormats: String,
    val supportsNewTab: Boolean = false,
    val action: (File) -> Unit,
    val newTabAction: ((File) -> Unit)? = null,
)

fun isAnyArchiveFile(name: String): Boolean {
    val lower = name.lowercase(Locale.ROOT)
    val exts = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "iso", "apk", "jar", "001")
    return exts.any { lower.endsWith(".$it") }
}

fun displayArchiveExtension(name: String): String {
    val lower = name.lowercase(Locale.ROOT)
    for (ext in listOf("tar.gz", "tar.bz2", "tar.xz", "tgz", "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso", "apk", "jar")) {
        if (lower.endsWith(".$ext") || lower.endsWith(ext)) return ext.uppercase(Locale.ROOT)
    }
    return "FILE"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OpenWithDialog(
    file: File,
    paneIdx: Int,
    ops: Ops,
    store: NxThemeStore,
    onDismiss: () -> Unit,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val ext = remember(file) { file.extension.lowercase(Locale.ROOT) }
    val isArchiveLike = Ops.isAnyArchive(file.name) || Ops.isZip(file.name)
    val advanced = store.openWithAdvancedActions

    var pinnedIds by remember { mutableStateOf(OpenWithPrefs.getPinned(ctx)) }
    var hiddenIds by remember { mutableStateOf(OpenWithPrefs.getHidden(ctx)) }
    var customOrder by remember { mutableStateOf(OpenWithPrefs.getOrder(ctx)) }
    var defaultToolId by remember(ext) { mutableStateOf(OpenWithPrefs.getDefaultForExt(ctx, ext)) }
    var selectedCategory by remember { mutableStateOf(ToolCategory.ALL) }
    var query by remember { mutableStateOf("") }
    var menuForToolId by remember { mutableStateOf<String?>(null) }
    var infoTool by remember { mutableStateOf<OpenWithTool?>(null) }
    var showRestoreHidden by remember { mutableStateOf(false) }

    val baseTools = remember(file, paneIdx, isArchiveLike) {
        listOf(
            OpenWithTool(
                id = "editor",
                title = "Editor teks",
                icon = Icons.Rounded.EditNote,
                iconBgColor = Color(0xFF3B82F6),
                category = ToolCategory.TEXT,
                supportedFormats = "txt, md, json, xml, html, kt, java, js, py, sh, log, csv",
                supportsNewTab = true,
                action = { f -> onDismiss(); ops.onOpenEditor?.invoke(f) },
                newTabAction = { f -> onDismiss(); ops.onOpenEditor?.invoke(f) },
            ),
            OpenWithTool(
                id = "archive",
                title = "Penampil arsip",
                icon = Icons.Rounded.FolderZip,
                iconBgColor = Color(0xFFD97706),
                category = ToolCategory.ARCHIVE,
                supportedFormats = "zip, apk, jar, 7z, tar, tar.gz, tar.bz2, tar.xz, split .001",
                supportsNewTab = true,
                action = { f ->
                    onDismiss()
                    if (isArchiveLike) ops.openZip(paneIdx, f) else launchSystemChooser(ctx, f)
                },
                newTabAction = { f ->
                    onDismiss()
                    if (isArchiveLike) ops.openArchiveInNewTab(f) else launchSystemChooser(ctx, f)
                },
            ),
            OpenWithTool(
                id = "extract",
                title = "Ekstrak ke…",
                icon = Icons.Rounded.Unarchive,
                iconBgColor = Color(0xFFEA580C),
                category = ToolCategory.ARCHIVE,
                supportedFormats = "zip, 7z, tar, tar.gz, tar.bz2, tar.xz, split .001",
                action = { f -> onDismiss(); ops.promptExtractTo(paneIdx, f) },
            ),
            OpenWithTool(
                id = "image",
                title = "Penampil gambar",
                icon = Icons.Rounded.Image,
                iconBgColor = Color(0xFF10B981),
                category = ToolCategory.IMAGE,
                supportedFormats = "jpg, jpeg, png, webp, gif, bmp",
                action = { f -> onDismiss(); ops.onOpenViewer?.invoke(f) },
            ),
            OpenWithTool(
                id = "audio",
                title = "Pemutar musik",
                icon = Icons.Rounded.AudioFile,
                iconBgColor = Color(0xFFEC4899),
                category = ToolCategory.AUDIO,
                supportedFormats = "mp3, wav, ogg, m4a, flac, aac",
                action = { f -> onDismiss(); Audio.play(ctx, f) },
            ),
            OpenWithTool(
                id = "video",
                title = "Pemutar video",
                icon = Icons.Rounded.VideoFile,
                iconBgColor = Color(0xFF8B5CF6),
                category = ToolCategory.VIDEO,
                supportedFormats = "mp4, mkv, webm, avi, mov, 3gp",
                action = { f -> onDismiss(); ops.onOpenVideo?.invoke(f) },
            ),
            OpenWithTool(
                id = "pdf",
                title = "Penampil PDF",
                icon = Icons.Rounded.PictureAsPdf,
                iconBgColor = Color(0xFFDC2626),
                category = ToolCategory.TEXT,
                supportedFormats = "pdf",
                action = { f -> onDismiss(); ops.onOpenViewer?.invoke(f) },
            ),
            OpenWithTool(
                id = "axml",
                title = "AXML Viewer",
                icon = Icons.Rounded.Code,
                iconBgColor = Color(0xFF7C3AED),
                category = ToolCategory.TEXT,
                supportedFormats = "xml, axml (Android Binary XML)",
                action = { f -> onDismiss(); ops.openAxmlViewer(f) },
            ),
            OpenWithTool(
                id = "video_stabilizer",
                title = "Stabilisasi Video",
                icon = Icons.Rounded.VideoFile,
                iconBgColor = Color(0xFF059669),
                category = ToolCategory.VIDEO,
                supportedFormats = "mp4, mkv, webm, 3gp, mov",
                action = { f -> onDismiss(); ops.openVideoStabilizer(f) },
            ),
            OpenWithTool(
                id = "hex",
                title = "Reader / Hex",
                icon = Icons.Rounded.Code,
                iconBgColor = Color(0xFF475569),
                category = ToolCategory.TEXT,
                supportedFormats = "Semua format file (teks, hex, metadata)",
                supportsNewTab = true,
                action = { f -> onDismiss(); ops.openUniversalReader(f, 1) },
                newTabAction = { f -> onDismiss(); ops.openUniversalReader(f, 0) },
            ),
            OpenWithTool(
                id = "info",
                title = "Info properti",
                icon = Icons.Rounded.Info,
                iconBgColor = Color(0xFF0EA5E9),
                category = ToolCategory.BUILT_IN,
                supportedFormats = "Semua file & folder (termasuk hash MD5/SHA)",
                action = { f -> ops.computeProperties(paneIdx, listOf(f)) },
            ),
            OpenWithTool(
                id = "system",
                title = "Aplikasi sistem",
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                iconBgColor = Color(0xFF64748B),
                category = ToolCategory.SYSTEM_SUGGESTION,
                supportedFormats = "Buka lewat pilihan aplikasi Android",
                action = { f -> onDismiss(); launchSystemChooser(ctx, f) },
            ),
        )
    }

    val orderedTools = remember(baseTools, customOrder, pinnedIds, hiddenIds, selectedCategory, query, advanced) {
        val rankMap = customOrder.withIndex().associate { it.value to it.index }
        baseTools
            .filter { !advanced || it.id !in hiddenIds }
            .filter { selectedCategory == ToolCategory.ALL || it.category == selectedCategory }
            .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) || it.supportedFormats.contains(query, ignoreCase = true) }
            .sortedWith(
                compareByDescending<OpenWithTool> { advanced && it.id in pinnedIds }
                    .thenBy { rankMap[it.id] ?: (1000 + baseTools.indexOf(it)) },
            )
    }

    fun moveTool(toolId: String, delta: Int) {
        val fullOrder = orderedTools.map { it.id }.toMutableList()
        val idx = fullOrder.indexOf(toolId)
        val next = (idx + delta).coerceIn(0, fullOrder.lastIndex)
        if (idx >= 0 && next != idx) {
            val moved = fullOrder.removeAt(idx)
            fullOrder.add(next, moved)
            // Pertahankan tool tersembunyi di belakang agar urutan tidak hilang
            val extras = baseTools.map { it.id }.filter { it !in fullOrder }
            val merged = fullOrder + extras
            customOrder = merged
            OpenWithPrefs.saveOrder(ctx, merged)
        }
    }

    infoTool?.let { tool ->
        AlertDialog(
            onDismissRequest = { infoTool = null },
            containerColor = t.palette.surface.copy(alpha = store.dialogBgOpacity),
            shape = RoundedCornerShape(store.dialogCornerRadius.dp),
            title = { Text(tool.title, color = t.palette.text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Kategori: ${tool.category.label}", color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Format didukung:", color = t.palette.muted, fontSize = 12.sp)
                    Text(tool.supportedFormats, color = t.palette.text, fontSize = 12.5.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { infoTool = null }) { Text("OKE", color = t.accent, fontWeight = FontWeight.Bold) }
            },
        )
    }

    if (showRestoreHidden) {
        val hiddenList = baseTools.filter { it.id in hiddenIds }
        AlertDialog(
            onDismissRequest = { showRestoreHidden = false },
            containerColor = t.palette.surface.copy(alpha = store.dialogBgOpacity),
            shape = RoundedCornerShape(store.dialogCornerRadius.dp),
            title = { Text("Alat Tersembunyi (${hiddenList.size})", color = t.palette.text, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (hiddenList.isEmpty()) {
                        Text("Tidak ada tool yang disembunyikan.", color = t.palette.muted, fontSize = 12.5.sp)
                    } else {
                        hiddenList.forEach { h ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    hiddenIds = OpenWithPrefs.unhideTool(ctx, h.id)
                                }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(h.title, color = t.palette.text, fontSize = 13.sp)
                                Text("Tampilkan", color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (hiddenList.isNotEmpty()) {
                    TextButton(onClick = {
                        OpenWithPrefs.unhideAll(ctx)
                        hiddenIds = emptySet()
                        showRestoreHidden = false
                    }) { Text("Tampilkan Semua", color = t.accent, fontWeight = FontWeight.Bold) }
                }
                TextButton(onClick = { showRestoreHidden = false }) { Text("Tutup", color = t.palette.muted) }
            },
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(t.scrim.copy(alpha = store.dialogScrimOpacity))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .padding(18.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(store.dialogCornerRadius.dp),
                color = t.palette.surface.copy(alpha = store.dialogBgOpacity),
                border = if (store.dialogFineBorder) BorderStroke(1.dp, t.palette.text.copy(alpha = 0.14f)) else null,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Buka dengan…",
                                color = t.palette.text,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = if (ext.isNotEmpty()) "${file.name} (.${ext})" else file.name,
                                color = t.palette.muted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (advanced && hiddenIds.isNotEmpty()) {
                            IconButton(
                                onClick = { showRestoreHidden = true },
                                modifier = Modifier.testTag("openwith_restore_hidden_btn"),
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = "Tampilkan tool tersembunyi", tint = t.accent)
                            }
                        }
                        if (advanced) {
                            IconButton(
                                onClick = {
                                    OpenWithPrefs.resetAll(ctx)
                                    pinnedIds = emptySet()
                                    hiddenIds = emptySet()
                                    customOrder = emptyList()
                                    defaultToolId = null
                                    ops.toast("Urutan & default Buka dengan… direset")
                                },
                                modifier = Modifier.testTag("openwith_reset_btn"),
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset urutan & default", tint = t.palette.muted)
                            }
                        }
                    }

                    if (advanced) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Cari alat atau format…", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = t.palette.muted, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("openwith_search_input"),
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(ToolCategory.entries) { cat ->
                                val sel = selectedCategory == cat
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (sel) t.accent else t.palette.variant.copy(alpha = 0.45f))
                                        .clickable { selectedCategory = cat }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = cat.label,
                                        color = if (sel) t.onAccent else t.palette.text,
                                        fontSize = 11.sp,
                                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = t.palette.text.copy(alpha = 0.10f))
                    Spacer(Modifier.height(10.dp))

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 330.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(orderedTools, key = { it.id }) { tool ->
                            val isPinned = tool.id in pinnedIds
                            val isDefault = ext.isNotEmpty() && defaultToolId == tool.id
                            Box {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (isDefault) 1.5.dp else 0.dp,
                                            color = if (isDefault) t.accent else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .combinedClickable(
                                            onClick = { tool.action(file) },
                                            onLongClick = if (advanced) {
                                                { menuForToolId = tool.id }
                                            } else {
                                                null
                                            },
                                        )
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(tool.iconBgColor),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            skinIcon(
                                                name = "openwith_${tool.id}",
                                                fallback = tool.icon,
                                                contentDescription = tool.title,
                                                tint = Color.White,
                                                modifier = Modifier.size(24.dp),
                                            )
                                        }
                                        if (isPinned) {
                                            Icon(
                                                Icons.Rounded.PushPin,
                                                contentDescription = "Disematkan",
                                                tint = t.accent,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(14.dp)
                                                    .background(t.palette.surface, CircleShape)
                                                    .padding(1.dp),
                                            )
                                        }
                                        if (isDefault) {
                                            Icon(
                                                Icons.Rounded.Star,
                                                contentDescription = "Default",
                                                tint = t.accent,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .size(14.dp)
                                                    .background(t.palette.surface, CircleShape)
                                                    .padding(1.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = tool.title,
                                        color = t.palette.text,
                                        fontSize = 11.sp,
                                        fontWeight = if (isDefault) FontWeight.Bold else FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                DropdownMenu(
                                    expanded = menuForToolId == tool.id,
                                    onDismissRequest = { menuForToolId = null },
                                ) {
                                    if (ext.isNotEmpty()) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (isDefault) "Hapus default untuk .$ext" else "Selalu buka .$ext dengan ini",
                                                )
                                            },
                                            onClick = {
                                                menuForToolId = null
                                                val next = if (isDefault) null else tool.id
                                                OpenWithPrefs.setDefaultForExt(ctx, ext, next)
                                                defaultToolId = next
                                                ops.toast(if (next != null) "${tool.title} jadi default untuk .$ext" else "Default .$ext dihapus")
                                            },
                                        )
                                    }
                                    if (tool.supportsNewTab && tool.newTabAction != null) {
                                        DropdownMenuItem(
                                            text = { Text("Buka di tab baru") },
                                            onClick = {
                                                menuForToolId = null
                                                tool.newTabAction.invoke(file)
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(if (isPinned) "Lepas sematan (Pin)" else "Sematkan ke atas (Pin)") },
                                        onClick = {
                                            menuForToolId = null
                                            pinnedIds = OpenWithPrefs.togglePinned(ctx, tool.id)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Geser ke kiri") },
                                        onClick = {
                                            menuForToolId = null
                                            moveTool(tool.id, -1)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Geser ke kanan") },
                                        onClick = {
                                            menuForToolId = null
                                            moveTool(tool.id, +1)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Sembunyikan tool ini") },
                                        onClick = {
                                            menuForToolId = null
                                            hiddenIds = OpenWithPrefs.hideTool(ctx, tool.id)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Info tool") },
                                        onClick = {
                                            menuForToolId = null
                                            infoTool = tool
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (advanced) {
                        Text(
                            text = "Tips: tekan lama ikon untuk Default, Pin, Geser, Sembunyikan, atau Info.",
                            color = t.palette.muted,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss) {
                            Text("TUTUP", color = t.accent, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

private fun launchSystemChooser(context: Context, file: File) {
    val uri = Prov.uri(file)
    val mime = Prov.mime(file.name)
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { context.startActivity(Intent.createChooser(intent, "Buka dengan…").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
}
