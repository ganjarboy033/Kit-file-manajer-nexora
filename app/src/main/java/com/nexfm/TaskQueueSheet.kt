package com.nexfm

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.NxThemeStore
import kotlin.math.roundToInt

/** Badge melingkar loading + persen di Top Bar saat ada tugas berjalan. */
@Composable
fun TopBarTaskBadge(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeCount = TaskQueueManager.activeCount
    if (activeCount <= 0) return
    val t = Nx.tokens
    val pct = (TaskQueueManager.overallProgress * 100f).roundToInt().coerceIn(0, 100)

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = t.accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, t.accent.copy(alpha = 0.45f)),
        modifier = modifier
            .height(34.dp)
            .testTag("topbar_task_badge"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { (pct / 100f).coerceAtLeast(0.08f) },
                    modifier = Modifier.fillMaxSize(),
                    color = t.accent,
                    trackColor = t.palette.text.copy(alpha = 0.15f),
                    strokeWidth = 2.dp,
                )
            }
            Text(
                text = if (activeCount > 1) "$pct%·$activeCount" else "$pct%",
                color = t.accent,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 10.sp,
                maxLines = 1,
            )
        }
    }
}

/** Dialog/Sheet manajemen antrean tugas background (Jeda, Lanjutkan, Batalkan, Bersihkan). */
@Composable
fun TaskQueueSheet(
    store: NxThemeStore,
    onDismiss: () -> Unit,
) {
    val t = Nx.tokens
    val tasks = TaskQueueManager.tasks
    val hasFinished = tasks.any { it.isFinished }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(t.scrim.copy(alpha = store.dialogScrimOpacity))
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                shape = RoundedCornerShape(store.dialogCornerRadius.dp),
                color = t.palette.surface.copy(alpha = store.dialogBgOpacity),
                border = if (store.dialogFineBorder) BorderStroke(1.dp, t.palette.text.copy(alpha = 0.14f)) else null,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Antrean Tugas",
                                color = t.palette.text,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                            )
                            Text(
                                "${TaskQueueManager.activeCount} aktif · ${tasks.size} total",
                                color = t.palette.muted,
                                fontSize = 11.sp,
                            )
                        }
                        if (hasFinished) {
                            IconButton(
                                onClick = { TaskQueueManager.clearFinished() },
                                modifier = Modifier.testTag("task_clear_finished_btn"),
                            ) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = "Bersihkan selesai", tint = t.accent)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup antrean", tint = t.palette.muted)
                        }
                    }

                    HorizontalDivider(color = t.palette.text.copy(alpha = 0.1f))

                    if (tasks.isEmpty()) {
                        Box(
                            Modifier.fillMaxWidth().height(110.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Tidak ada tugas di antrean", color = t.palette.muted, fontSize = 13.sp)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(tasks, key = { it.id }) { task ->
                                val pct = (task.progress * 100f).roundToInt().coerceIn(0, 100)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = t.palette.variant.copy(alpha = 0.35f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            when (task.status) {
                                                TaskStatus.COMPLETED -> Icon(Icons.Rounded.CheckCircle, null, tint = t.accent, modifier = Modifier.size(18.dp))
                                                TaskStatus.FAILED, TaskStatus.CANCELLED -> Icon(Icons.Rounded.ErrorOutline, null, tint = t.error, modifier = Modifier.size(18.dp))
                                                else -> CircularProgressIndicator(
                                                    progress = { task.progress.coerceAtLeast(0.08f) },
                                                    modifier = Modifier.size(16.dp),
                                                    color = t.accent,
                                                    strokeWidth = 2.dp,
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    task.title,
                                                    color = t.palette.text,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val sub = when {
                                                    task.status == TaskStatus.COMPLETED -> "Selesai"
                                                    task.status == TaskStatus.CANCELLED -> "Dibatalkan"
                                                    task.status == TaskStatus.FAILED -> task.errorMessage ?: "Gagal (${task.failedItems.size})"
                                                    task.status == TaskStatus.PAUSED -> "Dijeda · $pct%"
                                                    else -> listOf(task.currentItemName.ifEmpty { task.kind.label }, task.speedText, task.etaText)
                                                        .filter { it.isNotEmpty() }
                                                        .joinToString(" · ")
                                                }
                                                Text(
                                                    sub,
                                                    color = if (task.status == TaskStatus.FAILED) t.error else t.palette.muted,
                                                    fontSize = 10.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text("$pct%", color = t.accent, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                        }

                                        if (task.failedItems.isNotEmpty()) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(t.error.copy(alpha = 0.12f))
                                                    .padding(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(
                                                    "Daftar gagal (${task.failedItems.size}):",
                                                    color = t.error,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                task.failedItems.take(5).forEach { f ->
                                                    Text(
                                                        "• $f",
                                                        color = t.palette.text,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                if (task.failedItems.size > 5) {
                                                    Text(
                                                        "…dan ${task.failedItems.size - 5} item lainnya",
                                                        color = t.palette.muted,
                                                        fontSize = 10.sp,
                                                    )
                                                }
                                            }
                                        }

                                        if (!task.isFinished) {
                                            LinearProgressIndicator(
                                                progress = { task.progress },
                                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                                color = t.accent,
                                                trackColor = t.palette.text.copy(alpha = 0.12f),
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                if (task.canPause) {
                                                    if (task.status == TaskStatus.RUNNING) {
                                                        TextButton(onClick = { TaskQueueManager.pauseTask(task.id) }) {
                                                            Icon(Icons.Rounded.Pause, null, tint = t.accent, modifier = Modifier.size(16.dp))
                                                            Spacer(Modifier.width(4.dp))
                                                            Text("Jeda", color = t.accent, fontSize = 11.5.sp)
                                                        }
                                                    } else if (task.status == TaskStatus.PAUSED) {
                                                        TextButton(onClick = { TaskQueueManager.resumeTask(task.id) }) {
                                                            Icon(Icons.Rounded.PlayArrow, null, tint = t.accent, modifier = Modifier.size(16.dp))
                                                            Spacer(Modifier.width(4.dp))
                                                            Text("Lanjut", color = t.accent, fontSize = 11.5.sp)
                                                        }
                                                    }
                                                }
                                                if (task.canCancel) {
                                                    TextButton(onClick = { TaskQueueManager.cancelTask(task.id) }) {
                                                        Icon(Icons.Rounded.Stop, null, tint = t.error, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Batal", color = t.error, fontSize = 11.5.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss) {
                            Text("TUTUP", color = t.accent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
