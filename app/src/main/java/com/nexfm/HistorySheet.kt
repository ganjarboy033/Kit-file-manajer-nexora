package com.nexfm

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.NxCompact
import java.io.File
import kotlin.math.roundToInt

private const val TAB_HISTORY = "history"
private const val TAB_BOOKMARKS = "bookmarks"

@Composable
fun DraggableHistoryBookmarkSheet(
    visible: Boolean,
    ui: OpsUi,
    ops: Ops,
    onDismiss: () -> Unit,
) {
    val t = Nx.tokens
    val dt = NxCompact.tokens.dialog
    val mt = NxCompact.tokens.menu
    val density = LocalDensity.current
    var activeTabId by remember { mutableStateOf(TAB_HISTORY) }
    var showMenu by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showHeightSlider by remember { mutableStateOf(false) }
    var showAddGroupDialog by remember { mutableStateOf(false) }
    var previewHeightDp by remember(ui.historySheetHeightDp) { mutableFloatStateOf(ui.historySheetHeightDp.toFloat()) }
    val searchFocusRequester = remember { FocusRequester() }

    val activeGroup = remember(activeTabId, ui.bookmarkGroups) {
        ui.bookmarkGroups.firstOrNull { it.id == activeTabId }
    }

    LaunchedEffect(ui.bookmarkGroups, activeTabId) {
        if (activeTabId != TAB_HISTORY && activeTabId != TAB_BOOKMARKS && activeGroup == null) {
            activeTabId = TAB_BOOKMARKS
        }
    }

    LaunchedEffect(visible) {
        if (!visible) {
            showMenu = false
            showHeightSlider = false
            showAddGroupDialog = false
        }
    }

    LaunchedEffect(showSearch) {
        if (showSearch) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    if (visible && (showHeightSlider || showAddGroupDialog)) {
        BackHandler {
            if (showAddGroupDialog) showAddGroupDialog = false
            else if (showHeightSlider) showHeightSlider = false
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxSheetDp = (maxHeight.value - 28f).coerceAtLeast(200f)
        val minSheetDp = minOf(220f, maxSheetDp)
        val effectiveHeight = previewHeightDp.coerceIn(minSheetDp, maxSheetDp).dp

        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (showHeightSlider) 0.18f else 0.42f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = dt.sheetMarginH, vertical = dt.sheetMarginV)
                    .height(effectiveHeight),
                shape = RoundedCornerShape(dt.corner),
                strong = true,
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(start = dt.sheetPadH, end = dt.sheetPadH, top = dt.sheetPadTop, bottom = dt.sheetPadBottom),
                    verticalArrangement = Arrangement.spacedBy(dt.spacing),
                ) {
                    // Drag handle: geser vertikal ke atas/bawah untuk mengubah tinggi panel secara langsung
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(if (dt.compact) 14.dp else 18.dp)
                            .draggable(
                                orientation = Orientation.Vertical,
                                state = rememberDraggableState { deltaPx ->
                                    val deltaDp = with(density) { deltaPx.toDp().value }
                                    previewHeightDp = (previewHeightDp - deltaDp).coerceIn(minSheetDp, maxSheetDp)
                                },
                                onDragStopped = {
                                    ops.setHistorySheetHeightDp(previewHeightDp.roundToInt())
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .width(dt.sheetHandleW)
                                .height(dt.sheetHandleH)
                                .clip(CircleShape)
                                .background(t.palette.muted.copy(alpha = 0.5f)),
                        )
                    }

                    // Header stabil: Tab strip horizontal (Sejarah, Bookmark, grup kustom) + Cari + Menu (⋮) + Tutup
                    Row(
                        Modifier.fillMaxWidth().height(dt.sheetHeaderHeight),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(t.palette.variant.copy(alpha = 0.45f))
                                .padding(3.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            LazyRow(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                contentPadding = PaddingValues(horizontal = 2.dp),
                            ) {
                                item(key = TAB_HISTORY) {
                                    SheetTabPill(
                                        label = "Sejarah",
                                        icon = Icons.Rounded.History,
                                        selected = activeTabId == TAB_HISTORY,
                                        onClick = { activeTabId = TAB_HISTORY },
                                    )
                                }
                                item(key = TAB_BOOKMARKS) {
                                    SheetTabPill(
                                        label = "Bookmark",
                                        icon = Icons.Rounded.Bookmarks,
                                        selected = activeTabId == TAB_BOOKMARKS,
                                        onClick = { activeTabId = TAB_BOOKMARKS },
                                    )
                                }
                                items(ui.bookmarkGroups, key = { it.id }) { grp ->
                                    SheetTabPill(
                                        label = grp.name,
                                        icon = Icons.Rounded.Label,
                                        selected = activeTabId == grp.id,
                                        onClick = { activeTabId = grp.id },
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                if (showSearch) {
                                    showSearch = false
                                    searchQuery = ""
                                } else {
                                    showSearch = true
                                }
                            },
                            modifier = Modifier.testTag("history_sheet_search_toggle"),
                        ) {
                            Icon(
                                if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = if (showSearch) "Tutup pencarian" else "Cari sejarah atau bookmark",
                                tint = if (showSearch || searchQuery.isNotEmpty()) t.accent else t.palette.text,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier.testTag("history_sheet_menu"),
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi sheet", tint = t.palette.text, modifier = Modifier.size(20.dp))
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (activeGroup != null) "Bookmark ke \"${activeGroup.name}\""
                                            else "Bookmark folder aktif",
                                            fontSize = mt.dropdownTextSp,
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, null, modifier = Modifier.size(mt.dropdownIconSize)) },
                                    contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                                    onClick = {
                                        showMenu = false
                                        ops.bookmarkHere(activeGroup?.id)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Tambahkan grup", fontSize = mt.dropdownTextSp) },
                                    leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null, modifier = Modifier.size(mt.dropdownIconSize)) },
                                    contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                                    onClick = {
                                        showMenu = false
                                        showAddGroupDialog = true
                                    },
                                    modifier = Modifier.testTag("history_sheet_add_group"),
                                )
                                DropdownMenuItem(
                                    text = { Text("Sesuaikan ketinggian", fontSize = mt.dropdownTextSp) },
                                    leadingIcon = { Icon(Icons.Rounded.Height, null, modifier = Modifier.size(mt.dropdownIconSize)) },
                                    contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                                    onClick = {
                                        showMenu = false
                                        showHeightSlider = !showHeightSlider
                                    },
                                    modifier = Modifier.testTag("history_sheet_adjust_height"),
                                )
                                if (activeTabId == TAB_HISTORY) {
                                    DropdownMenuItem(
                                        text = { Text("Bersihkan sejarah", fontSize = mt.dropdownTextSp) },
                                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(mt.dropdownIconSize)) },
                                        contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                                        onClick = {
                                            showMenu = false
                                            ops.clearHistory()
                                        },
                                    )
                                }
                                if (activeGroup != null) {
                                    DropdownMenuItem(
                                        text = { Text("Hapus grup \"${activeGroup.name}\"", color = Color(0xFFEF4444), fontSize = mt.dropdownTextSp) },
                                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = Color(0xFFEF4444), modifier = Modifier.size(mt.dropdownIconSize)) },
                                        contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                                        onClick = {
                                            showMenu = false
                                            ops.deleteBookmarkGroup(activeGroup.id)
                                            activeTabId = TAB_BOOKMARKS
                                        },
                                    )
                                }
                            }
                        }

                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("history_sheet_close")) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Tutup panel sejarah", tint = t.palette.text, modifier = Modifier.size(if (dt.compact) 18.dp else 22.dp))
                        }
                    }

                    // Kolom pencarian instan (tidak mengubah tinggi luar sheet)
                    AnimatedVisibility(
                        visible = showSearch,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        val hint = when {
                            activeTabId == TAB_HISTORY -> "Cari di sejarah folder & arsip..."
                            activeGroup != null -> "Cari di grup \"${activeGroup.name}\"..."
                            else -> "Cari di bookmark..."
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(t.palette.variant.copy(alpha = 0.45f))
                                .padding(start = 14.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = t.accent, modifier = Modifier.size(16.dp))
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (searchQuery.isEmpty()) {
                                    Text(hint, color = t.palette.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = t.palette.text, fontSize = 12.sp),
                                    cursorBrush = SolidColor(t.accent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(searchFocusRequester)
                                        .testTag("history_sheet_search_input"),
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.testTag("history_sheet_search_clear"),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Hapus kata pencarian", tint = t.palette.muted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Kontrol penyesuaian ketinggian panel (live resize)
                    AnimatedVisibility(
                        visible = showHeightSlider,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        GlassSurface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            strong = true,
                        ) {
                            Column(
                                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        "Tinggi panel: ${previewHeightDp.roundToInt()} dp",
                                        color = t.palette.text,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        TextButton(
                                            onClick = {
                                                val def = 380f.coerceIn(minSheetDp, maxSheetDp)
                                                previewHeightDp = def
                                                ops.setHistorySheetHeightDp(def.roundToInt())
                                            },
                                        ) {
                                            Text("Default", color = t.palette.muted, fontSize = 11.sp)
                                        }
                                        TextButton(
                                            onClick = {
                                                ops.setHistorySheetHeightDp(previewHeightDp.roundToInt())
                                                showHeightSlider = false
                                            },
                                        ) {
                                            Text("Selesai", color = t.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Slider(
                                    value = previewHeightDp.coerceIn(minSheetDp, maxSheetDp),
                                    onValueChange = { previewHeightDp = it },
                                    onValueChangeFinished = {
                                        ops.setHistorySheetHeightDp(previewHeightDp.roundToInt())
                                    },
                                    valueRange = minSheetDp..maxSheetDp,
                                    modifier = Modifier.fillMaxWidth().testTag("history_sheet_height_slider"),
                                )
                            }
                        }
                    }

                    // Isi tab dengan weight(1f) agar header dan batas panel tidak bergeser
                    val q = searchQuery.trim()
                    if (activeTabId == TAB_HISTORY) {
                        val filteredHistory = remember(ui.history, q) {
                            if (q.isEmpty()) ui.history
                            else ui.history.filter {
                                it.title.contains(q, ignoreCase = true) ||
                                    it.path.contains(q, ignoreCase = true) ||
                                    it.query.contains(q, ignoreCase = true)
                            }
                        }
                        if (filteredHistory.isEmpty()) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text(
                                    if (q.isEmpty()) "Belum ada sejarah folder, arsip, atau pencarian"
                                    else "Tidak ada hasil sejarah untuk \"$q\"",
                                    color = t.palette.muted,
                                    fontSize = 12.sp,
                                )
                            }
                        } else {
                            LazyColumn(
                                Modifier.weight(1f).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(dt.listSpacing),
                            ) {
                                items(filteredHistory) { entry ->
                                    val ic = when (entry.kind) {
                                        HistoryKind.FOLDER -> Icons.Rounded.Folder
                                        HistoryKind.ARCHIVE -> Icons.Rounded.FolderZip
                                        HistoryKind.SEARCH -> Icons.Rounded.Search
                                    }
                                    GlassSurface(
                                        Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(dt.cardCorner),
                                        onClick = {
                                            onDismiss()
                                            ops.openHistoryEntry(entry)
                                        },
                                    ) {
                                        Row(
                                            Modifier.padding(horizontal = dt.cardPadH, vertical = dt.cardPadV),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(if (dt.compact) 7.dp else 10.dp),
                                        ) {
                                            Icon(ic, contentDescription = null, tint = t.accent, modifier = Modifier.size(if (dt.compact) 15.dp else 18.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(entry.title, color = t.palette.text, fontWeight = FontWeight.SemiBold, fontSize = dt.bodySp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(entry.path, color = t.palette.muted, fontSize = dt.subtitleSp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        val rawPaths = if (activeGroup != null) activeGroup.paths else ui.bookmarks
                        val filteredPaths = remember(rawPaths, q) {
                            if (q.isEmpty()) rawPaths
                            else rawPaths.filter { path ->
                                val name = File(path).name.ifEmpty { path }
                                name.contains(q, ignoreCase = true) || path.contains(q, ignoreCase = true)
                            }
                        }
                        if (filteredPaths.isEmpty()) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text(
                                    when {
                                        q.isNotEmpty() -> "Tidak ada bookmark cocok dengan \"$q\""
                                        activeGroup != null -> "Grup \"${activeGroup.name}\" masih kosong. Tekan titik tiga untuk menambah folder aktif."
                                        else -> "Belum ada bookmark. Tekan titik tiga untuk menambah folder aktif."
                                    },
                                    color = t.palette.muted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        } else {
                            LazyColumn(
                                Modifier.weight(1f).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(dt.listSpacing),
                            ) {
                                items(filteredPaths, key = { "${activeTabId}::$it" }) { path ->
                                    val name = File(path).name.ifEmpty { path }
                                    var rowMenu by remember { mutableStateOf(false) }
                                    GlassSurface(
                                        Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(dt.cardCorner),
                                        onClick = {
                                            onDismiss()
                                            val target = File(path)
                                            if (target.isDirectory) ops.jumpTo(target)
                                            else ops.openFile(target)
                                        },
                                    ) {
                                        Row(
                                            Modifier.padding(start = dt.cardPadH, end = 2.dp, top = if (dt.compact) 2.dp else 4.dp, bottom = if (dt.compact) 2.dp else 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                if (activeGroup != null) Icons.Rounded.Label else Icons.Rounded.Bookmarks,
                                                contentDescription = null,
                                                tint = t.accent,
                                                modifier = Modifier.size(if (dt.compact) 15.dp else 18.dp),
                                            )
                                            Column(Modifier.weight(1f).padding(horizontal = if (dt.compact) 7.dp else 10.dp)) {
                                                Text(name, color = t.palette.text, fontWeight = FontWeight.SemiBold, fontSize = dt.bodySp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(path, color = t.palette.muted, fontSize = dt.subtitleSp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (ui.bookmarkGroups.isNotEmpty()) {
                                                Box {
                                                    IconButton(onClick = { rowMenu = true }) {
                                                        Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi bookmark", tint = t.palette.muted, modifier = Modifier.size(mt.dropdownIconSize))
                                                    }
                                                    DropdownMenu(expanded = rowMenu, onDismissRequest = { rowMenu = false }) {
                                                        if (activeGroup != null) {
                                                            DropdownMenuItem(
                                                                text = { Text("Salin ke Bookmark", fontSize = mt.dropdownTextSp) },
                                                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, null, modifier = Modifier.size(mt.dropdownIconSize)) },
                                                                contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                                                                onClick = {
                                                                    rowMenu = false
                                                                    ops.copyBookmarkToGroup(path, null)
                                                                },
                                                            )
                                                        }
                                                        ui.bookmarkGroups.filter { it.id != activeGroup?.id }.forEach { targetGrp ->
                                                            DropdownMenuItem(
                                                                text = { Text("Salin ke \"${targetGrp.name}\"", fontSize = mt.dropdownTextSp) },
                                                                leadingIcon = { Icon(Icons.Rounded.Label, null, modifier = Modifier.size(mt.dropdownIconSize)) },
                                                                contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                                                                onClick = {
                                                                    rowMenu = false
                                                                    ops.copyBookmarkToGroup(path, targetGrp.id)
                                                                },
                                                            )
                                                        }
                                                        DropdownMenuItem(
                                                            text = { Text("Hapus", color = Color(0xFFEF4444), fontSize = mt.dropdownTextSp) },
                                                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = Color(0xFFEF4444), modifier = Modifier.size(mt.dropdownIconSize)) },
                                                            contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                                                            onClick = {
                                                                rowMenu = false
                                                                if (activeGroup != null) ops.removeBookmarkFromGroup(activeGroup.id, path)
                                                                else ops.removeBookmark(path)
                                                            },
                                                        )
                                                    }
                                                }
                                            } else {
                                                IconButton(
                                                    onClick = {
                                                        if (activeGroup != null) ops.removeBookmarkFromGroup(activeGroup.id, path)
                                                        else ops.removeBookmark(path)
                                                    },
                                                ) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus bookmark", tint = t.palette.muted, modifier = Modifier.size(mt.dropdownIconSize))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddGroupDialog) {
        var groupName by remember { mutableStateOf("") }
        Dialog(onDismissRequest = { showAddGroupDialog = false }) {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(dt.corner), strong = true) {
                Column(Modifier.padding(dt.pad), verticalArrangement = Arrangement.spacedBy(dt.spacing)) {
                    Text("Tambahkan Grup Bookmark", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = dt.titleSp)
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        singleLine = true,
                        label = { Text("Nama grup", fontSize = dt.bodySp) },
                        placeholder = { Text("Contoh: g, Proyek, Media", fontSize = dt.bodySp) },
                        modifier = Modifier.fillMaxWidth().testTag("bookmark_group_name_input"),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAddGroupDialog = false }) {
                            Text("Batal", color = t.palette.muted, fontSize = dt.bodySp)
                        }
                        TextButton(
                            onClick = {
                                val createdId = ops.addBookmarkGroup(groupName)
                                if (createdId != null) {
                                    activeTabId = createdId
                                    showAddGroupDialog = false
                                }
                            },
                            modifier = Modifier.testTag("bookmark_group_create_btn"),
                        ) {
                            Text("Buat", color = t.accent, fontWeight = FontWeight.Bold, fontSize = dt.bodySp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetTabPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val t = Nx.tokens
    val dt = NxCompact.tokens.dialog
    Row(
        Modifier
            .height(dt.sheetTabHeight)
            .clip(CircleShape)
            .background(if (selected) t.accent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = dt.sheetTabPadH),
        horizontalArrangement = Arrangement.spacedBy(if (dt.compact) 3.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) t.onAccent else t.palette.text, modifier = Modifier.size(dt.sheetTabIcon))
        Text(
            label,
            color = if (selected) t.onAccent else t.palette.text,
            fontWeight = FontWeight.Bold,
            fontSize = dt.sheetTabSp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
