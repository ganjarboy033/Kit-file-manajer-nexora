package com.nexfm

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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.nexfm.ui.theme.ThemePack
import com.nexfm.ui.theme.ThemePacks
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
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val t = Nx.tokens
    val st = NxCompact.tokens.settings
    val pickPhoto = rememberBackgroundPhotoPicker(store)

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
                        Text("Tampilan & Tema NexFM", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Text("${t.pack.name} · ${t.surface.label} · ${t.tab.label}", color = t.palette.muted, fontSize = 12.sp)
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BgKind.entries.toList()) { b ->
                    PresetChip(b.label, t.bg == b) {
                        if (b == BgKind.PHOTO && store.bgImagePath == null) pickPhoto()
                        else store.run("/bg ${b.slug}")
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
