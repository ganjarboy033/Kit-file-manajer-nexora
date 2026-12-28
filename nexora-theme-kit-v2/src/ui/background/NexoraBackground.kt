package com.nexoracloud.app.ui.background

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.nexoracloud.app.ui.components.MeshBackground
import com.nexoracloud.app.ui.presets.BgKind
import com.nexoracloud.app.ui.theme.Nx
import com.nexoracloud.app.ui.theme.metaFor

/**
 * Latar universal. Ganti MeshBackground() di root dengan ini:
 *   NexoraTheme(store) { Box(Modifier.fillMaxSize()) { NexoraBackground(); AppContent() } }
 * AUTO = ikut motif tema (mis. Kosmik -> galaxy, Nyi Roro Kidul -> ombak, Stroberi -> buah).
 */
@Composable
fun NexoraBackground(modifier: Modifier = Modifier) {
    val t = Nx.tokens
    val kind = if (t.bg == BgKind.AUTO) metaFor(t.pack.id).motif else t.bg
    Box(modifier.fillMaxSize()) {
        when (kind) {
            BgKind.PHOTO ->
                if (t.bgImagePath != null) PhotoBackground(t.bgImagePath, t.bgDim, t.bgBlurDp) else MeshBackground()
            BgKind.SOLID -> Box(Modifier.fillMaxSize().background(t.palette.bg))
            BgKind.GRADIENT -> Box(
                Modifier.fillMaxSize().background(Brush.linearGradient(listOf(t.palette.mesh1, t.palette.mesh2, t.palette.mesh3))),
            )
            BgKind.AUTO, BgKind.MESH -> MeshBackground()
            else -> {
                MeshBackground()
                ParticleLayer(kind)
            }
        }
    }
}
