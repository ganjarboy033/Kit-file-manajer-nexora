package com.nexfm

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

data class GzTooltipData(
    val title: String,
    val description: String,
    val altTitle: String? = null,
    val altDescription: String? = null,
)

class GzTooltipState {
    var activeTooltip by mutableStateOf<GzTooltipData?>(null)
    var isEnabled by mutableStateOf(true)

    fun show(data: GzTooltipData) {
        if (!isEnabled) return
        activeTooltip = data
    }

    fun dismiss() {
        activeTooltip = null
    }
}

val LocalGzTooltipState = compositionLocalOf { GzTooltipState() }

@Composable
fun GzTooltipHost(
    tooltipState: GzTooltipState = LocalGzTooltipState.current,
    content: @Composable () -> Unit,
) {
    val t = Nx.tokens
    Box(Modifier.fillMaxSize()) {
        content()

        AnimatedVisibility(
            visible = tooltipState.activeTooltip != null,
            enter = fadeIn() + scaleIn(initialScale = 0.92f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 72.dp),
        ) {
            val data = tooltipState.activeTooltip
            if (data != null) {
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .shadow(12.dp, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp)),
                    strong = true,
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(t.accent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = null,
                                tint = t.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                data.title,
                                color = t.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                            )
                            Text(
                                data.description,
                                color = t.palette.text,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                            )
                            if (data.altTitle != null && data.altDescription != null) {
                                Text(
                                    data.altTitle,
                                    color = t.palette.variant,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                                Text(
                                    data.altDescription,
                                    color = t.palette.muted,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

fun Modifier.gzTooltip(
    title: String,
    description: String,
    altTitle: String? = null,
    altDescription: String? = null,
    tooltipState: GzTooltipState,
    holdDurationMs: Long = 850L,
): Modifier = pointerInput(title, description, altTitle, altDescription, tooltipState.isEnabled) {
    if (!tooltipState.isEnabled) return@pointerInput
    val maxSlopPx = 14f * density
    coroutineScope {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val startPos = down.position
            var isShowing = false

            val job = launch {
                delay(holdDurationMs)
                if (!tooltipState.isEnabled) return@launch
                tooltipState.show(
                    GzTooltipData(
                        title = title,
                        description = description,
                        altTitle = altTitle,
                        altDescription = altDescription,
                    ),
                )
                isShowing = true
            }

            try {
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val current = event.changes.firstOrNull { it.id == down.id }
                    if (current == null || !current.pressed) {
                        break
                    }
                    val moved = hypot(current.position.x - startPos.x, current.position.y - startPos.y)
                    if (moved > maxSlopPx) {
                        break
                    }
                }
            } finally {
                job.cancel()
                if (isShowing) tooltipState.dismiss()
            }
        }
    }
}
