package com.nexfm

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.theme.Nx
import java.io.File

@Composable
fun DraggableHistoryBookmarkSheet(
    visible: Boolean,
    ui: OpsUi,
    ops: Ops,
    onDismiss: () -> Unit,
) {
    val t = Nx.tokens
    var tab by remember { mutableIntStateOf(0) } // 0 = Sejarah, 1 = Bookmark
    var showMenu by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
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
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .heightIn(min = 280.dp, max = 480.dp),
                shape = RoundedCornerShape(24.dp),
                strong = true,
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Drag indicator handle
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .width(40.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(t.palette.muted.copy(alpha = 0.45f)),
                        )
                    }

                    // Header: 2 Tabs (Sejarah / Bookmark) + Menu Titik Tiga + Panah Bawah Tutup
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(t.palette.variant.copy(alpha = 0.45f))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf("Sejarah" to Icons.Rounded.History, "Bookmark" to Icons.Rounded.Bookmarks).forEachIndexed { idx, (lbl, ic) ->
                                val selected = tab == idx
                                Row(
                                    Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(if (selected) t.accent else Color.Transparent)
                                        .clickable { tab = idx }
                                        .padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(ic, contentDescription = null, tint = if (selected) t.onAccent else t.palette.text, modifier = Modifier.size(16.dp))
                                    Text(
                                        " $lbl",
                                        color = if (selected) t.onAccent else t.palette.text,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }

                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi sheet", tint = t.palette.text)
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Bookmark folder aktif") },
                                    leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, null) },
                                    onClick = {
                                        showMenu = false
                                        ops.bookmarkHere()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Bersihkan sejarah") },
                                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) },
                                    onClick = {
                                        showMenu = false
                                        ops.clearHistory()
                                    },
                                )
                            }
                        }

                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Tutup panel sejarah", tint = t.palette.text)
                        }
                    }

                    if (tab == 0) {
                        if (ui.history.isEmpty()) {
                            Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                                Text("Belum ada sejarah folder, arsip, atau pencarian", color = t.palette.muted, fontSize = 12.sp)
                            }
                        } else {
                            LazyColumn(Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ui.history) { entry ->
                                    val ic = when (entry.kind) {
                                        HistoryKind.FOLDER -> Icons.Rounded.Folder
                                        HistoryKind.ARCHIVE -> Icons.Rounded.FolderZip
                                        HistoryKind.SEARCH -> Icons.Rounded.Search
                                    }
                                    GlassSurface(
                                        Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        onClick = {
                                            onDismiss()
                                            ops.openHistoryEntry(entry)
                                        },
                                    ) {
                                        Row(
                                            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(ic, contentDescription = null, tint = t.accent, modifier = Modifier.size(18.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(entry.title, color = t.palette.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(entry.path, color = t.palette.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        if (ui.bookmarks.isEmpty()) {
                            Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                                Text("Belum ada bookmark. Tekan titik tiga untuk menambah folder aktif.", color = t.palette.muted, fontSize = 12.sp)
                            }
                        } else {
                            LazyColumn(Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ui.bookmarks, key = { it }) { path ->
                                    val name = File(path).name.ifEmpty { path }
                                    GlassSurface(
                                        Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        onClick = {
                                            onDismiss()
                                            val target = File(path)
                                            if (target.isDirectory) ops.jumpTo(target)
                                            else ops.openFile(target)
                                        },
                                    ) {
                                        Row(
                                            Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(Icons.Rounded.Bookmarks, contentDescription = null, tint = t.accent, modifier = Modifier.size(18.dp))
                                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                                Text(name, color = t.palette.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(path, color = t.palette.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            IconButton(onClick = { ops.removeBookmark(path) }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus bookmark", tint = t.palette.muted, modifier = Modifier.size(18.dp))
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
