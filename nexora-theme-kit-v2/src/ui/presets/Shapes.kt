package com.nexoracloud.app.ui.presets

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexoracloud.app.ui.theme.Nx

/** Bentuk kartu mengikuti CornerStyle terpilih. [base] = radius tema (dipakai ROUND/SQUIRCLE). */
@Composable
fun nxShape(base: Dp = Nx.tokens.radius): Shape = when (Nx.tokens.corner) {
    CornerStyle.ROUND -> RoundedCornerShape(base)
    CornerStyle.SQUIRCLE -> RoundedCornerShape(base * 1.3f)
    CornerStyle.PILL -> RoundedCornerShape(36.dp)
    CornerStyle.CUT -> CutCornerShape(14.dp)
    CornerStyle.SHARP -> RoundedCornerShape(4.dp)
    CornerStyle.MODERN -> RoundedCornerShape(10.dp)
    CornerStyle.SOFT -> RoundedCornerShape(20.dp)
}

/** Radius besar (dp) untuk komponen yang butuh angka, mis. bentuk grup item. */
@Composable
fun nxCornerDp(): Dp {
    val t = Nx.tokens
    return when (t.corner) {
        CornerStyle.ROUND -> t.radius
        CornerStyle.SQUIRCLE -> t.radius * 1.3f
        CornerStyle.PILL -> 36.dp
        CornerStyle.CUT -> 6.dp
        CornerStyle.SHARP -> 4.dp
        CornerStyle.MODERN -> 10.dp
        CornerStyle.SOFT -> 20.dp
    }
}
