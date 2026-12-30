package com.nexfm

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.delay
import java.util.Locale

data class QuickFilterDef(val id: String, val label: String)

val QUICK_FILTERS = listOf(
    QuickFilterDef("ALL", "Semua"),
    QuickFilterDef("DIR", "Folder"),
    QuickFilterDef("FILE", "File"),
    QuickFilterDef("IMG", "Gambar"),
    QuickFilterDef("VID", "Video"),
    QuickFilterDef("AUD", "Audio"),
    QuickFilterDef("ARC", "Arsip"),
    QuickFilterDef("DOC", "Dokumen"),
)

private val IMG_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "svg", "heic")
private val VID_EXTS = setOf("mp4", "mkv", "avi", "mov", "webm", "3gp", "flv", "wmv")
private val AUD_EXTS = setOf("mp3", "wav", "ogg", "m4a", "flac", "aac", "opus")
private val ARC_EXTS = setOf("zip", "7z", "rar", "tar", "gz", "tgz", "bz2", "xz", "apk", "jar", "001")
private val DOC_EXTS = setOf("pdf", "txt", "md", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "json", "xml", "log", "kt", "java", "py", "js")

fun matchesQuickFilter(item: FileItem, filterId: String): Boolean {
    if (filterId == "ALL") return true
    if (filterId == "DIR") return item.dir
    if (filterId == "FILE") return !item.dir
    if (item.dir) return false
    val ext = item.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when (filterId) {
        "IMG" -> ext in IMG_EXTS
        "VID" -> ext in VID_EXTS
        "AUD" -> ext in AUD_EXTS
        "ARC" -> ext in ARC_EXTS || Ops.isAnyArchive(item.name)
        "DOC" -> ext in DOC_EXTS
        else -> true
    }
}

fun compareDiffTag(item: FileItem, oppositeMap: Map<String, FileItem>): String? {
    val other = oppositeMap[item.name] ?: return "UNIK"
    if (item.dir != other.dir) return "BEDA"
    if (!item.dir && item.size != other.size) return "UKUR"
    return null
}

fun skinKeyForFile(item: FileItem): String {
    if (item.dir) return "folder"
    val ext = item.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when {
        ext == "apk" -> "apk"
        ext in ARC_EXTS || Ops.isAnyArchive(item.name) -> "zip"
        ext in IMG_EXTS -> "image"
        ext in VID_EXTS -> "video"
        ext in AUD_EXTS -> "audio"
        ext in setOf("kt", "java", "js", "py", "xml", "json", "html", "css", "sh") -> "code"
        ext in DOC_EXTS -> "file"
        else -> "file"
    }
}

@Composable
fun QuickFilterChipsBar(
    selectedFilter: String,
    compareActive: Boolean,
    showCompareButton: Boolean,
    onSelectFilter: (String) -> Unit,
    onToggleCompare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = Nx.tokens
    val tooltipState = LocalGzTooltipState.current
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showCompareButton) {
            item(key = "_compare_toggle") {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (compareActive) t.accent else t.palette.surface.copy(alpha = 0.72f))
                        .gzTooltip(
                            title = "Compare (Bandingkan Panel)",
                            description = "Ketuk untuk menyorot perbedaan file & folder terhadap panel seberang.",
                            altTitle = "Status Compare",
                            altDescription = if (compareActive) "Aktif: perbedaan file sedang disorot." else "Nonaktif: semua item tampil normal.",
                            tooltipState = tooltipState,
                        )
                        .clickable { onToggleCompare() }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("quick_compare_chip"),
                ) {
                    Text(
                        text = if (compareActive) "Compare: ON" else "Compare",
                        color = if (compareActive) t.onAccent else t.accent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        items(QUICK_FILTERS, key = { it.id }) { f ->
            val sel = selectedFilter == f.id
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (sel) t.accent else t.palette.surface.copy(alpha = 0.65f))
                    .gzTooltip(
                        title = "Filter: ${f.label}",
                        description = "Tampilkan hanya item kategori ${f.label.lowercase(Locale.ROOT)} di folder aktif.",
                        altTitle = "Filter / Pencarian",
                        altDescription = "Ketuk 'Semua' untuk reset, atau gunakan ikon Cari di bilah atas untuk mencari berdasarkan nama.",
                        tooltipState = tooltipState,
                    )
                    .clickable { onSelectFilter(f.id) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("quick_filter_${f.id.lowercase(Locale.ROOT)}"),
            ) {
                Text(
                    text = f.label,
                    color = if (sel) t.onAccent else t.palette.text,
                    fontSize = 10.5.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

/** Host notifikasi kustom yang menghormati `notifMode` (island, snackbar, dialog, toast) & `notifDurationSec`. */
@Composable
fun NexFmNotifHost(
    message: String?,
    notifMode: String,
    durationSec: Int,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current

    LaunchedEffect(message, notifMode, durationSec) {
        if (!message.isNullOrEmpty()) {
            if (notifMode == "off") {
                onDismiss()
                return@LaunchedEffect
            }
            if (notifMode == "toast") {
                Toast.makeText(
                    ctx,
                    message,
                    if (durationSec >= 4) Toast.LENGTH_LONG else Toast.LENGTH_SHORT,
                ).show()
                onDismiss()
            } else if (notifMode != "dialog") {
                delay(durationSec.coerceIn(1, 10) * 1000L)
                onDismiss()
            }
        }
    }

    if (notifMode == "off") return

    if (notifMode == "dialog" && !message.isNullOrEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = t.palette.surface,
            title = { Text("Pemberitahuan", color = t.palette.text, fontWeight = FontWeight.Bold) },
            text = { Text(message, color = t.palette.text, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = onDismiss) {
                    Text("OKE", color = t.accent, fontWeight = FontWeight.Bold)
                }
            },
        )
        return
    }

    if (notifMode == "island" || notifMode == "snackbar") {
        AnimatedVisibility(
            visible = !message.isNullOrEmpty(),
            enter = slideInVertically(initialOffsetY = { if (notifMode == "island") -it else it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { if (notifMode == "island") -it else it }) + fadeOut(),
            modifier = modifier,
        ) {
            Surface(
                shape = if (notifMode == "island") CircleShape else RoundedCornerShape(12.dp),
                color = t.palette.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, t.accent.copy(alpha = 0.45f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clickable { onDismiss() }
                    .testTag("nexfm_notif_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.NotificationsActive, null, tint = t.accent, modifier = Modifier.size(16.dp))
                    Text(
                        text = message.orEmpty(),
                        color = t.palette.text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup notifikasi", tint = t.palette.muted, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}
