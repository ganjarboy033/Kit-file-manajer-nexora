package com.nexoracloud.app.ui.loaders

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexoracloud.app.ui.motion.nxHeartPath
import com.nexoracloud.app.ui.presets.LoaderKind
import com.nexoracloud.app.ui.theme.MotionLevel
import com.nexoracloud.app.ui.theme.Nx
import com.nexoracloud.app.ui.theme.metaFor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Loader animasi. Pakai: NxLoader()  (ikut pilihan /loader)  atau  NxLoader(LoaderKind.IG_RING, 56.dp).
 * Warna "gaya merek" hanya meniru nuansa, bukan logo. Saat motion OFF digambar statis (tetap terbaca).
 */
@Composable
fun NxLoader(
    kind: LoaderKind = Nx.tokens.loader,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    color: Color = Nx.tokens.accent,
    description: String = "Memuat",
) {
    val tk = Nx.tokens
    val period = when (kind) {
        LoaderKind.GOOGLE_DOTS -> 1000; LoaderKind.GOOGLE_SPINNER -> 1400; LoaderKind.IG_RING -> 1200
        LoaderKind.FB_SKELETON -> 1400; LoaderKind.YT_BAR -> 1400; LoaderKind.WA_TYPING -> 1200; LoaderKind.TG_ARC -> 900
        LoaderKind.SPOTIFY_EQ -> 1100; LoaderKind.TIKTOK_DOTS -> 1000; LoaderKind.IOS_TICKS -> 1000
        LoaderKind.PULSE_RING -> 1600; LoaderKind.ORBIT -> 1600; LoaderKind.GALAXY_SWIRL -> 1800
        LoaderKind.HEARTBEAT -> 1000; LoaderKind.FRUIT_BOUNCE -> 900; LoaderKind.WAVE_DOTS -> 1200
    }
    val inf = rememberInfiniteTransition(label = "nxloader")
    val anim by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(period, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val t = if (tk.motion == MotionLevel.OFF) 0.3f else anim
    val w = when (kind) {
        LoaderKind.YT_BAR -> size * 5f; LoaderKind.FB_SKELETON -> size * 5.5f; LoaderKind.WA_TYPING -> size * 1.3f
        LoaderKind.GOOGLE_DOTS, LoaderKind.SPOTIFY_EQ, LoaderKind.WAVE_DOTS, LoaderKind.FRUIT_BOUNCE -> size * 1.4f
        else -> size
    }
    val h = if (kind == LoaderKind.YT_BAR) 4.dp else if (kind == LoaderKind.WA_TYPING) size * 0.7f else size
    val text = tk.palette.text
    val fruits = remember(tk.pack.id) { metaFor(tk.pack.id).fruits.ifEmpty { listOf("\uD83C\uDF53", "\uD83C\uDF4A", "\uD83C\uDF47") } }
    val paint = remember { android.graphics.Paint().apply { isAntiAlias = true } }
    Canvas(modifier.size(w, h).semantics { contentDescription = description }) {
        drawLoader(kind, t, color, text, tk.palette.mesh1, fruits, paint)
    }
}

private fun bump(t: Float, i: Int, step: Float): Float {
    val k = ((t - i * step) % 1f + 1f) % 1f
    return if (k < 0.5f) sin(k * 2f * PI.toFloat()).coerceAtLeast(0f) else 0f
}

private fun DrawScope.drawLoader(kind: LoaderKind, t: Float, color: Color, text: Color, mesh1: Color, fruits: List<String>, paint: android.graphics.Paint) {
    val w = size.width
    val h = size.height
    val s = minOf(w, h)
    val c = Offset(w / 2f, h / 2f)
    val tau = (2 * PI).toFloat()
    when (kind) {
        LoaderKind.GOOGLE_DOTS -> {
            val cols = listOf(Color(0xFF4285F4), Color(0xFFEA4335), Color(0xFFFBBC05), Color(0xFF34A853))
            val r = s * 0.11f
            cols.forEachIndexed { i, col ->
                val x = w * (0.18f + i * 0.215f)
                drawCircle(col, r, Offset(x, h * 0.62f - bump(t, i, 0.12f) * s * 0.34f))
            }
        }
        LoaderKind.GOOGLE_SPINNER -> {
            val cols = listOf(Color(0xFF4285F4), Color(0xFFEA4335), Color(0xFFFBBC05), Color(0xFF34A853))
            val sweep = 20f + 250f * abs(sin(t * PI.toFloat()))
            val w0 = s * 0.1f
            rotate(t * 720f, c) {
                drawArc(cols[(t * 4).toInt() % 4], 0f, sweep, false, Offset(w0, w0), Size(s - 2 * w0, s - 2 * w0), style = Stroke(w0, cap = StrokeCap.Round))
            }
        }
        LoaderKind.IG_RING -> {
            val cols = listOf(Color(0xFFFEDA75), Color(0xFFFA7E1E), Color(0xFFD62976), Color(0xFF962FBF), Color(0xFF4F5BD5), Color(0xFFFEDA75))
            val sw = s * 0.1f
            rotate(t * 360f, c) { drawCircle(Brush.sweepGradient(cols, c), s / 2f - sw / 2f, c, style = Stroke(sw)) }
        }
        LoaderKind.FB_SKELETON -> {
            val a = text.copy(alpha = 0.08f)
            val b = text.copy(alpha = 0.17f)
            val shift = t * w * 2f
            val br = Brush.linearGradient(listOf(a, b, a), Offset(shift - w, 0f), Offset(shift, 0f))
            drawCircle(br, h / 2f, Offset(h / 2f, h / 2f))
            val x0 = h + 12f
            drawRoundRect(br, Offset(x0, h * 0.28f), Size(w - x0, 12f), CornerRadius(6f))
            drawRoundRect(br, Offset(x0, h * 0.28f + 26f), Size((w - x0) * 0.62f, 12f), CornerRadius(6f))
        }
        LoaderKind.YT_BAR -> {
            drawRoundRect(text.copy(alpha = 0.12f), Offset.Zero, size, CornerRadius(h / 2f))
            clipRect {
                drawRoundRect(Color(0xFFFF0033), Offset((-0.4f + 1.5f * t) * w, 0f), Size(w * 0.38f, h), CornerRadius(h / 2f))
            }
        }
        LoaderKind.WA_TYPING -> {
            drawRoundRect(text.copy(alpha = 0.09f), Offset.Zero, size, CornerRadius(h * 0.5f))
            for (i in 0..2) {
                val k = ((t - i * 0.15f) % 1f + 1f) % 1f
                val a = if (k < 0.5f) 0.35f + 0.65f * sin(k * 2f * PI.toFloat()) else 0.35f
                drawCircle(text.copy(alpha = a.coerceIn(0f, 1f)), h * 0.12f, Offset(w * (0.27f + i * 0.23f), h / 2f - (a - 0.35f) * h * 0.2f))
            }
        }
        LoaderKind.TG_ARC -> {
            val sw = s * 0.08f
            val tl = Offset(sw, sw)
            val sz = Size(s - 2 * sw, s - 2 * sw)
            drawArc(Color(0xFF2AABEE).copy(alpha = 0.22f), 0f, 360f, false, tl, sz, style = Stroke(sw))
            rotate(t * 360f, c) { drawArc(Color(0xFF2AABEE), 0f, 90f, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round)) }
        }
        LoaderKind.SPOTIFY_EQ -> {
            val bw = w * 0.14f
            for (i in 0..3) {
                val hh = h * (0.2f + 0.8f * abs(sin((t * (1f + i * 0.15f) + i * 0.22f) * PI.toFloat())))
                drawRoundRect(Color(0xFF1DB954), Offset(w * 0.1f + i * (bw + w * 0.07f), h - hh), Size(bw, hh), CornerRadius(bw / 3f))
            }
        }
        LoaderKind.TIKTOK_DOTS -> {
            val r = s * 0.15f
            val d = s * 0.3f * sin(t * tau)
            drawCircle(Color(0xFF25F4EE), r * (1f + 0.15f * cos(t * tau)), Offset(c.x - d / 2f - r * 0.2f, c.y))
            drawCircle(Color(0xFFFE2C55), r * (1f - 0.15f * cos(t * tau)), Offset(c.x + d / 2f + r * 0.2f, c.y))
        }
        LoaderKind.IOS_TICKS -> {
            for (i in 0 until 12) {
                val fade = (((i / 12f) - t) % 1f + 1f) % 1f
                val a = (1f - fade).coerceIn(0.15f, 1f)
                rotate(i * 30f, c) {
                    drawLine(text.copy(alpha = a), Offset(c.x, s * 0.04f), Offset(c.x, s * 0.28f), strokeWidth = s * 0.07f, cap = StrokeCap.Round)
                }
            }
        }
        LoaderKind.PULSE_RING -> {
            for (i in 0..1) {
                val u = (t + i * 0.5f) % 1f
                drawCircle(color.copy(alpha = (1f - u).coerceIn(0f, 1f)), s / 2f * (0.2f + 0.8f * u), c, style = Stroke(s * 0.06f))
            }
            drawCircle(color, s * 0.11f, c)
        }
        LoaderKind.ORBIT -> {
            drawCircle(text.copy(alpha = 0.22f), s * 0.42f, c, style = Stroke(1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))))
            drawCircle(color, s * 0.1f, c)
            val a = t * tau
            drawCircle(color.copy(alpha = 0.3f), s * 0.11f, Offset(c.x + cos(a) * s * 0.42f, c.y + sin(a) * s * 0.42f))
            drawCircle(mesh1.copy(alpha = 1f), s * 0.06f, Offset(c.x + cos(a) * s * 0.42f, c.y + sin(a) * s * 0.42f))
        }
        LoaderKind.GALAXY_SWIRL -> {
            val sw = s * 0.12f
            val g1 = Brush.sweepGradient(listOf(Color.Transparent, mesh1.copy(alpha = 0.95f), color, Color.Transparent), c)
            rotate(t * 360f, c) { drawCircle(g1, s * 0.4f, c, style = Stroke(sw, cap = StrokeCap.Round)) }
            val g2 = Brush.sweepGradient(listOf(Color.Transparent, color, Color.Transparent), c)
            rotate(-t * 720f, c) { drawCircle(g2, s * 0.22f, c, style = Stroke(sw * 0.7f, cap = StrokeCap.Round)) }
        }
        LoaderKind.HEARTBEAT -> {
            val k = t
            val beat = when { k < 0.15f -> 1f + 0.25f * (k / 0.15f); k < 0.3f -> 1.25f - 0.25f * ((k - 0.15f) / 0.15f)
                k < 0.45f -> 1f + 0.15f * ((k - 0.3f) / 0.15f); k < 0.6f -> 1.15f - 0.15f * ((k - 0.45f) / 0.15f); else -> 1f }
            withTransform({ translate(c.x, c.y); scale(beat, beat, Offset.Zero) }) {
                drawPath(nxHeartPath(s * 0.8f), Color(0xFFFF4D79))
            }
        }
        LoaderKind.FRUIT_BOUNCE -> {
            for (i in 0..2) {
                val k = ((t - i * 0.17f) % 1f + 1f) % 1f
                val up = if (k < 0.7f) sin(k / 0.7f * PI.toFloat()) else 0f
                drawIntoCanvas { cv ->
                    paint.textSize = s * 0.5f
                    cv.nativeCanvas.drawText(fruits[i % fruits.size], w * (0.1f + i * 0.3f), h * 0.75f - up * h * 0.45f, paint)
                }
            }
        }
        LoaderKind.WAVE_DOTS -> {
            for (i in 0..4) {
                drawCircle(color, s * 0.07f, Offset(w * (0.14f + i * 0.18f), h * 0.6f - bump(t, i, 0.08f) * s * 0.3f))
            }
        }
    }
}
