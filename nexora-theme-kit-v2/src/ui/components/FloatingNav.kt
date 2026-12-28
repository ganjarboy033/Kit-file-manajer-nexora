package com.nexoracloud.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

enum class Tab(val label: String, val icon: ImageVector) {
    PHOTOS("Foto", Icons.Rounded.PhotoLibrary),
    SAFE("Aman", Icons.Rounded.Lock),
    ALBUMS("Album", Icons.Rounded.Collections),
    SEARCH("Cari", Icons.Rounded.Search),
}

/**
 * Navigasi bawah. Signature tidak berubah dari kit asli; tampilannya kini mengikuti TabStyle
 * (default glass-float = kapsul kaca melayang seperti sebelumnya). Untuk daftar tab sendiri pakai NxTabBar langsung.
 */
@Composable
fun FloatingNav(
    current: Tab,
    showLabels: Boolean,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = Tab.entries.map { NxTabItem(it.label, it.icon) }
    NxTabBar(items, current.ordinal, showLabels, { onSelect(Tab.entries[it]) }, modifier)
}
