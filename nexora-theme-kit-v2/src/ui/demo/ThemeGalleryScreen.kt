package com.nexoracloud.app.ui.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoracloud.app.ui.background.NexoraBackground
import com.nexoracloud.app.ui.command.NxCommandBar
import com.nexoracloud.app.ui.components.GlassSurface
import com.nexoracloud.app.ui.components.NxTabBar
import com.nexoracloud.app.ui.components.NxTabItem
import com.nexoracloud.app.ui.loaders.NxLoader
import com.nexoracloud.app.ui.presets.LoaderKind
import com.nexoracloud.app.ui.presets.SurfaceStyle
import com.nexoracloud.app.ui.presets.TabStyle
import com.nexoracloud.app.ui.theme.Nx
import com.nexoracloud.app.ui.theme.NxThemeStore
import com.nexoracloud.app.ui.theme.ThemePacks

/** Layar galeri untuk menguji semua tema/preset. Pasang di dalam NexoraTheme(store) { ... }. */
@Composable
fun ThemeGalleryScreen(store: NxThemeStore, onPickPhoto: () -> Unit = {}, modifier: Modifier = Modifier) {
    val t = Nx.tokens
    var tabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        NxTabItem("Foto", Icons.Rounded.PhotoLibrary), NxTabItem("Aman", Icons.Rounded.Lock),
        NxTabItem("Album", Icons.Rounded.Collections), NxTabItem("Cari", Icons.Rounded.Search),
    )
    Box(modifier) {
        NexoraBackground()
        LazyColumn(
            Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp, 24.dp, 16.dp, 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { NxCommandBar(store, onPickPhoto = onPickPhoto) }
            item { Header("Tema (${ThemePacks.size})") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ThemePacks) { p ->
                        GlassSurface(Modifier.width(150.dp), onClick = { store.run("/theme ${p.id.slug}") }) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(Modifier.size(20.dp).clip(CircleShape).background(p.accent))
                                Text(p.name, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(p.tagline, color = t.palette.muted, fontSize = 11.sp, maxLines = 2)
                            }
                        }
                    }
                }
            }
            item { Header("Surface") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SurfaceStyle.entries.toList()) { s -> Chip(s.label, t.surface == s) { store.run("/surface ${s.slug}") } }
                }
            }
            item { Header("Gaya tab") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TabStyle.entries.toList()) { s -> Chip(s.label, t.tab == s) { store.run("/tab ${s.slug}") } }
                }
            }
            item { Header("Loader") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(LoaderKind.entries.toList()) { k ->
                        GlassSurface(Modifier.width(120.dp), onClick = { store.run("/loader ${k.slug}") }) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                NxLoader(k, size = 40.dp)
                                Text(k.label, color = t.palette.muted, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
        NxTabBar(tabs, tabIndex, true, { tabIndex = it }, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
}

@Composable
private fun Header(text: String) {
    Text(text, color = Nx.tokens.palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val t = Nx.tokens
    GlassSurface(onClick = onClick, strong = selected) {
        Text(
            label, color = if (selected) t.accent else t.palette.text, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
