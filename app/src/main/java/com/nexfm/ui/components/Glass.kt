package com.nexfm.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import com.nexfm.ui.presets.SurfaceStyle
import com.nexfm.ui.presets.nxCornerDp
import com.nexfm.ui.presets.nxShape
import com.nexfm.ui.theme.Nx

/**
 * Permukaan kartu. Nama & parameter TIDAK berubah dari kit asli supaya semua screen lama otomatis
 * mengikuti SurfaceStyle + CornerStyle + level kaca. Gaya GLASS = persis implementasi asli
 * (translusen + kilau + tepi terang, bukan blur sungguhan agar ringan).
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = nxShape(),
    strong: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val t = Nx.tokens
    val p = t.palette
    val effectiveAlpha = when (t.surface) {
        SurfaceStyle.SOLID -> 1f
        SurfaceStyle.TRANSPARENT -> (t.cardAlpha * 0.42f).coerceIn(0.08f, 0.55f)
        else -> if (strong) (t.cardAlpha + 0.18f).coerceAtMost(0.96f) else t.cardAlpha
    }
    val a = effectiveAlpha
    val hi = if (t.isDark) 0.10f else 0.50f

    val styled: Modifier = when (t.surface) {
        SurfaceStyle.GLASS -> {
            val sheen = Brush.linearGradient(
                listOf(Color.White.copy(alpha = hi), Color.Transparent, Color.White.copy(alpha = if (t.isDark) 0.05f else 0.22f)),
            )
            val edge = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = if (t.isDark) 0.26f else 0.85f), Color.White.copy(alpha = if (t.isDark) 0.06f else 0.12f)),
            )
            modifier
                .shadow(8.dp, shape, clip = false, ambientColor = Color.Black.copy(0.10f), spotColor = Color.Black.copy(0.20f))
                .clip(shape).background(p.surface.copy(alpha = a)).background(sheen).border(1.dp, edge, shape)
        }
        SurfaceStyle.MATERIAL_YOU ->
            modifier.clip(shape).background(lerp(p.surface, t.accent, 0.10f).copy(alpha = (a + 0.3f).coerceAtMost(1f)))
        SurfaceStyle.FLAT ->
            modifier.clip(shape).background(p.surface.copy(alpha = (a + 0.25f).coerceAtMost(1f)))
        SurfaceStyle.NEUMORPH -> {
            val rim = Brush.linearGradient(listOf(Color.White.copy(alpha = if (t.isDark) 0.10f else 0.70f), Color.Transparent, Color.Black.copy(alpha = 0.14f)))
            modifier
                .shadow(10.dp, shape, clip = false, ambientColor = Color.Black.copy(0.25f), spotColor = Color.Black.copy(0.35f))
                .clip(shape).background(p.variant).border(1.dp, rim, shape)
        }
        SurfaceStyle.THREE_D -> modifier // dirender khusus di bawah (lapisan tepi tebal)
        SurfaceStyle.OUTLINE ->
            modifier.clip(shape).background(p.surface.copy(alpha = 0.10f)).border(1.5.dp, t.accent.copy(alpha = 0.65f), shape)
        SurfaceStyle.CLAY -> {
            val rim = Brush.linearGradient(listOf(Color.White.copy(alpha = if (t.isDark) 0.16f else 0.85f), Color.Transparent, t.accent.copy(alpha = 0.20f)))
            modifier
                .shadow(14.dp, shape, clip = false, ambientColor = t.accent.copy(0.30f), spotColor = t.accent.copy(0.40f))
                .clip(shape).background(p.surface).border(2.dp, rim, shape)
        }
        SurfaceStyle.TRANSPARENT ->
            modifier.clip(shape).background(p.surface.copy(alpha = 0.10f)).border(1.dp, Color.White.copy(alpha = 0.28f), shape)
        SurfaceStyle.SOLID ->
            modifier.shadow(2.dp, shape, clip = false).clip(shape).background(p.surface).border(1.dp, p.text.copy(alpha = 0.08f), shape)
        SurfaceStyle.NEON ->
            modifier
                .shadow(14.dp, shape, clip = false, ambientColor = t.accent, spotColor = t.accent)
                .clip(shape).background(p.variant.copy(alpha = 0.82f)).border(1.dp, t.accent, shape)
    }
    if (t.surface == SurfaceStyle.THREE_D) {
        // Tepi tebal: lapisan gelap digeser ke bawah, wajah kartu di atasnya (tenggelam saat ditekan oleh pressable).
        val depth = 6.dp
        val outer = modifier.padding(bottom = depth)
        Box(modifier = if (onClick != null) outer.pressable(onClick = onClick) else outer) {
            Box(Modifier.matchParentSize().offset(y = depth).clip(shape).background(p.text.copy(alpha = 0.22f)))
            Box(
                Modifier.clip(shape).background(p.surface)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = hi * 0.6f), Color.Transparent)))
                    .border(1.dp, Color.White.copy(alpha = if (t.isDark) 0.18f else 0.6f), shape),
                content = content,
            )
        }
        return
    }
    Box(
        modifier = if (onClick != null) styled.pressable(onClick = onClick) else styled,
        content = content,
    )
}

/** Bentuk item dalam grup: ujung atas/bawah besar, sisi dalam kecil (gaya Foto Lavender). */
@Composable
fun groupShape(index: Int, count: Int): Shape {
    val big = nxCornerDp()
    val small = 8.dp.coerceAtMost(big)
    val top = if (index == 0) big else small
    val bottom = if (index == count - 1) big else small
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

val PillShape: Shape = CircleShape
