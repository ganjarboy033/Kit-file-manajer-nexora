package com.nexfm

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowRightAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.NxCompact
import kotlin.math.roundToInt

@Composable
fun MiniAudioCard(modifier: Modifier = Modifier) {
    val st by Audio.state.collectAsStateWithLifecycle()
    if (!st.visible) return

    val t = Nx.tokens
    val b = NxCompact.tokens.bottomBar
    var ox by remember { mutableFloatStateOf(0f) }
    var oy by remember { mutableFloatStateOf(0f) }

    GlassSurface(
        modifier = modifier
            .offset { IntOffset(ox.roundToInt(), oy.roundToInt()) }
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    ox += drag.x
                    oy += drag.y
                }
            },
        shape = CircleShape,
        strong = true,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = b.miniAudioPadH, vertical = b.miniAudioPadV),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (b.compact) 0.dp else 2.dp),
        ) {
            Box(
                modifier = Modifier
                    .padding(start = if (b.compact) 2.dp else 4.dp)
                    .size(b.miniAudioThumb)
                    .clip(CircleShape)
                    .background(t.accent.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = t.accent, modifier = Modifier.size(b.miniAudioIcon))
            }
            Text(
                text = st.title,
                color = t.palette.text,
                fontSize = b.miniAudioTitleSp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = if (b.compact) 90.dp else 110.dp)
                    .padding(horizontal = if (b.compact) 4.dp else 6.dp),
            )
            IconButton(onClick = { Audio.skip(-1) }) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Sebelumnya", tint = t.palette.text, modifier = Modifier.size(b.miniAudioIcon))
            }
            IconButton(onClick = { Audio.toggle() }) {
                Icon(
                    if (st.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (st.playing) "Jeda" else "Putar",
                    tint = t.accent,
                    modifier = Modifier.size(b.miniAudioIcon + 2.dp),
                )
            }
            IconButton(onClick = { Audio.skip(1) }) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Berikutnya", tint = t.palette.text, modifier = Modifier.size(b.miniAudioIcon))
            }
            IconButton(onClick = { Audio.cycleLoop() }) {
                val loopIcon = when (st.loop) {
                    1 -> Icons.Rounded.RepeatOne
                    2 -> Icons.AutoMirrored.Rounded.ArrowRightAlt
                    else -> Icons.Rounded.Repeat
                }
                Icon(loopIcon, contentDescription = "Mode ulang", tint = t.palette.muted, modifier = Modifier.size(b.miniAudioIcon - 2.dp))
            }
            IconButton(onClick = { Audio.stop() }) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup pemutar", tint = t.palette.muted, modifier = Modifier.size(b.miniAudioIcon - 2.dp))
            }
        }
    }
}
