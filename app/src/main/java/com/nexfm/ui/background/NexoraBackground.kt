package com.nexfm.ui.background

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.nexfm.ui.components.MeshBackground
import com.nexfm.ui.presets.BgKind
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.metaFor
import java.io.File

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
        val skinWall = t.skin?.wallpaperFile?.takeIf { it.isFile }
        val customWall = t.bgImagePath?.takeIf { File(it).isFile }
        when {
            t.syncWithWallpaper && (customWall != null || skinWall != null) -> {
                val effectivePath = customWall ?: skinWall!!.absolutePath
                val effectiveOpacity = t.wallpaperOpacity.coerceIn(0.05f, 0.90f)
                val dim = if (customWall != null) t.bgDim else (1f - effectiveOpacity).coerceIn(0.12f, 0.92f)
                val blur = if (customWall != null) t.bgBlurDp else 0
                PhotoBackground(effectivePath, dim, blur)
            }
            t.useSkinWallpaper && skinWall != null -> {
                val effectiveOpacity = t.wallpaperOpacity.coerceIn(0.05f, 0.85f)
                val dim = (1f - effectiveOpacity).coerceIn(0.15f, 0.92f)
                PhotoBackground(skinWall.absolutePath, dim, 0)
            }
            else -> {
                when (kind) {
                    BgKind.PHOTO ->
                        if (customWall != null) PhotoBackground(customWall, t.bgDim, t.bgBlurDp) else MeshBackground()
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
    }
}
