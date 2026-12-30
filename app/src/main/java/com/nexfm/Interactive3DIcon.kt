package com.nexfm

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun Interactive3DAppIcon(
    modifier: Modifier = Modifier,
    iconResId: Int = R.drawable.launcher_black,
    size: Dp = 104.dp,
    contentDescription: String = "GZ Manager 3D Icon",
) {
    val t = Nx.tokens
    val scope = rememberCoroutineScope()
    var targetRotX by remember { mutableFloatStateOf(0f) }
    var targetRotY by remember { mutableFloatStateOf(0f) }
    val spinAnim = remember { Animatable(0f) }

    val rotX by animateFloatAsState(
        targetValue = targetRotX,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "rotX",
    )
    val rotY by animateFloatAsState(
        targetValue = targetRotY + spinAnim.value,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "rotY",
    )

    // Specular gloss offset is inversely proportional to tilt
    val glossOffsetX = (-rotY * 1.4f).coerceIn(-40f, 40f)
    val glossOffsetY = (rotX * 1.4f).coerceIn(-40f, 40f)

    Box(
        modifier = modifier
            .size(size)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        scope.launch {
                            spinAnim.snapTo(0f)
                            spinAnim.animateTo(
                                targetValue = 360f,
                                animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                            )
                            spinAnim.snapTo(0f)
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        targetRotX = 0f
                        targetRotY = 0f
                    },
                    onDragCancel = {
                        targetRotX = 0f
                        targetRotY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        targetRotY = (targetRotY + dragAmount.x * 0.42f).coerceIn(-38f, 38f)
                        targetRotX = (targetRotX - dragAmount.y * 0.42f).coerceIn(-38f, 38f)
                    },
                )
            }
            .graphicsLayer {
                rotationX = rotX
                rotationY = rotY
                cameraDistance = 14f * density
                shadowElevation = (12.dp + (rotX.coerceAtLeast(0f) * 0.4f).dp).toPx()
                shape = RoundedCornerShape(26.dp)
                clip = false
            },
        contentAlignment = Alignment.Center,
    ) {
        // Glowing Ambient Back-Drop
        Box(
            modifier = Modifier
                .size(size * 0.95f)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            t.accent.copy(alpha = 0.45f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        // Main Icon Image
        Image(
            painter = painterResource(id = iconResId),
            contentDescription = contentDescription,
            modifier = Modifier
                .size(size * 0.92f)
                .clip(RoundedCornerShape(22.dp)),
        )

        // Dynamic Specular Highlight (bergerak berlawanan arah kemiringan)
        Box(
            modifier = Modifier
                .size(size * 0.45f)
                .offset { IntOffset(glossOffsetX.roundToInt(), glossOffsetY.roundToInt()) }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.42f),
                            Color.White.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
    }
}
