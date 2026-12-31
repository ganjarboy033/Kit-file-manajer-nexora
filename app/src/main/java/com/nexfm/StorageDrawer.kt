package com.nexfm

import android.os.Environment
import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DensitySmall
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SavedSearch
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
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
import com.nexfm.ui.theme.DrawerTokens
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.NxCompact
import com.nexfm.ui.theme.SkinManager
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
    val d = NxCompact.tokens.drawer
    val compact = d.compact

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(t.scrim.copy(alpha = 0.45f))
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
                    .width(d.width)
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(vertical = d.outerPadV, horizontal = d.outerPadH),
                shape = RoundedCornerShape(d.corner),
                strong = true,
            ) {
                Column(
                    Modifier.fillMaxSize().padding(d.innerPad),
                    verticalArrangement = Arrangement.spacedBy(d.sectionSpacing),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val badgeBmp = remember(t.skin?.id, t.skin?.badgeFile?.absolutePath) {
                            if (t.skin?.isBadgeRaster == true) SkinManager.decodeImageFile(t.skin.badgeFile, 96) else null
                        }
                        if (badgeBmp != null) {
                            Image(
                                bitmap = badgeBmp,
                                contentDescription = "Badge skin ${t.skin?.name}",
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(if (compact) 28.dp else 34.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text("GZ Manager • Jize Edition", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = d.headerTitleSp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val skinTag = t.skin?.let { " · ${it.name}" } ?: " · v2.0 - Jize Custom Skin"
                            Text("$activeLabel aktif$skinTag", color = t.accent, fontSize = d.headerSubSp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row {
                            IconButton(onClick = { ops.refreshVolumes() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Segarkan volume", tint = t.palette.text, modifier = Modifier.size(d.iconSize))
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = "Tutup drawer", tint = t.palette.text, modifier = Modifier.size(d.iconSize))
                            }
                        }
                    }

                    LazyColumn(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(d.listSpacing),
                    ) {
                        ui.lastSearch?.let { last ->
                            item {
                                GlassSurface(
                                    Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(d.cardCorner),
                                    strong = true,
                                    onClick = {
                                        onDismiss()
                                        ops.reopenLastSearch()
                                    },
                                ) {
                                    Row(
                                        Modifier.padding(d.cardPad),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(d.itemSpacing),
                                    ) {
                                        Icon(Icons.Rounded.SavedSearch, null, tint = t.accent, modifier = Modifier.size(d.volumeIconSize))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "Hasil Pencarian (${last.hits.size})",
                                                color = t.palette.text,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = d.itemTitleSp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                if (last.scanning) "Memindai \"${last.query}\"…" else "Query: \"${last.query}\"",
                                                color = t.accent,
                                                fontSize = d.itemSubSp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (last.scanning) NxLoader(size = if (compact) 14.dp else 18.dp)
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                "PENYIMPANAN LOKAL",
                                color = t.palette.muted,
                                fontSize = d.sectionLabelSp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = if (compact) 2.dp else 4.dp, start = 2.dp),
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
                                shape = RoundedCornerShape(d.cardCorner),
                                onClick = {
                                    onDismiss()
                                    ops.openVolume(vol)
                                },
                            ) {
                                Column(Modifier.padding(d.cardPad), verticalArrangement = Arrangement.spacedBy(d.cardSpacing)) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(d.itemSpacing),
                                    ) {
                                        Icon(icon, null, tint = t.accent, modifier = Modifier.size(d.volumeIconSize))
                                        Column(Modifier.weight(1f)) {
                                            Text(vol.label, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = d.itemTitleSp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(vol.path, color = t.palette.muted, fontSize = d.itemSubSp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                                    .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = if (compact) 2.dp else 4.dp),
                                            ) {
                                                Text("Izin SAF", color = t.accent, fontSize = if (compact) 8.sp else 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    // Kapasitas progress bar
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .height(d.barHeight)
                                            .clip(CircleShape)
                                            .background(t.palette.variant.copy(alpha = 0.55f)),
                                    ) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth(vol.usedFraction)
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(if (pct > 88) t.error else t.accent),
                                        )
                                    }

                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Terpakai $usedStr / $totalStr", color = t.palette.muted, fontSize = d.itemSubSp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("Bebas $freeStr ($pct%)", color = t.palette.text, fontSize = d.itemSubSp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                "ALAT & OPSI",
                                color = t.palette.muted,
                                fontSize = d.sectionLabelSp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = if (compact) 3.dp else 6.dp, start = 2.dp),
                            )
                        }

                        item { DrawerActionRow(Icons.Rounded.Tune, "Pengaturan GZ Manager", "Switch Info, Cari, Tooltip, Debug & Compact UI", d) { onDismiss(); ops.openFeatureSettings() } }
                        item { DrawerActionRow(Icons.Rounded.Palette, "Ganti Ikon Aplikasi", "6 variasi ikon launcher Jize Edition", d) { onDismiss(); ops.openIconSwitcher() } }
                        item { DrawerActionRow(Icons.Rounded.Info, "Tentang & Ikon 3D", "v2.0 • Seumur Hidup (Jize Edition)", d) { onDismiss(); ops.openAbout() } }
                        if (ui.featureSettings.debugLoggingEnabled) {
                            item { DrawerActionRow(Icons.Rounded.BugReport, "Debug Panel & Export Log ZIP", d = d) { onDismiss(); ops.openDebugPanel() } }
                        }
                        item { DrawerActionRow(Icons.Rounded.Apps, "Ekstrak Aplikasi Terpasang", "Cadangkan APK / Split APK ke folder aktif", d) { onDismiss(); ops.openInstalledApps() } }
                        item { DrawerActionRow(Icons.Rounded.Wifi, "Transfer Wi-Fi LAN P2P", "Kirim & terima file langsung antar perangkat", d) { onDismiss(); ops.openLanTransfer() } }
                        item { DrawerActionRow(Icons.Rounded.DeleteOutline, "Tempat sampah", d = d) { onDismiss(); ops.openTrash() } }
                        item { DrawerActionRow(Icons.Rounded.History, "File terbaru", d = d) { onDismiss(); ops.openRecent() } }
                        item { DrawerActionRow(Icons.Rounded.PieChart, "Analisis ukuran folder", d = d) { onDismiss(); ops.analyzeSizes() } }
                        item { DrawerActionRow(Icons.Rounded.CleaningServices, "Cari duplikat & sampah", d = d) { onDismiss(); ops.scanJunk() } }
                        item { DrawerActionRow(Icons.Rounded.BookmarkAdd, "Bookmark folder aktif", d = d) { onDismiss(); ops.bookmarkHere() } }
                        item {
                            DrawerActionRow(
                                icon = Icons.Rounded.Home,
                                label = "Ke homepage ($activeLabel)",
                                subtitle = if (isTrashActive) "Terkunci di daftar utama Tempat Sampah" else activePane?.homePath,
                                d = d,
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
                                    d = d,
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
                                    d = d,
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
                                        d = d,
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
                                d = d,
                            ) { onDismiss(); ops.toggleFullScreen() }
                        }
                        item {
                            DrawerActionRow(
                                Icons.Rounded.DensitySmall,
                                if (ui.densityConfig.superCompactMode) "Mode Super Compact (Aktif)" else "Mode Super Compact",
                                "Bar atas, bawah & daftar file super rapat",
                                d = d,
                            ) { onDismiss(); ops.toggleSuperCompact() }
                        }
                        item {
                            DrawerActionRow(
                                if (ui.hidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                if (ui.hidden) "Sembunyikan file tersembunyi" else "Tampilkan file tersembunyi",
                                d = d,
                            ) { onDismiss(); ops.toggleHidden() }
                        }
                        item { DrawerActionRow(Icons.Rounded.PowerSettingsNew, "Keluar GZ Manager", d = d) { onDismiss(); onFinishApp() } }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerActionRow(
    icon: ImageVector,
    label: String,
    subtitle: String? = null,
    d: DrawerTokens,
    onClick: () -> Unit,
) {
    val t = Nx.tokens
    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(d.itemCorner), onClick = onClick) {
        Row(
            Modifier.padding(horizontal = d.itemPadH, vertical = d.itemPadV),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(d.itemSpacing),
        ) {
            Icon(icon, contentDescription = null, tint = t.accent, modifier = Modifier.size(d.iconSize))
            Column(Modifier.weight(1f)) {
                Text(label, color = t.palette.text, fontSize = d.itemTitleSp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrBlank() && d.showItemSubtitle) {
                    Text(subtitle, color = t.palette.muted, fontSize = d.itemSubSp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
