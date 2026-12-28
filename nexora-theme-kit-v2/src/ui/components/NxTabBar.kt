package com.nexoracloud.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoracloud.app.ui.presets.TabStyle
import com.nexoracloud.app.ui.theme.MotionLevel
import com.nexoracloud.app.ui.theme.Nx

data class NxTabItem(val label: String, val icon: ImageVector)

/**
 * Bar navigasi universal. Gayanya mengikuti TabStyle (/tab ...). Tidak ada logika bisnis di sini:
 * kirim daftar item + indeks terpilih + callback.
 */
@Composable
fun NxTabBar(
    items: List<NxTabItem>,
    selectedIndex: Int,
    showLabels: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val select: (Int) -> Unit = { i ->
        if (i != selectedIndex) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onSelect(i)
    }
    when (Nx.tokens.tab) {
        TabStyle.GLASS_FLOAT -> GlassFloatBar(items, selectedIndex, showLabels, select, modifier)
        TabStyle.MATERIAL_YOU -> MaterialYouBar(items, selectedIndex, showLabels, select, modifier)
        TabStyle.THREE_D -> KeyBar(true, items, selectedIndex, showLabels, select, modifier)
        TabStyle.NEUMORPH -> KeyBar(false, items, selectedIndex, showLabels, select, modifier)
        TabStyle.UNDERLINE -> LineBar(LineKind.BOTTOM, items, selectedIndex, showLabels, select, modifier)
        TabStyle.TOP_LINE -> LineBar(LineKind.TOP, items, selectedIndex, showLabels, select, modifier)
        TabStyle.NEON -> LineBar(LineKind.NEON, items, selectedIndex, showLabels, select, modifier)
        TabStyle.DOCK -> DockBar(items, selectedIndex, select, modifier)
        TabStyle.ISLAND -> IslandBar(items, selectedIndex, showLabels, select, modifier)
        TabStyle.SEGMENTED -> SegmentedBar(items, selectedIndex, showLabels, select, modifier)
        TabStyle.INK -> FlatBar(true, items, selectedIndex, showLabels, select, modifier)
        TabStyle.CLASSIC -> FlatBar(false, items, selectedIndex, showLabels, select, modifier)
    }
}

@Composable
private fun IconLabel(
    item: NxTabItem,
    selected: Boolean,
    showLabel: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    labelSize: Int = 11,
    upper: Boolean = false,
    lift: Dp = 0.dp,
) {
    val off = Nx.tokens.motion == MotionLevel.OFF
    val scale by animateFloatAsState(if (selected) 1.16f else 1f, nxSpring(off, 0.5f, 450f), label = "scale")
    val dy by animateDpAsState(if (selected) lift else 0.dp, nxSpring(off), label = "lift")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(
            item.icon, item.label, tint = tint,
            modifier = Modifier.size(24.dp).offset(y = dy).graphicsLayer { scaleX = scale; scaleY = scale },
        )
        if (showLabel) {
            Text(
                if (upper) item.label.uppercase() else item.label, color = tint, fontSize = labelSize.sp, maxLines = 1,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}

/* ---------------------------------------------------------------- glass-float (asli Nexora) */
@Composable
private fun GlassFloatBar(items: List<NxTabItem>, selected: Int, showLabels: Boolean, onSelect: (Int) -> Unit, modifier: Modifier) {
    val t = Nx.tokens
    val off = t.motion == MotionLevel.OFF
    GlassSurface(modifier.fillMaxWidth().widthIn(max = 460.dp).height(68.dp), shape = CircleShape, strong = true) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(6.dp)) {
            val itemW: Dp = maxWidth / items.size
            val x by animateDpAsState(itemW * selected, nxSpring(off), label = "indicator")
            Box(
                Modifier.offset { IntOffset(x.roundToPx(), 0) }.width(itemW).fillMaxHeight().clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(t.accent.copy(alpha = if (t.isDark) 0.34f else 0.26f), t.accent.copy(alpha = 0.12f))))
                    .border(1.dp, t.accent.copy(alpha = 0.28f), CircleShape),
            )
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly) {
                items.forEachIndexed { i, item ->
                    val tint by animateColorAsState(if (i == selected) t.accent else t.palette.muted, label = "tint")
                    IconLabel(item, i == selected, showLabels, tint, Modifier.weight(1f).fillMaxHeight().clip(CircleShape).pressable { onSelect(i) })
                }
            }
        }
    }
}

/* ---------------------------------------------------------------- material you */
@Composable
private fun MaterialYouBar(items: List<NxTabItem>, selected: Int, showLabels: Boolean, onSelect: (Int) -> Unit, modifier: Modifier) {
    val t = Nx.tokens
    val off = t.motion == MotionLevel.OFF
    Row(
        modifier.fillMaxWidth().background(lerp(t.palette.surface, t.accent, 0.08f)).padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        items.forEachIndexed { i, item ->
            val sel = i == selected
            val w by animateDpAsState(if (sel) 64.dp else 36.dp, nxSpring(off), label = "pillW")
            val a by animateFloatAsState(if (sel) 0.26f else 0f, label = "pillA")
            val tint by animateColorAsState(if (sel) t.palette.text else t.palette.muted, label = "tint")
            Column(Modifier.weight(1f).pressable { onSelect(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width(w).height(32.dp).clip(RoundedCornerShape(16.dp)).background(t.accent.copy(alpha = a)), contentAlignment = Alignment.Center) {
                    Icon(item.icon, item.label, tint = if (sel) t.accent else t.palette.muted, modifier = Modifier.size(24.dp))
                }
                if (showLabels) {
                    Spacer(Modifier.height(4.dp))
                    Text(item.label, color = tint, fontSize = 12.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

/* ---------------------------------------------------------------- 3D keys & neumorph */
@Composable
private fun KeyBar(threeD: Boolean, items: List<NxTabItem>, selected: Int, showLabels: Boolean, onSelect: (Int) -> Unit, modifier: Modifier) {
    val t = Nx.tokens
    val off = t.motion == MotionLevel.OFF
    val tray = RoundedCornerShape(if (threeD) 22.dp else 28.dp)
    val trayMod = if (threeD) Modifier.clip(tray).background(t.palette.variant)
    else Modifier.shadow(10.dp, tray, clip = false, ambientColor = Color.Black.copy(0.25f), spotColor = Color.Black.copy(0.3f)).clip(tray).background(t.palette.variant)
    Row(modifier.fillMaxWidth().then(trayMod).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, item ->
            val sel = i == selected
            val tint by animateColorAsState(if (sel) t.accent else t.palette.muted, label = "tint")
            val depth by animateDpAsState(if (sel) 1.dp else 6.dp, nxSpring(off), label = "depth")
            val keyShape = RoundedCornerShape(18.dp)
            Box(Modifier.weight(1f).height(64.dp).pressable { onSelect(i) }) {
                if (threeD) {
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(58.dp).clip(keyShape).background(t.palette.text.copy(alpha = 0.25f)))
                    Box(
                        Modifier.align(Alignment.TopCenter).offset(y = 6.dp - depth).fillMaxWidth().height(58.dp).clip(keyShape)
                            .background(if (sel) lerp(t.palette.surface, t.accent, 0.18f) else t.palette.surface),
                        contentAlignment = Alignment.Center,
                    ) { IconLabel(item, sel, showLabels, tint) }
                } else {
                    val faceMod = if (sel) Modifier.clip(keyShape).background(t.palette.variant)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.20f), Color.Transparent)))
                    else Modifier.shadow(5.dp, keyShape, clip = false, ambientColor = Color.Black.copy(0.25f), spotColor = Color.Black.copy(0.3f))
                        .clip(keyShape).background(t.palette.variant).border(1.dp, Color.White.copy(alpha = if (t.isDark) 0.08f else 0.6f), keyShape)
                    Box(Modifier.align(Alignment.Center).fillMaxWidth().height(56.dp).then(faceMod), contentAlignment = Alignment.Center) {
                        IconLabel(item, sel, showLabels, tint)
                    }
                }
            }
        }
    }
}

/* ---------------------------------------------------------------- underline / top-line / neon */
private enum class LineKind { BOTTOM, TOP, NEON }

@Composable
private fun LineBar(kind: LineKind, items: List<NxTabItem>, selected: Int, showLabels: Boolean, onSelect: (Int) -> Unit, modifier: Modifier) {
    val t = Nx.tokens
    val off = t.motion == MotionLevel.OFF
    val neonShape = RoundedCornerShape(18.dp)
    val frame = if (kind == LineKind.NEON)
        Modifier.shadow(12.dp, neonShape, clip = false, ambientColor = t.accent, spotColor = t.accent).clip(neonShape)
            .background(t.palette.variant.copy(alpha = 0.88f)).border(1.dp, t.accent.copy(alpha = 0.7f), neonShape)
    else Modifier.background(t.palette.surface.copy(alpha = 0.92f))
    BoxWithConstraints(modifier.fillMaxWidth().height(64.dp).then(frame)) {
        val itemW: Dp = maxWidth / items.size
        val x by animateDpAsState(itemW * selected, nxSpring(off, 0.7f, 320f), label = "line")
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { i, item ->
                val tint by animateColorAsState(if (i == selected) t.accent else t.palette.muted, label = "tint")
                IconLabel(item, i == selected, showLabels, tint, Modifier.weight(1f).fillMaxHeight().pressable { onSelect(i) })
            }
        }
        val glow = if (kind == LineKind.NEON) Modifier.shadow(6.dp, CircleShape, clip = false, ambientColor = t.accent, spotColor = t.accent) else Modifier
        Box(
            Modifier.align(if (kind == LineKind.TOP) Alignment.TopStart else Alignment.BottomStart)
                .offset { IntOffset(x.roundToPx(), 0) }.width(itemW).height(3.dp)
                .padding(horizontal = itemW * 0.22f).then(glow).background(t.accent, RoundedCornerShape(3.dp)),
        )
    }
}

/* ---------------------------------------------------------------- dock */
@Composable
private fun DockBar(items: List<NxTabItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    val t = Nx.tokens
    val off = t.motion == MotionLevel.OFF
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        GlassSurface(shape = RoundedCornerShape(26.dp), strong = true) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEachIndexed { i, item ->
                    val sel = i == selected
                    val lift by animateDpAsState(if (sel) (-10).dp else 0.dp, nxSpring(off), label = "lift")
                    val sc by animateFloatAsState(if (sel) 1.28f else 1f, nxSpring(off, 0.5f, 450f), label = "sc")
                    val tint by animateColorAsState(if (sel) t.accent else t.palette.muted, label = "tint")
                    Box(Modifier.size(54.dp).pressable { onSelect(i) }, contentAlignment = Alignment.Center) {
                        Icon(item.icon, item.label, tint = tint, modifier = Modifier.size(26.dp).offset(y = lift).graphicsLayer { scaleX = sc; scaleY = sc })
                        if (sel) Box(Modifier.align(Alignment.BottomCenter).size(5.dp).clip(CircleShape).background(t.accent))
                    }
                }
            }
        }
    }
}

/* ---------------------------------------------------------------- island */
@Composable
private fun IslandBar(items: List<NxTabItem>, selected: Int, showLabels: Boolean, onSelect: (Int) -> Unit, modifier: Modifier) {
    val t = Nx.tokens
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.shadow(12.dp, CircleShape, clip = false).clip(CircleShape).background(Color(0xFF0B0B10)).padding(6.dp).animateContentSize(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items.forEachIndexed { i, item ->
                val sel = i == selected
                val bg by animateColorAsState(if (sel) t.accent else Color.Transparent, label = "bg")
                val fg = if (sel) t.onAccent else Color.White.copy(alpha = 0.66f)
                Row(
                    Modifier.height(46.dp).clip(CircleShape).background(bg).pressable { onSelect(i) }
                        .padding(horizontal = if (sel) 18.dp else 14.dp).animateContentSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(item.icon, item.label, tint = fg, modifier = Modifier.size(22.dp))
                    if (sel && showLabels) {
                        Spacer(Modifier.width(8.dp))
                        Text(item.label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

/* ---------------------------------------------------------------- segmented */
@Composable
private fun SegmentedBar(items: List<NxTabItem>, selected: Int, showLabels: Boolean, onSelect: (Int) -> Unit, modifier: Modifier) {
    val t = Nx.tokens
    val off = t.motion == MotionLevel.OFF
    val shape = RoundedCornerShape(14.dp)
    BoxWithConstraints(modifier.fillMaxWidth().widthIn(max = 520.dp).height(44.dp).clip(shape).background(t.palette.variant.copy(alpha = 0.95f)).padding(3.dp)) {
        val itemW: Dp = maxWidth / items.size
        val x by animateDpAsState(itemW * selected, nxSpring(off, 0.7f, 360f), label = "thumb")
        Box(
            Modifier.offset { IntOffset(x.roundToPx(), 0) }.width(itemW).fillMaxHeight()
                .shadow(2.dp, RoundedCornerShape(11.dp), clip = false).clip(RoundedCornerShape(11.dp)).background(t.palette.surface),
        )
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { i, item ->
                val tint by animateColorAsState(if (i == selected) t.palette.text else t.palette.muted, label = "tint")
                Row(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(11.dp)).pressable { onSelect(i) },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(item.icon, item.label, tint = tint, modifier = Modifier.size(18.dp))
                    if (showLabels) {
                        Spacer(Modifier.width(6.dp))
                        Text(item.label, color = tint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

/* ---------------------------------------------------------------- ink (gaya Mori) & classic */
@Composable
private fun FlatBar(ink: Boolean, items: List<NxTabItem>, selected: Int, showLabels: Boolean, onSelect: (Int) -> Unit, modifier: Modifier) {
    val t = Nx.tokens
    Column(modifier.fillMaxWidth().background(if (ink) t.palette.bg else t.palette.surface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(t.palette.text.copy(alpha = 0.12f)))
        Row(Modifier.fillMaxWidth().height(if (ink) 62.dp else 60.dp).padding(vertical = 4.dp)) {
            items.forEachIndexed { i, item ->
                val sel = i == selected
                val tint by animateColorAsState(
                    if (sel) (if (ink) t.palette.text else t.accent) else t.palette.muted, label = "tint",
                )
                IconLabel(
                    item, sel, showLabels && (ink || sel), tint, Modifier.weight(1f).fillMaxHeight().pressable { onSelect(i) },
                    labelSize = if (ink) 10 else 11, upper = ink, lift = if (ink) (-2).dp else 0.dp,
                )
            }
        }
    }
}
