package com.nexfm

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.NxThemeStore
import java.io.File

/**
 * Dialog "Buka dengan..." bergaya modern Material Design 3 + Glass UI (mengikuti NexoraTokens).
 * Header: Judul "Buka dengan..." (kiri) + ikon Cari & Bantuan (kanan).
 * Isi: Grid 3 kolom terkelompok (Umum & Media, Reverse Engineering & APK, Saran Sistem).
 * Footer: Tombol JENIS (dropdown filter kategori dengan checkbox di kanan) + tombol TUTUP.
 */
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
    val ext = remember(file) { file.extension.lowercase() }
    val advanced = store.openWithAdvancedActions

    var pinnedIds by remember { mutableStateOf(OpenWithPrefs.getPinned(ctx)) }
    var hiddenIds by remember { mutableStateOf(OpenWithPrefs.getHidden(ctx)) }
    var customOrder by remember { mutableStateOf(OpenWithPrefs.getOrder(ctx)) }
    var defaultToolId by remember(ext) { mutableStateOf(OpenWithPrefs.getDefaultForExt(ctx, ext)) }

    var selectedCategory by remember { mutableStateOf(OpenWithCategory.ALL) }
    var showFilterMenu by remember { mutableStateOf(false) }
    var searchVisible by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showHelpDialog by remember { mutableStateOf(false) }
    var menuForToolId by remember { mutableStateOf<String?>(null) }
    var infoTool by remember { mutableStateOf<OpenWithTool?>(null) }

    val baseTools = remember(file, paneIdx) {
        buildOpenWithTools(ctx, file, paneIdx, ops, onDismiss)
    }

    val filteredTools = remember(baseTools, customOrder, pinnedIds, hiddenIds, selectedCategory, query, advanced) {
        val rankMap = customOrder.withIndex().associate { it.value to it.index }
        val baseIdx = baseTools.withIndex().associate { it.value.id to it.index }
        baseTools
            .filter { !advanced || it.id !in hiddenIds }
            .filter { selectedCategory == OpenWithCategory.ALL || selectedCategory in it.categories }
            .filter {
                query.isBlank() ||
                    it.title.contains(query, ignoreCase = true) ||
                    it.description.contains(query, ignoreCase = true) ||
                    it.supportedFormats.contains(query, ignoreCase = true)
            }
            .sortedWith(
                compareBy<OpenWithTool> { it.group.ordinal }
                    .thenByDescending { advanced && it.id in pinnedIds }
                    .thenBy { rankMap[it.id] ?: (1000 + (baseIdx[it.id] ?: 0)) },
            )
    }

    val groupedTools = remember(filteredTools) {
        OpenWithGroup.entries.mapNotNull { group ->
            val items = filteredTools.filter { it.group == group }
            if (items.isEmpty()) null else group to items
        }
    }

    fun moveTool(toolId: String, delta: Int) {
        val tool = filteredTools.firstOrNull { it.id == toolId } ?: return
        val groupIds = filteredTools.filter { it.group == tool.group }.map { it.id }.toMutableList()
        val idx = groupIds.indexOf(toolId)
        val next = (idx + delta).coerceIn(0, groupIds.lastIndex)
        if (idx >= 0 && next != idx) {
            val moved = groupIds.removeAt(idx)
            groupIds.add(next, moved)
            val others = baseTools.map { it.id }.filter { it !in groupIds }
            val merged = groupIds + others
            customOrder = merged
            OpenWithPrefs.saveOrder(ctx, merged)
        }
    }

    // Dialog Info Tool (deskripsi & format)
    infoTool?.let { tool ->
        AlertDialog(
            onDismissRequest = { infoTool = null },
            containerColor = t.palette.surface.copy(alpha = store.dialogBgOpacity),
            shape = RoundedCornerShape(store.dialogCornerRadius.dp),
            title = {
                Text(tool.title, color = t.palette.text, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tool.group.title,
                        color = t.accent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = tool.description,
                        color = t.palette.text,
                        fontSize = 12.5.sp,
                    )
                    Text(
                        text = "Format didukung:",
                        color = t.palette.muted,
                        fontSize = 11.5.sp,
                    )
                    Text(
                        text = tool.supportedFormats,
                        color = t.palette.text,
                        fontSize = 12.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { infoTool = null }) {
                    Text("OKE", color = t.accent, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    // Dialog Bantuan (?)
    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = t.palette.surface.copy(alpha = store.dialogBgOpacity),
            shape = RoundedCornerShape(store.dialogCornerRadius.dp),
            title = {
                Text("Bantuan — Buka dengan…", color = t.palette.text, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "• Ketuk sekali pada ikon untuk langsung membuka file.",
                        color = t.palette.text,
                        fontSize = 12.5.sp,
                    )
                    Text(
                        text = "• Tekan lama ikon untuk \"Selalu buka dengan\", buka di tab baru, deskripsi fitur, sematkan (Pin), geser, atau sembunyikan.",
                        color = t.palette.text,
                        fontSize = 12.5.sp,
                    )
                    Text(
                        text = "• Tekan tombol JENIS di kiri bawah untuk memfilter kategori (Semua, Built-in, Saran sistem, Teks, Gambar, Video, Audio).",
                        color = t.palette.text,
                        fontSize = 12.5.sp,
                    )
                    if (advanced && hiddenIds.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                OpenWithPrefs.unhideAll(ctx)
                                hiddenIds = emptySet()
                                ops.toast("Semua tool tersembunyi ditampilkan kembali")
                            },
                        ) {
                            Text("Tampilkan ${hiddenIds.size} tool tersembunyi", color = t.accent, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (advanced) {
                        TextButton(
                            onClick = {
                                OpenWithPrefs.resetAll(ctx)
                                pinnedIds = emptySet()
                                hiddenIds = emptySet()
                                customOrder = emptyList()
                                defaultToolId = null
                                ops.toast("Urutan & default Buka dengan… direset")
                            },
                        ) {
                            Text("Reset urutan & default ekstensi", color = t.palette.muted)
                        }
                    }
                    TextButton(
                        onClick = {
                            showHelpDialog = false
                            onDismiss()
                            ops.onOpenEditor?.invoke(file)
                        },
                    ) {
                        Text("Buka paksa sebagai Teks", color = t.accent, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text("MENGERTI", color = t.accent, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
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
                    .widthIn(max = 460.dp)
                    .padding(horizontal = 16.dp, vertical = 20.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .testTag("openwith_dialog_surface"),
                shape = RoundedCornerShape(store.dialogCornerRadius.dp),
                color = t.palette.surface.copy(alpha = store.dialogBgOpacity),
                border = if (store.dialogFineBorder) BorderStroke(1.dp, t.palette.text.copy(alpha = 0.14f)) else null,
                tonalElevation = 6.dp,
            ) {
                Column(modifier = Modifier.padding(top = 12.dp, start = 16.dp, end = 16.dp, bottom = 8.dp)) {
                    // ---- 1. Header: Judul di kiri, ikon Search & Bantuan (?) di kanan ----
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Buka dengan…",
                                color = t.palette.text,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                            )
                            Text(
                                text = if (ext.isNotEmpty()) "${file.name} (.$ext)" else file.name,
                                color = t.palette.muted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = {
                                searchVisible = !searchVisible
                                if (!searchVisible) query = ""
                            },
                            modifier = Modifier.testTag("openwith_search_toggle"),
                        ) {
                            Icon(
                                imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = if (searchVisible) "Tutup pencarian" else "Cari alat",
                                tint = if (searchVisible) t.accent else t.palette.text,
                            )
                        }
                        IconButton(
                            onClick = { showHelpDialog = true },
                            modifier = Modifier.testTag("openwith_help_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = "Bantuan",
                                tint = t.palette.muted,
                            )
                        }
                    }

                    // Input Pencarian (ditampilkan saat ikon Cari ditekan)
                    AnimatedVisibility(
                        visible = searchVisible,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = {
                                Text("Cari alat, kategori, atau format…", color = t.palette.muted, fontSize = 12.5.sp)
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = t.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Bersihkan pencarian",
                                            tint = t.palette.muted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = t.palette.text,
                                unfocusedTextColor = t.palette.text,
                                focusedBorderColor = t.accent,
                                unfocusedBorderColor = t.palette.text.copy(alpha = 0.22f),
                                cursorColor = t.accent,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .testTag("openwith_search_input"),
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = t.palette.text.copy(alpha = 0.10f))

                    // ---- 2. Grid 3 kolom terkelompok ----
                    if (groupedTools.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 180.dp)
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = "Tidak ada alat yang cocok.",
                                color = t.palette.muted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                onClick = {
                                    onDismiss()
                                    ops.onOpenEditor?.invoke(file)
                                },
                                modifier = Modifier.testTag("openwith_empty_as_text_btn"),
                            ) {
                                Text("Buka sebagai Teks", color = t.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 180.dp, max = 380.dp),
                            contentPadding = PaddingValues(top = 10.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            groupedTools.forEach { (group, groupItems) ->
                                item(
                                    key = "header_${group.name}",
                                    span = { GridItemSpan(3) },
                                ) {
                                    Text(
                                        text = group.title,
                                        color = t.accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.4.sp,
                                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp, start = 4.dp),
                                    )
                                }
                                items(groupItems, key = { it.id }) { tool ->
                                    val isPinned = tool.id in pinnedIds
                                    val isDefault = ext.isNotEmpty() && defaultToolId == tool.id
                                    OpenWithGridItem(
                                        tool = tool,
                                        file = file,
                                        ext = ext,
                                        advanced = advanced,
                                        isPinned = isPinned,
                                        isDefault = isDefault,
                                        menuExpanded = menuForToolId == tool.id,
                                        onOpenMenu = { menuForToolId = tool.id },
                                        onDismissMenu = { menuForToolId = null },
                                        onToggleDefault = {
                                            val next = if (isDefault) null else tool.id
                                            OpenWithPrefs.setDefaultForExt(ctx, ext, next)
                                            defaultToolId = next
                                            ops.toast(
                                                if (next != null) {
                                                    "${tool.title} jadi default untuk .$ext"
                                                } else {
                                                    "Default .$ext dihapus"
                                                },
                                            )
                                        },
                                        onTogglePin = { pinnedIds = OpenWithPrefs.togglePinned(ctx, tool.id) },
                                        onMoveLeft = { moveTool(tool.id, -1) },
                                        onMoveRight = { moveTool(tool.id, +1) },
                                        onHide = { hiddenIds = OpenWithPrefs.hideTool(ctx, tool.id) },
                                        onShowInfo = { infoTool = tool },
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = t.palette.text.copy(alpha = 0.10f))

                    // ---- 3. Footer: Tombol JENIS di kiri & TUTUP di kanan ----
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box {
                            TextButton(
                                onClick = { showFilterMenu = true },
                                modifier = Modifier.testTag("openwith_type_filter_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FilterList,
                                    contentDescription = "Filter jenis",
                                    tint = t.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (selectedCategory == OpenWithCategory.ALL) {
                                        "JENIS"
                                    } else {
                                        "JENIS: ${selectedCategory.label.uppercase()}"
                                    },
                                    color = t.accent,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDropDown,
                                    contentDescription = null,
                                    tint = t.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            OpenWithFilterMenu(
                                expanded = showFilterMenu,
                                selectedCategory = selectedCategory,
                                onSelectCategory = { selectedCategory = it },
                                onDismiss = { showFilterMenu = false },
                            )
                        }

                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("open_with_close_button"),
                        ) {
                            Text(
                                text = "TUTUP",
                                color = t.accent,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
