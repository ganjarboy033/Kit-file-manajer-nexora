package com.nexoracloud.app.ui.motion

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.nexoracloud.app.ui.presets.MotionClip
import com.nexoracloud.app.ui.theme.MotionLevel
import com.nexoracloud.app.ui.theme.Nx
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.hypot
import kotlin.math.pow

/**
 * NxMotion v1: format animasi vektor SEDERHANA mirip Lottie (bukan pemutar Lottie sungguhan, tidak membaca file After Effects).
 * Berkas: assets/lottie/<nama>.json (salin dari folder lottie/ kit ini). Spesifikasi: docs/NXMOTION_FORMAT.md.
 * Perlu animasi Lottie asli? Pakai library lottie-compose terpisah; NxMotion tetap dipakai untuk 12 animasi bawaan yang ringan.
 */
class NxProp(val const: Float?, val keys: List<Pair<Float, Float>>?) {
    fun at(t: Float, ease: String, fallback: Float): Float {
        if (const != null) return const
        val k = keys ?: return fallback
        if (k.isEmpty()) return fallback
        if (t <= k.first().first) return k.first().second
        if (t >= k.last().first) return k.last().second
        for (i in 0 until k.size - 1) {
            val (t0, v0) = k[i]
            val (t1, v1) = k[i + 1]
            if (t in t0..t1) return v0 + (v1 - v0) * applyEase(ease, (t - t0) / maxOf(1f, t1 - t0))
        }
        return k.last().second
    }
}

class NxLayer(
    val shape: String, val fill: String?, val strokeColor: String?, val stroke: Float, val size: Float, val radius: Float,
    val aspect: Float?, val points: Int, val delay: Float, val ease: String?,
    val x: NxProp, val y: NxProp, val scale: NxProp, val rotate: NxProp, val opacity: NxProp, val trim: NxProp,
)

class NxMotionClip(val w: Float, val h: Float, val durMs: Float, val loop: Boolean, val ease: String, val layers: List<NxLayer>)

internal fun applyEase(name: String, u: Float): Float = when (name) {
    "linear" -> u
    "in" -> u * u * u
    "inOut" -> if (u < 0.5f) 4f * u * u * u else 1f - (-2f * u + 2f).pow(3) / 2f
    "outBack" -> { val c1 = 1.70158f; val c3 = c1 + 1f; 1f + c3 * (u - 1f).pow(3) + c1 * (u - 1f).pow(2) }
    "outBounce" -> {
        val n = 7.5625f; val d = 2.75f
        when {
            u < 1f / d -> n * u * u
            u < 2f / d -> { val v = u - 1.5f / d; n * v * v + 0.75f }
            u < 2.5f / d -> { val v = u - 2.25f / d; n * v * v + 0.9375f }
            else -> { val v = u - 2.625f / d; n * v * v + 0.984375f }
        }
    }
    else -> 1f - (1f - u).pow(3) // out
}

object NxMotion {
    private fun prop(o: JSONObject, key: String): NxProp {
        val v = o.opt(key) ?: return NxProp(null, null)
        return when (v) {
            is Number -> NxProp(v.toFloat(), null)
            is JSONArray -> NxProp(null, List(v.length()) { i -> val p = v.getJSONArray(i); p.getDouble(0).toFloat() to p.getDouble(1).toFloat() })
            else -> NxProp(null, null)
        }
    }

    fun parse(json: String): NxMotionClip {
        val o = JSONObject(json)
        val arr = o.getJSONArray("layers")
        val layers = List(arr.length()) { i ->
            val l = arr.getJSONObject(i)
            NxLayer(
                shape = l.optString("shape", "circle"), fill = l.optString("fill").ifEmpty { null },
                strokeColor = l.optString("stroke_color").ifEmpty { null }, stroke = l.optDouble("stroke", 2.0).toFloat(),
                size = l.optDouble("size", 20.0).toFloat(), radius = l.optDouble("radius", 0.0).toFloat(),
                aspect = if (l.has("aspect")) l.getDouble("aspect").toFloat() else null, points = l.optInt("points", 5),
                delay = l.optDouble("delay", 0.0).toFloat(), ease = l.optString("ease").ifEmpty { null },
                x = if (l.has("x")) prop(l, "x") else NxProp(50f, null), y = if (l.has("y")) prop(l, "y") else NxProp(50f, null),
                scale = if (l.has("scale")) prop(l, "scale") else NxProp(1f, null),
                rotate = if (l.has("rotate")) prop(l, "rotate") else NxProp(0f, null),
                opacity = if (l.has("opacity")) prop(l, "opacity") else NxProp(1f, null),
                trim = if (l.has("trim")) prop(l, "trim") else NxProp(1f, null),
            )
        }
        return NxMotionClip(o.optDouble("w", 100.0).toFloat(), o.optDouble("h", 100.0).toFloat(), o.optDouble("dur", 1000.0).toFloat(),
            o.optBoolean("loop", false), o.optString("ease", "out"), layers)
    }

    fun fromAsset(context: Context, name: String): NxMotionClip =
        parse(context.assets.open("lottie/$name.json").bufferedReader().use { it.readText() })

    fun fromAsset(context: Context, clip: MotionClip): NxMotionClip = fromAsset(context, clip.slug)
}

@Composable
fun NxMotionPlayer(
    clip: NxMotionClip,
    modifier: Modifier = Modifier,
    loop: Boolean = clip.loop,
    speed: Float = 1f,
    description: String = "Animasi",
    onEnd: () -> Unit = {},
) {
    val tk = Nx.tokens
    val still = tk.motion == MotionLevel.OFF
    val elapsed = remember(clip) { mutableStateOf(0f) }
    LaunchedEffect(clip, loop, speed, still) {
        if (still) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            elapsed.value += (now - last) * speed
            last = now
            if (!loop && elapsed.value >= clip.durMs) { elapsed.value = clip.durMs; onEnd(); break }
        }
    }
    val p = tk.palette
    val colors = mapOf("accent" to tk.accent, "text" to p.text, "muted" to p.muted, "c1" to p.mesh1, "c2" to p.mesh2, "c3" to p.mesh3)
    Canvas(modifier.semantics { contentDescription = description }) {
        val t = when {
            still -> if (loop) clip.durMs * 0.5f else clip.durMs
            loop -> elapsed.value % clip.durMs
            else -> minOf(elapsed.value, clip.durMs)
        }
        val s = size.width / clip.w
        clip.layers.forEach { drawLayer(it, t, clip, s, colors) }
    }
}

private fun parseColor(v: String?, colors: Map<String, Color>, fallback: Color): Color {
    if (v == null) return fallback
    colors[v]?.let { return it }
    return runCatching { Color(android.graphics.Color.parseColor(v)) }.getOrDefault(fallback)
}

private val LINES: Map<String, List<List<Pair<Float, Float>>>> = mapOf(
    "check" to listOf(listOf(-0.3f to 0.02f, -0.08f to 0.24f, 0.32f to -0.2f)),
    "cross" to listOf(listOf(-0.28f to -0.28f, 0.28f to 0.28f), listOf(0.28f to -0.28f, -0.28f to 0.28f)),
    "arrow" to listOf(listOf(0f to 0.4f, 0f to -0.4f), listOf(-0.25f to -0.15f, 0f to -0.4f, 0.25f to -0.15f)),
)

private fun DrawScope.drawLayer(l: NxLayer, tAll: Float, clip: NxMotionClip, S: Float, colors: Map<String, Color>) {
    val t = tAll - l.delay
    if (t < 0f) return
    val ease = l.ease ?: clip.ease
    val x = l.x.at(t, ease, 50f)
    val y = l.y.at(t, ease, 50f)
    val sc = l.scale.at(t, ease, 1f)
    val rot = l.rotate.at(t, ease, 0f)
    val op = l.opacity.at(t, ease, 1f).coerceIn(0f, 1f)
    val trim = l.trim.at(t, ease, 1f).coerceIn(0f, 1f)
    if (op <= 0f || sc == 0f) return
    val size = l.size * S
    val r = size / 2f
    val fill = parseColor(l.fill, colors, Color.Gray)
    val strokeCol = parseColor(l.strokeColor ?: l.fill, colors, Color.Gray)
    withTransform({ translate(x * S, y * S); rotate(rot, Offset.Zero); scale(sc, sc, Offset.Zero) }) {
        when (l.shape) {
            "circle" -> drawCircle(fill, r, Offset.Zero, alpha = op)
            "ring" -> drawCircle(strokeCol, r, Offset.Zero, alpha = op, style = Stroke(l.stroke * S))
            "rect", "round" -> {
                val hh = size * (l.aspect ?: if (l.shape == "rect") 0.6f else 1f)
                drawRoundRect(fill, Offset(-r, -hh / 2f), Size(size, hh), CornerRadius(l.radius * S), alpha = op)
            }
            "star" -> drawPath(nxStarPath(size, l.points, 0.44f), fill, alpha = op)
            "sparkle" -> drawPath(nxStarPath(size, 4, 0.24f), fill, alpha = op)
            "heart" -> drawPath(nxHeartPath(size), fill, alpha = op)
            "drop" -> drawPath(nxDropPath(size), fill, alpha = op)
            "petal" -> drawPath(nxPetalPath(size), fill, alpha = op)
            "triangle" -> drawPath(nxTrianglePath(size), fill, alpha = op)
            "check", "cross", "arrow" -> {
                val lines = LINES[l.shape].orEmpty()
                val lens = lines.map { ln -> ln.zipWithNext().sumOf { (a, b) -> hypot((b.first - a.first).toDouble(), (b.second - a.second).toDouble()) }.toFloat() }
                var rem = lens.sum() * trim
                lines.forEachIndexed { idx, ln ->
                    if (rem <= 0f) return@forEachIndexed
                    val frac = minOf(1f, rem / lens[idx])
                    rem -= lens[idx]
                    val path = Path()
                    var left = lens[idx] * frac
                    path.moveTo(ln[0].first * size, ln[0].second * size)
                    for (i in 0 until ln.size - 1) {
                        val a = ln[i]; val b = ln[i + 1]
                        val d = hypot((b.first - a.first).toDouble(), (b.second - a.second).toDouble()).toFloat()
                        val k = if (d <= 0f) 1f else minOf(1f, left / d)
                        path.lineTo((a.first + (b.first - a.first) * k) * size, (a.second + (b.second - a.second) * k) * size)
                        left -= d
                        if (left <= 0f) break
                    }
                    drawPath(path, strokeCol, alpha = op, style = Stroke(l.stroke * S, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}
