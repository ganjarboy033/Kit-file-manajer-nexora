package com.nexfm

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.NxThemeStore
import java.io.File
import kotlin.math.roundToInt

/**
 * Dialog hapus aman dengan 2 lapis proteksi opsional (konfirmasi ganda + slide-to-confirm >= 92%)
 * untuk hapus permanen. Semua sakelar mengikuti konfigurasi di NxThemeStore.
 */
@Composable
fun SafeDeleteDialog(
    files: List<File>,
    inBin: Boolean,
    store: NxThemeStore,
    ops: Ops,
    onDismiss: () -> Unit,
) {
    val t = Nx.tokens
    val haptic = LocalHapticFeedback.current
    val totalCount = files.size
    val firstLabel = files.firstOrNull()?.name ?: "item terpilih"
    val summaryText = if (totalCount == 1) "\"$firstLabel\"" else "$totalCount item"
    val needDouble = store.doubleConfirmDelete
    val needSlide = store.slideToConfirmDelete
    val showRedWarn = store.permanentDeleteWarning

    // Langkah 1: Pilih Sampah / Permanen. Langkah 2: Konfirmasi Permanen (+ slide jika aktif).
    var stepTwo by remember { mutableStateOf(inBin && (needDouble || needSlide)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(t.scrim.copy(alpha = store.dialogScrimOpacity))
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(store.dialogCornerRadius.dp),
                color = t.palette.surface.copy(alpha = store.dialogBgOpacity),
                border = if (store.dialogFineBorder) {
                    BorderStroke(
                        1.dp,
                        if (stepTwo && showRedWarn) t.error.copy(alpha = 0.55f) else t.palette.text.copy(alpha = 0.14f),
                    )
                } else {
                    null
                },
            ) {
                AnimatedContent(
                    targetState = stepTwo,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "safe_delete_step",
                ) { isConfirmPermanent ->
                    if (!isConfirmPermanent) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (inBin) Icons.Rounded.DeleteForever else Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = if (inBin) t.error else t.accent,
                                    modifier = Modifier.size(24.dp),
                                )
                                Text(
                                    text = if (inBin) "Hapus Permanen" else "Konfirmasi Hapus",
                                    color = t.palette.text,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                )
                            }

                            Text(
                                text = if (inBin) {
                                    "Hapus permanen $summaryText dari Tempat Sampah?"
                                } else {
                                    "Pilih tindakan untuk $summaryText. Memindah ke Tempat Sampah jauh lebih aman dan dapat dipulihkan."
                                },
                                color = t.palette.muted,
                                fontSize = 13.sp,
                            )

                            if (files.isNotEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(t.palette.variant.copy(alpha = 0.35f))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    files.take(3).forEach { f ->
                                        Text(
                                            text = "• ${f.name}",
                                            color = t.palette.text,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (files.size > 3) {
                                        Text(
                                            text = "…dan ${files.size - 3} item lainnya",
                                            color = t.palette.muted,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.testTag("delete_cancel_btn"),
                                ) { Text("Batal", color = t.palette.muted) }

                                TextButton(
                                    onClick = {
                                        if (needDouble || needSlide) {
                                            stepTwo = true
                                        } else {
                                            ops.erasePermanent(files)
                                        }
                                    },
                                    modifier = Modifier.testTag("delete_permanent_step1_btn"),
                                ) {
                                    Text("Permanen", color = t.error, fontWeight = FontWeight.Bold)
                                }

                                if (!inBin) {
                                    Spacer(Modifier.width(4.dp))
                                    Button(
                                        onClick = { ops.moveToTrash(files) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = t.accent,
                                            contentColor = t.onAccent,
                                        ),
                                        modifier = Modifier.testTag("delete_trash_btn"),
                                    ) {
                                        Text("Ke Sampah", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = t.error,
                                    modifier = Modifier.size(26.dp),
                                )
                                Text(
                                    text = "Peringatan Hapus Permanen",
                                    color = if (showRedWarn) t.error else t.palette.text,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                )
                            }

                            if (showRedWarn) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = t.error.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, t.error.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "$summaryText akan dihapus SELAMANYA dan tidak bisa dikembalikan.",
                                        color = t.error,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                            } else {
                                Text(
                                    text = "Konfirmasi hapus permanen $summaryText.",
                                    color = t.palette.muted,
                                    fontSize = 13.sp,
                                )
                            }

                            if (needSlide) {
                                SlideToConfirmBar(
                                    label = "Geser untuk hapus permanen",
                                    onConfirmed = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        ops.erasePermanent(files)
                                    },
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (!inBin) {
                                    TextButton(onClick = { stepTwo = false }) {
                                        Text("Kembali", color = t.palette.muted)
                                    }
                                }
                                TextButton(onClick = onDismiss) {
                                    Text("Batal", color = t.palette.muted)
                                }
                                if (!needSlide) {
                                    Spacer(Modifier.width(4.dp))
                                    Button(
                                        onClick = { ops.erasePermanent(files) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = t.error,
                                            contentColor = t.onError,
                                        ),
                                        modifier = Modifier.testTag("delete_permanent_confirm_btn"),
                                    ) {
                                        Text("Hapus Permanen", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideToConfirmBar(
    label: String,
    threshold: Float = 0.92f,
    onConfirmed: () -> Unit,
) {
    val t = Nx.tokens
    val density = LocalDensity.current
    val thumbSizeDp = 44.dp
    val trackHeightDp = 52.dp
    var dragPx by remember { mutableFloatStateOf(0f) }
    var triggered by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(trackHeightDp)
            .clip(CircleShape)
            .background(t.error.copy(alpha = 0.14f))
            .border(1.dp, t.error.copy(alpha = 0.45f), CircleShape)
            .testTag("slide_to_confirm_bar"),
        contentAlignment = Alignment.CenterStart,
    ) {
        val maxDragPx = with(density) { (maxWidth - thumbSizeDp - 8.dp).toPx().coerceAtLeast(1f) }
        val progress = (dragPx / maxDragPx).coerceIn(0f, 1f)

        Box(
            Modifier
                .fillMaxWidth(progress)
                .height(trackHeightDp)
                .background(t.error.copy(alpha = 0.30f)),
        )

        Text(
            text = if (progress > 0.7f) "Lepaskan untuk hapus!" else label,
            color = t.error,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.Center),
        )

        Box(
            modifier = Modifier
                .padding(start = 4.dp)
                .offset { IntOffset(dragPx.roundToInt(), 0) }
                .size(thumbSizeDp)
                .clip(CircleShape)
                .background(t.error)
                .pointerInput(maxDragPx) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragPx / maxDragPx >= threshold && !triggered) {
                                triggered = true
                                onConfirmed()
                            } else {
                                dragPx = 0f
                            }
                        },
                        onDragCancel = { dragPx = 0f },
                        onHorizontalDrag = { _, dragAmount ->
                            if (!triggered) {
                                dragPx = (dragPx + dragAmount).coerceIn(0f, maxDragPx)
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Geser konfirmasi",
                tint = t.onError,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
