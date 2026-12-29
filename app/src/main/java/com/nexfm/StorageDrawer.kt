package com.nexfm

import android.os.Environment
import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DensitySmall
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SavedSearch
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.loaders.NxLoader
import com.nexfm.ui.theme.Nx
import kotlin.math.roundToInt

@Composable
fun LocalStorageDrawer(
    visible: Boolean,
    ui: OpsUi,
    ops: Ops,
    onDismiss: () -> Unit,
    onFinishApp: () -> Unit,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val activePane = ui.panes.getOrNull(ui.activePane)
    val activeLabel = when {
        activePane == null -> "Panel KIRI"
        activePane.id == "left" -> "Panel KIRI"
        activePane.id == "right" -> "Panel KANAN"
        activePane.kind == PaneKind.TRASH -> "Tempat Sampah"
        else -> activePane.title
    }
    val defaultRoot = Environment.getExternalStorageDirectory().path
    val isTrashActive = activePane?.kind == PaneKind.TRASH
    val hasCustomHome = activePane != null && !isTrashActive && activePane.homePath.isNotEmpty() && activePane.homePath != defaultRoot

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(initialOffsetX = { -it }),
            exit = slideOutHorizontally(targetOffsetX = { -it }),
            modifier = Modifier.align(Alignment.CenterStart),
        ) {
            GlassSurface(
                modifier = Modifier
                    .width(304.dp)
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(vertical = 8.dp, horizontal = 8.dp),
                shape = RoundedCornerShape(24.dp),
                strong = true,
            ) {
                Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Lokal & Alat", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            Text("$activeLabel aktif", color = t.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row {
                            IconButton(onClick = { ops.refreshVolumes() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Segarkan volume", tint = t.palette.text, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = "Tutup drawer", tint = t.palette.text, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    LazyColumn(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ui.lastSearch?.let { last ->
                            item {
                                GlassSurface(
                                    Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    strong = true,
                                    onClick = {
                                        onDismiss()
                                        ops.reopenLastSearch()
                                    },
                                ) {
                                    Row(
                                        Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(Icons.Rounded.SavedSearch, null, tint = t.accent, modifier = Modifier.size(20.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "Hasil Pencarian (${last.hits.size})",
                                                color = t.palette.text,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                            )
                                            Text(
                                                if (last.scanning) "Memindai \"${last.query}\"…" else "Query: \"${last.query}\"",
                                                color = t.accent,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (last.scanning) NxLoader(size = 18.dp)
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                "PENYIMPANAN LOKAL",
                                color = t.palette.muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp, start = 2.dp),
                            )
                        }

                        items(ui.volumes, key = { it.path }) { vol ->
                            val icon = when (vol.kind) {
                                VolumeKind.ROOT -> Icons.Rounded.Dns
                                VolumeKind.INTERNAL -> Icons.Rounded.PhoneAndroid
                                VolumeKind.SDCARD -> Icons.Rounded.SdCard
                                VolumeKind.USB -> Icons.Rounded.Usb
                            }
                            val pct = (vol.usedFraction * 100f).roundToInt()
                            val usedStr = Formatter.formatShortFileSize(ctx, vol.usedBytes)
                            val freeStr = Formatter.formatShortFileSize(ctx, vol.freeBytes)
                            val totalStr = Formatter.formatShortFileSize(ctx, vol.totalBytes)

                            GlassSurface(
                                Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                onClick = {
                                    onDismiss()
                                    ops.openVolume(vol)
                                },
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(icon, null, tint = t.accent, modifier = Modifier.size(20.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(vol.label, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(vol.path, color = t.palette.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        if ((vol.kind == VolumeKind.SDCARD || vol.kind == VolumeKind.USB) && !vol.safGranted) {
                                            Box(
                                                Modifier
                                                    .clip(CircleShape)
                                                    .background(t.accent.copy(alpha = 0.2f))
                                                    .clickable {
                                                        onDismiss()
                                                        ops.requestSafAccess(vol.path)
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                            ) {
                                                Text("Izin SAF", color = t.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    // Kapasitas progress bar
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(t.palette.variant.copy(alpha = 0.55f)),
                                    ) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth(vol.usedFraction)
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(if (pct > 88) Color(0xFFEF4444) else t.accent),
                                        )
                                    }

                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Terpakai $usedStr / $totalStr", color = t.palette.muted, fontSize = 10.sp)
                                        Text("Bebas $freeStr ($pct%)", color = t.palette.text, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                "ALAT & OPSI",
                                color = t.palette.muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp, start = 2.dp),
                            )
                        }

                        item { DrawerActionRow(Icons.Rounded.DeleteOutline, "Tempat sampah") { onDismiss(); ops.openTrash() } }
                        item { DrawerActionRow(Icons.Rounded.History, "File terbaru") { onDismiss(); ops.openRecent() } }
                        item { DrawerActionRow(Icons.Rounded.PieChart, "Analisis ukuran folder") { onDismiss(); ops.analyzeSizes() } }
                        item { DrawerActionRow(Icons.Rounded.CleaningServices, "Cari duplikat & sampah") { onDismiss(); ops.scanJunk() } }
                        item { DrawerActionRow(Icons.Rounded.BookmarkAdd, "Bookmark folder aktif") { onDismiss(); ops.bookmarkHere() } }
                        item {
                            DrawerActionRow(
                                icon = Icons.Rounded.Home,
                                label = "Ke homepage ($activeLabel)",
                                subtitle = if (isTrashActive) "Terkunci di daftar utama Tempat Sampah" else activePane?.homePath,
                            ) {
                                onDismiss()
                                ops.goHome(ui.activePane)
                            }
                        }
                        if (isTrashActive) {
                            item {
                                DrawerActionRow(
                                    icon = Icons.Rounded.Lock,
                                    label = "Homepage ($activeLabel) terkunci",
                                    subtitle = "Tab Sampah tetap di direktori Tempat Sampah",
                                ) {
                                    onDismiss()
                                    ops.setHomeHere(ui.activePane)
                                }
                            }
                        } else {
                            item {
                                DrawerActionRow(
                                    icon = Icons.Rounded.Home,
                                    label = "Setel sebagai homepage ($activeLabel)",
                                    subtitle = activePane?.dir?.path,
                                ) {
                                    onDismiss()
                                    ops.setHomeHere(ui.activePane)
                                }
                            }
                            if (hasCustomHome) {
                                item {
                                    DrawerActionRow(
                                        icon = Icons.Rounded.RestartAlt,
                                        label = "Reset homepage default ($activeLabel)",
                                        subtitle = defaultRoot,
                                    ) {
                                        onDismiss()
                                        ops.resetHomeToDefault(ui.activePane)
                                    }
                                }
                            }
                        }
                        item {
                            DrawerActionRow(
                                if (ui.fullScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                if (ui.fullScreen) "Keluar Mode Full Screen" else "Mode Full Screen",
                                if (ui.fullScreen) "Tampilkan kembali bar sistem & ukuran normal" else "Bar sistem tersembunyi, menu & bar tetap super compact",
                            ) { onDismiss(); ops.toggleFullScreen() }
                        }
                        item {
                            DrawerActionRow(
                                Icons.Rounded.DensitySmall,
                                if (ui.densityConfig.superCompactMode) "Mode Super Compact (Aktif)" else "Mode Super Compact",
                                "Bar atas, bawah & daftar file super rapat",
                            ) { onDismiss(); ops.toggleSuperCompact() }
                        }
                        item {
                            DrawerActionRow(
                                if (ui.hidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                if (ui.hidden) "Sembunyikan file tersembunyi" else "Tampilkan file tersembunyi",
                            ) { onDismiss(); ops.toggleHidden() }
                        }
                        item { DrawerActionRow(Icons.Rounded.PowerSettingsNew, "Keluar NexFM") { onDismiss(); onFinishApp() } }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerActionRow(icon: ImageVector, label: String, subtitle: String? = null, onClick: () -> Unit) {
    val t = Nx.tokens
    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), onClick = onClick) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = t.accent, modifier = Modifier.size(18.dp))
            Column(Modifier.weight(1f)) {
                Text(label, color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, color = t.palette.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
