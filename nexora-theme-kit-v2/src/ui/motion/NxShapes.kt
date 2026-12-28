package com.nexoracloud.app.ui.motion

import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Bentuk vektor bersama (dipakai loader & NxMotion). Titik pusat = (0,0), ukuran = s. */
internal fun nxHeartPath(s: Float): Path = Path().apply {
    moveTo(0f, -0.18f * s)
    cubicTo(0f, -0.5f * s, 0.5f * s, -0.5f * s, 0.5f * s, -0.15f * s)
    cubicTo(0.5f * s, 0.15f * s, 0.2f * s, 0.3f * s, 0f, 0.5f * s)
    cubicTo(-0.2f * s, 0.3f * s, -0.5f * s, 0.15f * s, -0.5f * s, -0.15f * s)
    cubicTo(-0.5f * s, -0.5f * s, 0f, -0.5f * s, 0f, -0.18f * s)
    close()
}

internal fun nxStarPath(s: Float, points: Int, innerRatio: Float): Path = Path().apply {
    val ro = 0.5f * s
    val ri = ro * innerRatio
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 1) ri else ro
        val a = (-PI / 2 + i * PI / points).toFloat()
        val x = cos(a) * r
        val y = sin(a) * r
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

internal fun nxDropPath(s: Float): Path = Path().apply {
    moveTo(0f, -0.5f * s)
    cubicTo(0.1f * s, -0.3f * s, 0.4f * s, 0f, 0.4f * s, 0.2f * s)
    cubicTo(0.4f * s, 0.42f * s, 0.2f * s, 0.5f * s, 0f, 0.5f * s)
    cubicTo(-0.2f * s, 0.5f * s, -0.4f * s, 0.42f * s, -0.4f * s, 0.2f * s)
    cubicTo(-0.4f * s, 0f, -0.1f * s, -0.3f * s, 0f, -0.5f * s)
    close()
}

internal fun nxPetalPath(s: Float): Path = Path().apply {
    moveTo(0f, -0.5f * s)
    cubicTo(0.4f * s, -0.3f * s, 0.4f * s, 0.3f * s, 0f, 0.5f * s)
    cubicTo(-0.4f * s, 0.3f * s, -0.4f * s, -0.3f * s, 0f, -0.5f * s)
    close()
}

internal fun nxTrianglePath(s: Float): Path = Path().apply {
    moveTo(0f, -0.5f * s); lineTo(0.5f * s, 0.4f * s); lineTo(-0.5f * s, 0.4f * s); close()
}
