package com.nexoracloud.app.ui.background

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import com.nexoracloud.app.ui.presets.BgKind
import com.nexoracloud.app.ui.theme.LocalNxTouch
import com.nexoracloud.app.ui.theme.MotionLevel
import com.nexoracloud.app.ui.theme.Nx
import com.nexoracloud.app.ui.theme.metaFor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Satu partikel deterministik; posisi dihitung dari waktu sehingga tidak ada state per-frame. */
private class Pt(val fx: Float, val fy: Float, val s: Float, val sp: Float, val ph: Float, val amp: Float)

private fun makePts(n: Int, seed: Int): List<Pt> {
    val r = Random(seed)
    return List(n) { Pt(r.nextFloat(), r.nextFloat(), 0.6f + r.nextFloat() * 0.9f, 0.5f + r.nextFloat() * 0.9f, r.nextFloat() * 6.2832f, 8f + r.nextFloat() * 28f) }
}

private fun countFor(kind: BgKind): Int = when (kind) {
    BgKind.GALAXY -> 56; BgKind.PETALS -> 24; BgKind.RAIN -> 70; BgKind.SNOW -> 60; BgKind.FIREFLIES -> 26
    BgKind.ORBS -> 6; BgKind.HEARTS -> 16; BgKind.BUBBLES -> 20; BgKind.CLOUDS -> 6; BgKind.EMBERS -> 28; BgKind.FRUIT -> 14
    else -> 1
}

private fun frac(v: Float): Float = v - floor(v)

private fun repel(p: Offset, touch: Offset?, r: Float, power: Float): Offset {
    if (touch == null) return p
    val dx = p.x - touch.x
    val dy = p.y - touch.y
    val d2 = dx * dx + dy * dy
    if (d2 >= r * r || d2 < 0.01f) return p
    val d = sqrt(d2)
    val k = (1f - d / r) * power
    return Offset(p.x + dx / d * k, p.y + dy / d * k)
}

private class Env(
    val kind: BgKind, val pts: List<Pt>, val t: Float, val base: Color, val acc: Color, val bright: Float,
    val touch: Offset?, val fruits: List<String>, val paint: android.graphics.Paint, val dp: Float, val dark: Boolean,
)

/**
 * Lapisan partikel Canvas. Kecepatan/kecerahan mengikuti /speed dan /brightness; jari menolak partikel
 * (butuh NexoraTheme sebagai root, yang menyediakan LocalNxTouch). Berhenti total bila motion OFF atau animatedBg=false.
 */
@Composable
fun ParticleLayer(kind: BgKind, modifier: Modifier = Modifier) {
    val t = Nx.tokens
    val live = t.animatedBg && t.motion != MotionLevel.OFF
    val speed = t.bgSpeed * (if (t.motion == MotionLevel.CALM) 0.45f else 1f)
    val clock = remember { mutableStateOf(0f) }
    LaunchedEffect(live, speed) {
        if (!live) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            clock.value += (now - last) / 1_000_000_000f * speed
            last = now
        }
    }
    val touchState = LocalNxTouch.current
    val dp = LocalDensity.current.density
    val pts = remember(kind) { makePts(countFor(kind), kind.ordinal * 31 + 7) }
    val fruits = remember(t.pack.id) { metaFor(t.pack.id).fruits.ifEmpty { listOf("\uD83C\uDF53", "\uD83C\uDF4A", "\uD83C\uDF47") } }
    val paint = remember { android.graphics.Paint().apply { isAntiAlias = true } }
    val base = t.palette.text
    val acc = t.accent
    val bright = t.bgBrightness
    val dark = t.isDark

    Canvas(modifier.fillMaxSize()) {
        drawParticles(Env(kind, pts, clock.value, base, acc, bright, touchState.value, fruits, paint, dp, dark))
    }
}

private fun Color.a(alpha: Float): Color = copy(alpha = alpha.coerceIn(0f, 1f))

private fun DrawScope.drawParticles(e: Env) {
    val w = size.width
    val h = size.height
    val dp = e.dp
    val t = e.t
    val b = e.bright
    when (e.kind) {
        BgKind.GALAXY -> {
            val pos = e.pts.map { p ->
                repel(Offset(p.fx * w + sin(t * 0.15f + p.ph) * p.amp, p.fy * h + cos(t * 0.12f + p.ph) * p.amp), e.touch, 90f * dp, 3.2f * dp)
            }
            val maxD = 110f * dp
            for (i in pos.indices) for (j in i + 1 until pos.size) {
                val d = (pos[i] - pos[j]).getDistance()
                if (d < maxD) drawLine(e.base.a((1f - d / maxD) * 0.22f * b), pos[i], pos[j], strokeWidth = 0.8f * dp)
            }
            e.pts.forEachIndexed { i, p ->
                val al = 0.45f + sin(t * p.sp * 1.6f + p.ph) * 0.25f
                val r = (1.2f + p.s * 1.4f) * dp
                drawCircle(e.base.a(al * 0.15f * b), r * 2.5f, pos[i])
                drawCircle(e.base.a(al * 0.9f * b), r, pos[i])
            }
        }
        BgKind.PETALS, BgKind.SNOW, BgKind.RAIN -> {
            val rate = when (e.kind) { BgKind.RAIN -> 0.55f; BgKind.SNOW -> 0.035f; else -> 0.05f }
            e.pts.forEach { p ->
                val u = frac(p.fy + t * rate * p.sp)
                val y = -30f * dp + u * (h + 60f * dp)
                var x = p.fx * w + sin(t * 0.9f * p.sp + p.ph) * p.amp * (if (e.kind == BgKind.RAIN) 0f else 1f)
                x -= if (e.kind == BgKind.RAIN) u * 24f * dp else 0f
                val pos = repel(Offset(x, y), e.touch, 90f * dp, 2.6f * dp)
                when (e.kind) {
                    BgKind.RAIN -> drawLine(e.base.a(0.28f * b), pos, Offset(pos.x + 2f * dp, pos.y - (10f + p.s * 12f) * dp), strokeWidth = 1.3f * dp)
                    BgKind.SNOW -> drawCircle(e.base.a(0.6f * b), (1f + p.s * 1.6f) * dp, pos)
                    else -> {
                        val s = (5f + p.s * 6f) * dp
                        rotate(t * 40f * p.sp + p.ph * 57f, pivot = pos) {
                            drawOval(e.acc.a(0.45f * b), Offset(pos.x - s, pos.y - s * 0.55f), Size(s * 2f, s * 1.1f))
                        }
                    }
                }
            }
        }
        BgKind.HEARTS, BgKind.BUBBLES, BgKind.EMBERS, BgKind.FRUIT -> {
            e.pts.forEachIndexed { i, p ->
                val u = frac(p.fy + t * 0.04f * p.sp)
                val env = sin(u * PI.toFloat()).coerceAtLeast(0f)
                val y = h + 40f * dp - u * (h + 80f * dp)
                val pos = repel(Offset(p.fx * w + sin(t * 0.7f * p.sp + p.ph) * p.amp, y), e.touch, 95f * dp, 2.8f * dp)
                when (e.kind) {
                    BgKind.BUBBLES -> {
                        val r = (6f + p.s * 9f) * dp
                        drawCircle(e.base.a(0.5f * env * b), r, pos, style = Stroke(1.3f * dp))
                        drawCircle(e.base.a(0.35f * env * b), r * 0.2f, Offset(pos.x - r * 0.35f, pos.y - r * 0.35f))
                    }
                    BgKind.EMBERS -> {
                        val r = (2f + p.s * 3f) * dp
                        val flick = 0.7f + 0.3f * sin(t * 12f + p.ph)
                        drawCircle(
                            Brush.radialGradient(listOf(Color(0xFFFFF4D6), Color(0xFFFDBA74), Color(0xFFEA580C), Color.Transparent), pos, r * 3f),
                            r * 3f, pos, alpha = (env * flick * b).coerceIn(0f, 1f),
                        )
                    }
                    else -> {
                        val text = if (e.kind == BgKind.HEARTS) "\u2665" else e.fruits[i % e.fruits.size]
                        drawIntoCanvas { cv ->
                            e.paint.textSize = (16f + p.s * 14f) * dp
                            e.paint.color = (if (e.kind == BgKind.HEARTS) e.acc else Color.White).toArgb()
                            e.paint.alpha = ((if (e.kind == BgKind.HEARTS) 0.5f else 0.85f) * env * b * 255f).toInt().coerceIn(0, 255)
                            cv.nativeCanvas.drawText(text, pos.x, pos.y, e.paint)
                        }
                    }
                }
            }
        }
        BgKind.CLOUDS -> {
            val col = if (e.dark) Color.White.a(0.07f * b) else Color.White.a(0.55f * b)
            e.pts.forEach { p ->
                val x = (frac(p.fx + t * 0.012f * p.sp) * 1.5f - 0.25f) * w
                val y = p.fy * h * 0.55f
                val cw = (160f + p.s * 120f) * dp
                drawOval(col, Offset(x, y), Size(cw, cw * 0.28f))
                drawOval(col, Offset(x + cw * 0.2f, y - cw * 0.08f), Size(cw * 0.55f, cw * 0.28f))
                drawOval(col, Offset(x + cw * 0.45f, y + cw * 0.02f), Size(cw * 0.5f, cw * 0.22f))
            }
        }
        BgKind.WAVES -> {
            for (layer in 0..2) {
                val path = Path()
                path.moveTo(0f, h)
                var x = 0f
                val dir = if (layer % 2 == 0) 1f else -1f
                while (x <= w) {
                    path.lineTo(x, h * (0.72f + layer * 0.07f) + sin(x / (80f * dp) + t * 0.6f * dir + layer) * (14f + layer * 6f) * dp)
                    x += 12f * dp
                }
                path.lineTo(w, h)
                path.close()
                drawPath(path, (if (layer == 2) e.acc else e.base).a((0.07f + layer * 0.03f) * b))
            }
        }
        BgKind.ORBS -> e.pts.forEach { p ->
            val c = repel(Offset(p.fx * w + sin(t * 0.2f * p.sp + p.ph) * p.amp * 3f, p.fy * h + cos(t * 0.17f * p.sp + p.ph) * p.amp * 3f), e.touch, 140f * dp, 1.4f * dp)
            val r = (70f + p.s * 70f) * dp
            drawCircle(Brush.radialGradient(listOf(e.acc.a(0.20f * b), Color.Transparent), c, r), r, c)
        }
        BgKind.FIREFLIES -> e.pts.forEach { p ->
            val c = repel(
                Offset(p.fx * w + sin(t * 0.5f * p.sp + p.ph) * p.amp * 2f + sin(t * 1.3f + p.ph) * 8f * dp,
                    p.fy * h + cos(t * 0.4f * p.sp + p.ph) * p.amp * 2f), e.touch, 100f * dp, 2.2f * dp,
            )
            val glow = (sin(t * 1.5f * p.sp + p.ph) + 1f) / 2f
            val r = (2f + p.s * 2f) * 6f * dp
            drawCircle(Brush.radialGradient(listOf(Color(0xFFECF78C).a(0.85f * glow * b), Color.Transparent), c, r), r, c)
        }
        BgKind.SCALES -> {
            val stepX = 36f * dp
            val stepY = 18f * dp
            val rows = (h / stepY).toInt() + 2
            val cols = (w / stepX).toInt() + 2
            for (r in 0 until rows) for (c in 0 until cols) {
                val ox = if (r % 2 == 0) 0f else stepX / 2f
                val pulse = 0.6f + 0.4f * sin(t * 0.8f + (r + c) * 0.5f)
                drawArc(
                    e.acc.a(0.22f * pulse * b), 0f, 180f, false,
                    Offset(c * stepX + ox - stepX / 2f, r * stepY - stepX / 2f), Size(stepX, stepX), style = Stroke(1.2f * dp),
                )
            }
        }
        BgKind.BATIK -> {
            val step = 52f * dp
            val drift = (t * 3f * dp) % step
            val cols = (w / step).toInt() + 3
            val rows = (h / step).toInt() + 3
            for (r in -1 until rows) for (c in -1 until cols) {
                val cx = c * step + drift
                val cy = r * step + drift
                drawCircle(e.acc.a(0.26f * b), step * 0.34f, Offset(cx, cy), style = Stroke(1.4f * dp))
                val d = step * 0.5f
                val path = Path().apply {
                    moveTo(cx + d, cy + d - step * 0.14f); lineTo(cx + d + step * 0.14f, cy + d)
                    lineTo(cx + d, cy + d + step * 0.14f); lineTo(cx + d - step * 0.14f, cy + d); close()
                }
                drawPath(path, e.acc.a(0.18f * b))
            }
        }
        else -> Unit
    }
}
