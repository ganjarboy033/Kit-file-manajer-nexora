package com.nexfm

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyOff
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.nexfm.archive.ArchiveSettings
import com.nexfm.archive.SessionPasswords
import com.nexfm.archive.SplitMode
import com.nexfm.ui.background.rememberBackgroundPhotoPicker
import com.nexfm.ui.command.NxCommandBar
import com.nexfm.ui.command.NxRegistry
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.components.pressable
import com.nexfm.ui.loaders.NxLoader
import com.nexfm.ui.presets.BgKind
import com.nexfm.ui.presets.CornerStyle
import com.nexfm.ui.presets.FontStyleId
import com.nexfm.ui.presets.LoaderKind
import com.nexfm.ui.presets.SurfaceStyle
import com.nexfm.ui.presets.TabStyle
import com.nexfm.ui.theme.DarkMode
import com.nexfm.ui.theme.MotionLevel
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.NxCompact
import com.nexfm.ui.theme.NxThemeStore
import com.nexfm.ui.theme.SkinBackupManager
import com.nexfm.ui.theme.SkinManifest
import com.nexfm.ui.theme.ThemePack
import com.nexfm.ui.theme.ThemePacks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun ThemeScreen(
    store: NxThemeStore,
    bottomPad: PaddingValues,
    densityConfig: UiDensityConfig = UiDensityConfig(),
    featureSettings: FeatureSettings = FeatureSettings(),
    onSetCompactPreset: (Boolean) -> Unit = {},
    onSetRowTextSp: (Float) -> Unit = {},
    onSetRowPaddingDp: (Int) -> Unit = {},
    onSetShowFolderCounts: (Boolean) -> Unit = {},
    onSetCompactUiMaster: (Boolean) -> Unit = {},
    onSetCompactDrawer: (Boolean) -> Unit = {},
    onSetCompactMenusPopups: (Boolean) -> Unit = {},
    onSetCompactDialogsSheets: (Boolean) -> Unit = {},
    onSetCompactTopBarTabs: (Boolean) -> Unit = {},
    onSetCompactBottomBatchTools: (Boolean) -> Unit = {},
    onSetCompactSettingsList: (Boolean) -> Unit = {},
    onSetAutoHideBars: (Boolean) -> Unit = {},
    onSetAutoRgbHighlight: (Boolean) -> Unit = {},
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val t = Nx.tokens
    val st = NxCompact.tokens.settings
    val ctx = LocalContext.current
    val pickPhoto = rememberBackgroundPhotoPicker(store)
    val scope = rememberCoroutineScope()
    val archiveSettings = remember(ctx) { ArchiveSettings(ctx) }
    var arcEnabled by remember { mutableStateOf(archiveSettings.enabled) }
    var arcOversize by remember { mutableStateOf(archiveSettings.confirmOversize) }
    var arcSplitMode by remember { mutableStateOf(archiveSettings.splitMode) }
    var arcTestAfter by remember { mutableStateOf(archiveSettings.defaultTestAfter) }
    var arcExtractSub by remember { mutableStateOf(archiveSettings.defaultExtractSubfolder) }
    var savedPwCount by remember { mutableStateOf(SessionPasswords.count()) }

    var skinStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var skinToDelete by remember { mutableStateOf<SkinManifest?>(null) }
    var confirmResetSkin by remember { mutableStateOf(false) }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var showIconSwitcher by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val skinZipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            skinStatus = true to "Mengimpor & memvalidasi skin…"
            scope.launch {
                val result = withContext(Dispatchers.IO) { store.importSkinWithReport(uri) }
                skinStatus = result.fold(
                    onSuccess = { true to it.summaryText() },
                    onFailure = { false to (it.message ?: "Gagal mengimpor file ZIP skin") },
                )
            }
        }
    }

    val exportSkinLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri: Uri? ->
        if (uri != null) {
            skinStatus = true to "Mengekspor skin aktif…"
            scope.launch {
                val result = withContext(Dispatchers.IO) { SkinBackupManager.exportActiveSkinZip(ctx, store, uri) }
                skinStatus = result.fold(
                    onSuccess = { true to it },
                    onFailure = { false to (it.message ?: "Gagal mengekspor skin aktif") },
                )
            }
        }
    }

    val backupAllLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri: Uri? ->
        if (uri != null) {
            skinStatus = true to "Membuat backup tema & skin…"
            scope.launch {
                val result = withContext(Dispatchers.IO) { SkinBackupManager.backupAllToZip(ctx, uri) }
                skinStatus = result.fold(
                    onSuccess = { true to it },
                    onFailure = { false to (it.message ?: "Gagal membuat backup") },
                )
            }
        }
    }

    val restoreBackupPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) pendingRestoreUri = uri
    }

    pendingRestoreUri?.let { targetUri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            containerColor = t.palette.surface.copy(alpha = store.dialogBgOpacity.coerceIn(0.75f, 1f)),
            shape = RoundedCornerShape(store.dialogCornerRadius.dp),
            title = { Text("Pulihkan Backup Tema & Skin?", color = t.palette.text, fontWeight = FontWeight.Bold) },
            text = { Text("Pengaturan tema, pengaturan arsip, dan skin terpasang saat ini akan ditimpa dengan isi file backup. Lanjutkan?", color = t.palette.muted, fontSize = 13.sp) },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) { Text("Batal", color = t.palette.muted) }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestoreUri = null
                    skinStatus = true to "Memulihkan backup…"
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            SkinBackupManager.restoreBackupFromZip(ctx, targetUri, store)
                        }
                        result.onSuccess { rep ->
                            arcEnabled = archiveSettings.enabled
                            arcOversize = archiveSettings.confirmOversize
                            arcSplitMode = archiveSettings.splitMode
                            arcTestAfter = archiveSettings.defaultTestAfter
                            skinStatus = true to rep.summaryText()
                        }.onFailure { err ->
                            skinStatus = false to (err.message ?: "Gagal memulihkan backup")
                        }
                    }
                }) { Text("Pulihkan", color = t.accent, fontWeight = FontWeight.Bold) }
            },
        )
    }

    skinToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { skinToDelete = null },
            containerColor = t.palette.surface.copy(alpha = store.dialogBgOpacity.coerceIn(0.75f, 1f)),
            shape = RoundedCornerShape(store.dialogCornerRadius.dp),
            title = { Text("Hapus skin?", color = t.palette.text, fontWeight = FontWeight.Bold) },
            text = { Text("Hapus paket skin \"${target.name}\" dari penyimpanan internal aplikasi?", color = t.palette.muted, fontSize = 13.sp) },
            dismissButton = {
                TextButton(onClick = { skinToDelete = null }) { Text("Batal", color = t.palette.muted) }
            },
            confirmButton = {
                TextButton(onClick = {
                    store.deleteSkin(target.id)
                    skinStatus = true to "Skin \"${target.name}\" telah dihapus"
                    skinToDelete = null
                }) { Text("Hapus", color = t.error, fontWeight = FontWeight.Bold) }
            },
        )
    }

    if (confirmResetSkin) {
        AlertDialog(
            onDismissRequest = { confirmResetSkin = false },
            containerColor = t.palette.surface.copy(alpha = store.dialogBgOpacity.coerceIn(0.75f, 1f)),
            shape = RoundedCornerShape(store.dialogCornerRadius.dp),
            title = { Text("Reset ke Tema Bawaan?", color = t.palette.text, fontWeight = FontWeight.Bold) },
            text = { Text("Nonaktifkan custom skin aktif dan kembali ke tema bawaan GZ Manager. Skin yang sudah terpasang tetap disimpan di daftar.", color = t.palette.muted, fontSize = 13.sp) },
            dismissButton = {
                TextButton(onClick = { confirmResetSkin = false }) { Text("Batal", color = t.palette.muted) }
            },
            confirmButton = {
                TextButton(onClick = {
                    store.clearSkin()
                    skinStatus = true to "Kembali ke tema bawaan GZ Manager"
                    confirmResetSkin = false
                }) { Text("Reset", color = t.accent, fontWeight = FontWeight.Bold) }
            },
        )
    }

    if (showIconSwitcher) {
        IconSwitcherDialog(onDismiss = { showIconSwitcher = false })
    }

    if (showAboutDialog) {
        AboutGzDialog(
            onDismiss = { showAboutDialog = false },
            onOpenIconSwitcher = {
                showAboutDialog = false
                showIconSwitcher = true
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = st.screenPadH,
            end = st.screenPadH,
            top = st.screenPadV,
            bottom = bottomPad.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(st.groupSpacing),
    ) {
        item {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(st.cardCorner), strong = true) {
                Row(
                    Modifier.padding(horizontal = st.cardPad, vertical = if (st.compact) 6.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali ke pengelola berkas",
                                tint = t.palette.text,
                            )
                        }
                    }
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(t.accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = t.accent, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("GZ Manager • Jize Edition", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Text("v2.0 - Jize Custom Skin · ${t.pack.name}", color = t.palette.muted, fontSize = 12.sp)
                    }
                }
            }
        }

        item { NxCommandBar(store, onPickPhoto = pickPhoto) }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassSurface(Modifier.weight(1f), onClick = { store.run("/random") }) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = t.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Acak", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                GlassSurface(Modifier.weight(1f), onClick = { store.run("/reset") }) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = t.palette.muted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Reset Liquid", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        item { SectionHead("Mode") }
        item {
            GlassSurface(Modifier.fillMaxWidth(), shape = CircleShape, strong = true) {
                Row(Modifier.padding(5.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val modes = listOf(
                        Triple(DarkMode.SYSTEM, "Sistem", Icons.Rounded.SettingsBrightness),
                        Triple(DarkMode.LIGHT, "Terang", Icons.Rounded.LightMode),
                        Triple(DarkMode.DARK, "Gelap", Icons.Rounded.DarkMode),
                    )
                    modes.forEach { (m, lbl, ic) ->
                        val sel = store.darkMode == m
                        Box(
                            Modifier.weight(1f).height(44.dp).clip(CircleShape)
                                .background(if (sel) t.accent else Color.Transparent)
                                .pressable { store.run("/mode ${m.name.lowercase()}") },
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(ic, contentDescription = null, tint = if (sel) t.onAccent else t.palette.text, modifier = Modifier.size(16.dp))
                                Text(lbl, color = if (sel) t.onAccent else t.palette.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        item { SectionHead("Custom Skin (ZIP)") }
        item {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(st.cardCorner)) {
                Column(Modifier.padding(st.cardPad), verticalArrangement = Arrangement.spacedBy(st.rowSpacing)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = t.accent, modifier = Modifier.size(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = store.activeSkin?.let { "Aktif: ${it.name} v${it.version}" } ?: "Tidak ada skin kustom aktif",
                                color = t.palette.text,
                                fontSize = st.titleSp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Muat paket .zip dengan skin_manifest.json (ikon & wallpaper opsional)",
                                color = t.palette.muted,
                                fontSize = st.subSp,
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassSurface(
                            modifier = Modifier.weight(1f),
                            strong = true,
                            onClick = {
                                skinZipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                            },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = t.accent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Impor Skin (.zip)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                        GlassSurface(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (store.activeSkin != null) confirmResetSkin = true
                                else skinStatus = true to "Sudah menggunakan tema bawaan"
                            },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = t.palette.muted, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Reset Default", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassSurface(
                            modifier = Modifier.weight(1f).testTag("export_skin_btn"),
                            onClick = {
                                val slug = store.activeSkin?.id ?: "gzmanager_skin"
                                exportSkinLauncher.launch("${slug}_export.zip")
                            },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = t.accent, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.size(5.dp))
                                Text("Ekspor Skin", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                            }
                        }
                        GlassSurface(
                            modifier = Modifier.weight(1f).testTag("backup_theme_btn"),
                            onClick = {
                                backupAllLauncher.launch("gzmanager_backup.gzskin.zip")
                            },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Backup, contentDescription = null, tint = t.accent, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.size(5.dp))
                                Text("Backup Semua", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                            }
                        }
                        GlassSurface(
                            modifier = Modifier.weight(1f).testTag("restore_theme_btn"),
                            onClick = {
                                restoreBackupPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                            },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Restore, contentDescription = null, tint = t.accent, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.size(5.dp))
                                Text("Pulihkan", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                            }
                        }
                    }

                    CompactSettingsToggleRow(
                        title = "Gunakan ikon skin kustom",
                        subtitle = "Otomatis fallback ke ikon bawaan bila aset SVG/PNG kosong",
                        checked = store.customSkinIconsEnabled,
                        onCheckedChange = { store.setV3Setting("skin_icons", it) },
                    )
                    CompactSettingsToggleRow(
                        title = "Tooltip Tekan-Lama (Long-Press)",
                        subtitle = "Tahan tombol > 0.85 detik untuk melihat fungsi tunggal & ganda",
                        checked = store.tooltipsEnabled,
                        onCheckedChange = { store.setV3Setting("tooltips", it) },
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassSurface(
                            modifier = Modifier.weight(1f).testTag("theme_icon_switcher_btn"),
                            strong = true,
                            onClick = { showIconSwitcher = true },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Palette, contentDescription = null, tint = t.accent, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.size(5.dp))
                                Text("Ganti Ikon (6)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                            }
                        }
                        GlassSurface(
                            modifier = Modifier.weight(1f).testTag("theme_about_btn"),
                            onClick = { showAboutDialog = true },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = t.accent, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.size(5.dp))
                                Text("Tentang & 3D", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                            }
                        }
                    }

                    if (store.activeSkin?.wallpaperFile != null) {
                        CompactSettingsToggleRow(
                            title = "Wallpaper bawaan skin",
                            subtitle = "Tampilkan latar dari folder wallpapers/ dengan opacity rendah",
                            checked = store.useSkinWallpaper,
                            onCheckedChange = { store.setSkinWallpaperEnabled(it) },
                        )
                        Text(
                            "Opasitas wallpaper skin: ${(store.wallpaperOpacity * 100).roundToInt()}%",
                            color = t.palette.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Slider(
                            value = store.wallpaperOpacity,
                            onValueChange = { store.setV3Setting("wall_op", it) },
                            valueRange = 0.05f..0.75f,
                        )
                    }

                    skinStatus?.let { (ok, msg) ->
                        Text(
                            text = msg,
                            color = if (ok) t.success else t.error,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    if (store.installedSkins.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Skin Terpasang (${store.installedSkins.size})", color = t.palette.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            store.installedSkins.forEach { skin ->
                                val isActive = store.activeSkinId == skin.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isActive) t.accent.copy(alpha = 0.16f) else t.palette.variant.copy(alpha = 0.35f))
                                        .border(1.dp, if (isActive) t.accent else Color.Transparent, RoundedCornerShape(12.dp))
                                        .pressable {
                                            store.applySkin(skin.id)
                                            skinStatus = true to "Skin \"${skin.name}\" diterapkan"
                                        }
                                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = skin.name,
                                            color = if (isActive) t.accent else t.palette.text,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val extras = buildList {
                                            add("v${skin.version}")
                                            skin.themeMode?.let { add(it) }
                                            if (skin.iconsDir != null) add("ikon")
                                            if (skin.wallpaperFile != null) add("wallpaper")
                                        }.joinToString(" · ")
                                        Text(extras, color = t.palette.muted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (isActive) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Skin aktif", tint = t.accent, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { skinToDelete = skin }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus skin ${skin.name}", tint = t.error, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { SectionHead("Arsip & Keamanan (v2)") }
        item {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(st.cardCorner)) {
                Column(Modifier.padding(st.cardPad), verticalArrangement = Arrangement.spacedBy(st.rowSpacing)) {
                    CompactSettingsToggleRow(
                        title = "Engine Arsip v2 (Lazy & Multi-Format)",
                        subtitle = "Jelajahi ZIP, 7z, TAR(.gz/.bz2/.xz), dan split .001 tanpa ekstrak penuh",
                        checked = arcEnabled,
                        onCheckedChange = {
                            arcEnabled = it
                            archiveSettings.enabled = it
                        },
                    )
                    CompactSettingsToggleRow(
                        title = "Konfirmasi file oversize (Arsip Mandiri)",
                        subtitle = "Tampilkan dialog 3 opsi saat file lebih besar dari batas volume",
                        checked = arcOversize,
                        onCheckedChange = {
                            arcOversize = it
                            archiveSettings.confirmOversize = it
                        },
                    )
                    CompactSettingsToggleRow(
                        title = "Uji arsip otomatis setelah kompresi",
                        subtitle = "Default centang verifikasi CRC/integritas saat membuat arsip baru",
                        checked = arcTestAfter,
                        onCheckedChange = {
                            arcTestAfter = it
                            archiveSettings.defaultTestAfter = it
                        },
                    )
                    CompactSettingsToggleRow(
                        title = "Default ekstrak ke subfolder baru",
                        subtitle = "Saat membuka dialog Ekstrak ke…, otomatis buat folder sesuai nama arsip",
                        checked = arcExtractSub,
                        onCheckedChange = {
                            arcExtractSub = it
                            archiveSettings.defaultExtractSubfolder = it
                        },
                    )
                    CompactSettingsToggleRow(
                        title = "Pratinjau cepat isi arsip",
                        subtitle = "Lihat teks & gambar langsung dari dalam arsip tanpa ekstrak penuh",
                        checked = store.archivePreviewEnabled,
                        onCheckedChange = { store.setV3Setting("arc_preview", it) },
                    )
                    Text("Mode Split Default", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SplitMode.entries.forEach { mode ->
                            val sel = arcSplitMode == mode
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .background(if (sel) t.accent else t.palette.variant.copy(alpha = 0.5f))
                                    .pressable {
                                        arcSplitMode = mode
                                        archiveSettings.splitMode = mode
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (mode == SplitMode.RAW) "Split .001" else "Arsip Mandiri",
                                    color = if (sel) t.onAccent else t.palette.text,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth().testTag("clear_session_pw_btn"),
                        onClick = {
                            val n = SessionPasswords.count()
                            SessionPasswords.clearAll()
                            savedPwCount = 0
                            skinStatus = true to if (n > 0) "$n password sesi dihapus dari memori" else "Tidak ada password sesi tersimpan"
                        },
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.KeyOff, contentDescription = null, tint = t.error, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text(
                                "Hapus Password Sesi ($savedPwCount tersimpan)",
                                color = t.palette.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }

        item { SectionHead("Panel, Scroll Fullscreen & Dual-Pane") }
        item {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(st.cardCorner)) {
                Column(Modifier.padding(st.cardPad), verticalArrangement = Arrangement.spacedBy(st.rowSpacing)) {
                    CompactSettingsToggleRow(
                        title = "Auto-Hide Bar saat Scroll",
                        subtitle = "Gulir ke bawah menyembunyikan bar, gulir sedikit ke atas memunculkannya kembali",
                        checked = store.autoHideBars,
                        onCheckedChange = {
                            store.setV3Setting("autohide", it)
                            onSetAutoHideBars(it)
                        },
                    )
                    if (store.autoHideBars) {
                        Text("Target bar yang disembunyikan", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("both" to "Atas & Bawah", "top" to "Atas saja", "bottom" to "Bawah saja").forEach { (id, lbl) ->
                                val sel = store.autoHideTarget == id
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(CircleShape)
                                        .background(if (sel) t.accent else t.palette.variant.copy(alpha = 0.5f))
                                        .pressable { store.setV3Setting("autohide_target", id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(lbl, color = if (sel) t.onAccent else t.palette.text, fontWeight = FontWeight.Bold, fontSize = 10.5.sp, maxLines = 1)
                                }
                            }
                        }
                        Text("Sensitivitas scroll: ${store.autoHideSensitivityPx} px", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = store.autoHideSensitivityPx.toFloat(),
                            onValueChange = { store.setV3Setting("autohide_sens", it.roundToInt()) },
                            valueRange = 16f..96f,
                        )
                    }
                    CompactSettingsToggleRow(
                        title = "Ikon Full Single-Panel di setiap tab",
                        subtitle = "Perluas panel kiri atau kanan jadi 100% lebar layar lalu kembalikan ke Dual-Pane",
                        checked = store.showFullSinglePaneButton,
                        onCheckedChange = { store.setV3Setting("singlepane_btn", it) },
                    )
                    CompactSettingsToggleRow(
                        title = "Filter cepat Top Bar",
                        subtitle = "Tampilkan chip Semua/Folder/File/Gambar/Video/Audio/Arsip/Dokumen",
                        checked = store.showTopBarFilters,
                        onCheckedChange = { store.setV3Setting("topbar_filters", it) },
                    )
                    CompactSettingsToggleRow(
                        title = "Compare & Sync Dual-Pane",
                        subtitle = "Tampilkan tombol perbandingan isi & badge UNIK / UKUR antar panel",
                        checked = store.showQuickCompareSync,
                        onCheckedChange = { store.setV3Setting("compare_sync", it) },
                    )
                    CompactSettingsToggleRow(
                        title = "Hasil analisis & sampah setara tab penuh",
                        subtitle = "Tampilkan tombol Buka di Tab Hasil dengan pilih banyak & aksi lengkap",
                        checked = store.openResultsInTab,
                        onCheckedChange = { store.setV3Setting("results_tab", it) },
                    )
                    CompactSettingsToggleRow(
                        title = "Sorotan Kedip RGB Otomatis",
                        subtitle = "Animasi kedip warna saat item ditemukan dari pencarian",
                        checked = featureSettings.autoRgbHighlight,
                        onCheckedChange = onSetAutoRgbHighlight,
                    )
                }
            }
        }

        item { SectionHead("Keamanan Hapus (Safe Delete)") }
        item {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(st.cardCorner)) {
                Column(Modifier.padding(st.cardPad), verticalArrangement = Arrangement.spacedBy(st.rowSpacing)) {
                    CompactSettingsToggleRow(
                        title = "Konfirmasi ganda hapus permanen",
                        subtitle = "Minta konfirmasi tahap ke-2 sebelum menghapus file selamanya",
                        checked = store.doubleConfirmDelete,
                        onCheckedChange = { store.setV3Setting("double_del", it) },
                    )
                    CompactSettingsToggleRow(
                        title = "Slide-to-Confirm hapus permanen",
                        subtitle = "Wajib geser tombol ≥ 92% untuk menghindari salah sentuh hapus permanen",
                        checked = store.slideToConfirmDelete,
                        onCheckedChange = { store.setV3Setting("slide_del", it) },
                    )
                    CompactSettingsToggleRow(
                        title = "Peringatan merah hapus permanen",
                        subtitle = "Tampilkan kotak peringatan warna error pada langkah konfirmasi akhir",
                        checked = store.permanentDeleteWarning,
                        onCheckedChange = { store.setV3Setting("perm_warn", it) },
                    )
                }
            }
        }

        item { SectionHead("Buka dengan… (Open With)") }
        item {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(st.cardCorner)) {
                Column(Modifier.padding(st.cardPad), verticalArrangement = Arrangement.spacedBy(st.rowSpacing)) {
                    CompactSettingsToggleRow(
                        title = "Mode lanjutan Buka dengan…",
                        subtitle = "Aktifkan cari, filter kategori, tekan lama (Default/Pin/Geser/Sembunyikan/Info)",
                        checked = store.openWithAdvancedActions,
                        onCheckedChange = { store.setV3Setting("openwith_adv", it) },
                    )
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth().testTag("settings_reset_openwith_btn"),
                        onClick = {
                            OpenWithPrefs.resetAll(ctx)
                            skinStatus = true to "Urutan, pin, sembunyi & default Buka dengan… berhasil direset"
                        },
                    ) {
                        Box(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text("Reset Alat Tersembunyi, Urutan & Default", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        item { SectionHead("Notifikasi, Antrean Tugas & Mesin") }
        item {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(st.cardCorner)) {
                Column(Modifier.padding(st.cardPad), verticalArrangement = Arrangement.spacedBy(st.rowSpacing)) {
                    Text("Mode notifikasi", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("island" to "Island", "snackbar" to "Snackbar", "dialog" to "Dialog", "toast" to "Toast", "off" to "Mati").forEach { (id, lbl) ->
                            val sel = store.notifMode == id
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(CircleShape)
                                    .background(if (sel) t.accent else t.palette.variant.copy(alpha = 0.5f))
                                    .pressable { store.setV3Setting("notif_mode", id) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(lbl, color = if (sel) t.onAccent else t.palette.text, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                            }
                        }
                    }
                    Text("Durasi notifikasi: ${store.notifDurationSec} detik", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = store.notifDurationSec.toFloat(),
                        onValueChange = { store.setV3Setting("notif_dur", it.roundToInt()) },
                        valueRange = 1f..8f,
                    )
                    CompactSettingsToggleRow(
                        title = "Loader melingkar & badge % di Top Bar",
                        subtitle = "Tampilkan progres tugas berjalan di header; ketuk untuk membuka Antrean",
                        checked = store.showTopBarTaskLoader,
                        onCheckedChange = { store.setV3Setting("task_loader", it) },
                    )
                    CompactSettingsToggleRow(
                        title = "Izinkan Sembunyikan (Minimize proses)",
                        subtitle = "Tampilkan tombol Sembunyikan pada dialog progres salin/pindah/ekstrak/kompres",
                        checked = store.allowMinimizeTasks,
                        onCheckedChange = { store.setV3Setting("allow_min_task", it) },
                    )
                    CompactSettingsToggleRow(
                        title = "Mesin File Cepat (Paralel)",
                        subtitle = "Percepat pemindaian ukuran folder, pencarian & transfer multi-file",
                        checked = store.fastEngineParallel,
                        onCheckedChange = { store.setV3Setting("fast_engine", it) },
                    )
                    CompactSettingsToggleRow(
                        title = "Pilihan tujuan tambahan",
                        subtitle = "Tampilkan tombol 'Ke panel ini' & 'Pilih tujuan…' di dialog Ekstrak, Salin, Pindah & Arsip",
                        checked = store.extraDestPicker,
                        onCheckedChange = { store.setV3Setting("extra_dest", it) },
                    )
                    CompactSettingsToggleRow(
                        title = "Notifikasi operasi gagal",
                        subtitle = "Kirim notifikasi & simpan log detail bila operasi file gagal (dialog tampil jika diblokir)",
                        checked = store.notifyOpFailure,
                        onCheckedChange = { store.setV3Setting("notify_fail", it) },
                    )
                    CompactSettingsToggleRow(
                        title = "Terapkan skin otomatis",
                        subtitle = "Langsung pasang skin ZIP saat dibuka/dibagikan dari luar; jika mati tampilkan konfirmasi",
                        checked = store.autoApplySkin,
                        onCheckedChange = { store.setV3Setting("auto_apply_skin", it) },
                    )
                }
            }
        }

        item { SectionHead("Kustomisasi Dialog & Glass UI") }
        item {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(st.cardCorner)) {
                Column(Modifier.padding(st.cardPad), verticalArrangement = Arrangement.spacedBy(st.rowSpacing)) {
                    Text("Mode Kaca Permukaan", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            Triple("glass", "Glass", "glass"),
                            Triple("solid", "Solid", "solid"),
                            Triple("translucent", "Translucent", "transparent"),
                        ).forEach { (id, lbl, surfaceSlug) ->
                            val sel = store.uiGlassMode == id
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(CircleShape)
                                    .background(if (sel) t.accent else t.palette.variant.copy(alpha = 0.5f))
                                    .pressable {
                                        store.setV3Setting("glass_mode", id)
                                        store.run("/surface $surfaceSlug")
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(lbl, color = if (sel) t.onAccent else t.palette.text, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                    Text("Opasitas latar dialog: ${(store.dialogBgOpacity * 100).roundToInt()}%", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = store.dialogBgOpacity,
                        onValueChange = { store.setV3Setting("dlg_bg_op", it) },
                        valueRange = 0.70f..1.0f,
                    )
                    Text("Opasitas scrim belakang: ${(store.dialogScrimOpacity * 100).roundToInt()}%", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = store.dialogScrimOpacity,
                        onValueChange = { store.setV3Setting("dlg_scrim_op", it) },
                        valueRange = 0.15f..0.85f,
                    )
                    Text("Radius sudut dialog: ${store.dialogCornerRadius} dp", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = store.dialogCornerRadius.toFloat(),
                        onValueChange = { store.setV3Setting("dlg_radius", it.roundToInt()) },
                        valueRange = 6f..28f,
                    )
                    CompactSettingsToggleRow(
                        title = "Border tipis pada dialog",
                        subtitle = "Tambahkan garis tepi halus agar kontras di atas latar kaca gelap",
                        checked = store.dialogFineBorder,
                        onCheckedChange = { store.setV3Setting("dlg_border", it) },
                    )
                }
            }
        }

        item { SectionHead("Compact Mode (UI Sistem & Non-Direktori)") }
        item {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(st.cardCorner)) {
                Column(Modifier.padding(st.cardPad), verticalArrangement = Arrangement.spacedBy(st.rowSpacing)) {
                    CompactSettingsToggleRow(
                        title = "Master Compact Mode",
                        subtitle = "Aktifkan atau nonaktifkan seluruh area UI sistem sekaligus",
                        checked = featureSettings.compactUiMaster,
                        onCheckedChange = onSetCompactUiMaster,
                    )
                    CompactSettingsToggleRow(
                        title = "Compact Navigation Drawer",
                        subtitle = "Perkecil lebar, padding, ikon & tinggi item sidebar",
                        checked = featureSettings.compactDrawer,
                        onCheckedChange = onSetCompactDrawer,
                        indented = true,
                    )
                    CompactSettingsToggleRow(
                        title = "Compact Menus & Popups",
                        subtitle = "Rapatkan jarak & font menu, dropdown serta popup aksi",
                        checked = featureSettings.compactMenusPopups,
                        onCheckedChange = onSetCompactMenusPopups,
                        indented = true,
                    )
                    CompactSettingsToggleRow(
                        title = "Compact Dialogs & Bottom Sheets",
                        subtitle = "Kurangi margin, padding & jarak antar elemen dialog/sheet",
                        checked = featureSettings.compactDialogsSheets,
                        onCheckedChange = onSetCompactDialogsSheets,
                        indented = true,
                    )
                    CompactSettingsToggleRow(
                        title = "Compact Top Bar & Tabs",
                        subtitle = "Dimensi header & tab panel lebih ramping tanpa potong area sentuh",
                        checked = featureSettings.compactTopBarTabs,
                        onCheckedChange = onSetCompactTopBarTabs,
                        indented = true,
                    )
                    CompactSettingsToggleRow(
                        title = "Compact Bottom Batch Tools",
                        subtitle = "Rampingkan toolbar bawah, batch tools & mini audio",
                        checked = featureSettings.compactBottomBatchTools,
                        onCheckedChange = onSetCompactBottomBatchTools,
                        indented = true,
                    )
                    CompactSettingsToggleRow(
                        title = "Compact Settings List",
                        subtitle = "Rapatkan grup kategori, kartu & baris pengaturan",
                        checked = featureSettings.compactSettingsList,
                        onCheckedChange = onSetCompactSettingsList,
                        indented = true,
                    )
                }
            }
        }

        item { SectionHead("Ukuran Font & Kepadatan (Custom)") }
        item {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(st.cardCorner)) {
                Column(Modifier.padding(st.cardPad), verticalArrangement = Arrangement.spacedBy(st.rowSpacing)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(false to "Default (Santai)", true to "Padat (MT Style)").forEach { (compact, lbl) ->
                            val sel = densityConfig.compactMode == compact
                            Box(
                                Modifier.weight(1f).height(42.dp).clip(CircleShape)
                                    .background(if (sel) t.accent else t.palette.variant.copy(alpha = 0.5f))
                                    .pressable {
                                        onSetCompactPreset(compact)
                                        store.run("/density ${if (compact) "compact" else "comfortable"}")
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(lbl, color = if (sel) t.onAccent else t.palette.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Ukuran font daftar: ${"%.1f".format(densityConfig.rowTextSp)} sp",
                            color = t.palette.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            PresetChip("-", false) { onSetRowTextSp(densityConfig.rowTextSp - 0.5f) }
                            PresetChip("+", false) { onSetRowTextSp(densityConfig.rowTextSp + 0.5f) }
                        }
                    }
                    Slider(
                        value = densityConfig.rowTextSp,
                        onValueChange = onSetRowTextSp,
                        valueRange = 8.5f..22f,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(10f to "10 sp", 11.5f to "11.5 sp", 13f to "13 sp", 15.5f to "15.5 sp", 18f to "18 sp")) { (spVal, lbl) ->
                            PresetChip(lbl, kotlin.math.abs(densityConfig.rowTextSp - spVal) < 0.3f) {
                                onSetRowTextSp(spVal)
                            }
                        }
                    }

                    val curScale = store.textScale ?: 1f
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Skala font UI & dialog: ${(curScale * 100).roundToInt()}%",
                            color = t.palette.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        PresetChip("100%", store.textScale == null || kotlin.math.abs(curScale - 1f) < 0.02f) {
                            store.setCustomTextScale(null)
                        }
                    }
                    Slider(
                        value = curScale,
                        onValueChange = { store.setCustomTextScale(it) },
                        valueRange = 0.80f..1.45f,
                    )

                    Text("Padding baris: ${densityConfig.rowPaddingDp} dp", color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = densityConfig.rowPaddingDp.toFloat(),
                        onValueChange = { onSetRowPaddingDp(it.roundToInt()) },
                        valueRange = 1f..14f,
                    )

                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Hitung isi folder di daftar", color = t.palette.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Text("Menampilkan jumlah item di dalam tiap folder", color = t.palette.muted, fontSize = 10.sp)
                        }
                        Switch(checked = densityConfig.showFolderCounts, onCheckedChange = onSetShowFolderCounts)
                    }
                }
            }
        }

        item { SectionHead("Paket Cepat (${NxRegistry.packs.size})") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NxRegistry.packs) { pk ->
                    PresetChip(pk.label, false) { store.run("/${pk.id}") }
                }
            }
        }

        item { SectionHead("Galeri Tema (${ThemePacks.size})") }
        items(ThemePacks.chunked(2)) { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { pack ->
                    ThemeCard(
                        pack = pack,
                        selected = pack.id == store.themeId,
                        dark = t.isDark,
                        onClick = { store.run("/theme ${pack.id.slug}") },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        item { SectionHead("Permukaan Kartu (Surface)") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SurfaceStyle.entries.toList()) { s ->
                    PresetChip(s.label, t.surface == s) { store.run("/surface ${s.slug}") }
                }
            }
        }

        item { SectionHead("Gaya Tab Navigasi") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TabStyle.entries.toList()) { s ->
                    PresetChip(s.label, t.tab == s) { store.run("/tab ${s.slug}") }
                }
            }
        }

        item { SectionHead("Sudut & Font") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CornerStyle.entries.toList()) { c ->
                    PresetChip(c.label, t.corner == c) { store.run("/corner ${c.slug}") }
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FontStyleId.entries.toList()) { f ->
                    PresetChip(f.label, store.font == f) { store.run("/font ${f.slug}") }
                }
            }
        }

        item { SectionHead("Latar Belakang & Foto") }
        item {
            GlassSurface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(st.cardCorner),
                onClick = { store.setV3Setting("sync_wallpaper", !store.syncWithWallpaper) },
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Checkbox(
                        checked = store.syncWithWallpaper,
                        onCheckedChange = { store.setV3Setting("sync_wallpaper", it) },
                        modifier = Modifier.testTag("sync_wallpaper_checkbox"),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Samakan dengan Wallpaper",
                            color = t.palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                        Text(
                            if (store.syncWithWallpaper) {
                                "Aktif — latar otomatis mengikuti wallpaper aktif (pilihan manual dinonaktifkan sementara)"
                            } else {
                                "Sinkronkan latar aplikasi dengan foto wallpaper atau wallpaper skin aktif"
                            },
                            color = t.palette.muted,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BgKind.entries.toList()) { b ->
                    PresetChip(b.label, t.bg == b && !store.syncWithWallpaper) {
                        if (store.syncWithWallpaper) {
                            skinStatus = true to "Nonaktifkan centang \"Samakan dengan Wallpaper\" untuk memilih latar manual"
                        } else if (b == BgKind.PHOTO && store.bgImagePath == null) {
                            pickPhoto()
                        } else {
                            store.run("/bg ${b.slug}")
                        }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("Pilih Foto Latar", onClick = pickPhoto, modifier = Modifier.weight(1f), tonal = true)
                if (store.bgImagePath != null) {
                    GlassSurface(onClick = { store.clearBackground() }) {
                        Box(Modifier.height(52.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus foto latar", tint = t.palette.text)
                        }
                    }
                }
            }
        }

        item { SectionHead("Animasi Loader (${LoaderKind.entries.size})") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(LoaderKind.entries.toList()) { k ->
                    GlassSurface(
                        Modifier.size(width = 112.dp, height = 88.dp),
                        strong = t.loader == k,
                        onClick = { store.run("/loader ${k.slug}") },
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            NxLoader(k, size = 34.dp)
                            Text(
                                k.label,
                                color = if (t.loader == k) t.accent else t.palette.muted,
                                fontWeight = if (t.loader == k) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        item { SectionHead("Gerak & Transparansi") }
        item {
            GlassSurface(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(MotionLevel.PREMIUM to "Premium", MotionLevel.CALM to "Tenang", MotionLevel.OFF to "Mati").forEach { (lv, lbl) ->
                            val sel = store.motion == lv
                            Box(
                                Modifier.weight(1f).height(40.dp).clip(CircleShape)
                                    .background(if (sel) t.accent else t.palette.variant.copy(alpha = 0.5f))
                                    .pressable { store.run("/motion ${lv.name.lowercase()}") },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(lbl, color = if (sel) t.onAccent else t.palette.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Animasi latar", color = t.palette.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Switch(checked = store.animatedBg, onCheckedChange = { store.run("/animbg ${if (it) "on" else "off"}") })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Label tab navigasi", color = t.palette.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Switch(checked = store.navLabels, onCheckedChange = { store.run("/labels ${if (it) "on" else "off"}") })
                    }
                    Text("Transparansi kaca: ${(store.cardAlpha * 100).roundToInt()}%", color = t.palette.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = store.cardAlpha,
                        onValueChange = { store.run("/alpha ${(it * 100).roundToInt()}%") },
                        valueRange = 0.15f..0.95f,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactSettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    indented: Boolean = false,
) {
    val t = Nx.tokens
    val st = NxCompact.tokens.settings
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = if (indented) st.indentStart else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 6.dp)) {
            Text(
                title,
                color = t.palette.text,
                fontSize = st.titleSp,
                fontWeight = if (indented) FontWeight.Medium else FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                color = t.palette.muted,
                fontSize = st.subSp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.scale(st.switchScale),
        )
    }
}

@Composable
private fun SectionHead(text: String) {
    val st = NxCompact.tokens.settings
    Text(
        text,
        color = Nx.tokens.palette.text,
        fontWeight = FontWeight.ExtraBold,
        fontSize = st.sectionHeadSp,
        modifier = Modifier.padding(start = 4.dp, top = st.sectionHeadTopPad),
    )
}

@Composable
private fun PresetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val t = Nx.tokens
    val st = NxCompact.tokens.settings
    GlassSurface(
        onClick = onClick,
        strong = selected,
        shape = CircleShape,
        modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
        Box(Modifier.height(st.chipHeight).padding(horizontal = st.chipPadH), contentAlignment = Alignment.Center) {
            Text(
                label,
                color = if (selected) t.accent else t.palette.text,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = st.chipSp,
            )
        }
    }
}

@Composable
private fun ThemeCard(pack: ThemePack, selected: Boolean, dark: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = Nx.tokens
    val p = if (dark) pack.dark else pack.light
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .background(t.palette.surface.copy(alpha = t.cardAlpha.coerceAtLeast(0.45f)))
            .border(if (selected) 2.dp else 1.dp, if (selected) t.accent else Color.White.copy(alpha = 0.25f), shape)
            .pressable(onClick = onClick)
            .padding(8.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(14.dp)).drawBehind {
                drawRect(p.bg)
                fun blob(c: Color, x: Float, y: Float, r: Float) = drawCircle(
                    Brush.radialGradient(listOf(c, Color.Transparent), Offset(x, y), r), r, Offset(x, y),
                )
                blob(p.mesh1, size.width * 0.15f, size.height * 0.1f, size.width * 0.6f)
                blob(p.mesh2, size.width * 0.9f, size.height * 0.3f, size.width * 0.6f)
                blob(p.mesh3, size.width * 0.4f, size.height, size.width * 0.7f)
                val pillH = size.height * 0.28f
                drawRoundRect(Color.White.copy(alpha = 0.42f), Offset(size.width * 0.08f, size.height - pillH - 7f), Size(size.width * 0.84f, pillH), CornerRadius(pillH))
                drawRoundRect(pack.accent, Offset(size.width * 0.12f, size.height - pillH - 7f + pillH * 0.25f), Size(size.width * 0.2f, pillH * 0.5f), CornerRadius(pillH))
            },
        ) {
            if (selected) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Aktif",
                    tint = pack.accent,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp),
                )
            }
        }
        Text(pack.name, color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
        Text(pack.tagline, color = t.palette.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp))
    }
}
