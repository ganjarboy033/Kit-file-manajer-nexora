package com.nexfm

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Polyline
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.skinIcon
import java.io.File
import java.util.Locale

enum class ToolCategory(val label: String) {
    BUILT_IN("Built-in"),
    ARCHIVE("Arsip"),
    SYSTEM_SUGGESTION("Saran sistem"),
    TEXT("Teks"),
    IMAGE("Gambar"),
    VIDEO("Video"),
    AUDIO("Audio"),
    ALL("Semua"),
}

data class OpenWithTool(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val iconBgColor: Color,
    val category: ToolCategory,
    val action: (File) -> Unit,
)

fun isAnyArchiveFile(name: String): Boolean {
    val lower = name.lowercase(Locale.ROOT)
    val exts = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "iso", "apk", "jar")
    return exts.any { lower.endsWith(".$it") }
}

fun displayArchiveExtension(name: String): String {
    val lower = name.lowercase(Locale.ROOT)
    for (ext in listOf("tar.gz", "tar.bz2", "tar.xz", "tgz", "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso", "apk", "jar")) {
        if (lower.endsWith(".$ext") || lower.endsWith(ext)) return ext.uppercase(Locale.ROOT)
    }
    return "FILE"
}

@Composable
fun OpenWithDialog(
    file: File,
    paneIdx: Int,
    ops: Ops,
    onDismiss: () -> Unit,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val isZipLike = Ops.isZip(file.name)

    val tools = remember(file) {
        listOf(
            OpenWithTool("editor", "Editor teks", Icons.Rounded.EditNote, Color(0xFF3B82F6), ToolCategory.TEXT) { f ->
                onDismiss()
                ops.onOpenEditor?.invoke(f)
            },
            OpenWithTool("archive", "Penampil arsip", Icons.Rounded.FolderZip, Color(0xFFD97706), ToolCategory.ARCHIVE) { f ->
                onDismiss()
                if (isZipLike) ops.openZip(paneIdx, f) else launchSystemChooser(ctx, f)
            },
            OpenWithTool("extract", "Ekstrak di sini", Icons.Rounded.Unarchive, Color(0xFFEA580C), ToolCategory.ARCHIVE) { f ->
                onDismiss()
                ops.extractArchiveHere(paneIdx, f)
            },
            OpenWithTool("image", "Penampil gambar", Icons.Rounded.Image, Color(0xFF10B981), ToolCategory.IMAGE) { f ->
                onDismiss()
                ops.onOpenViewer?.invoke(f)
            },
            OpenWithTool("audio", "Pemutar musik", Icons.Rounded.AudioFile, Color(0xFFEC4899), ToolCategory.AUDIO) { f ->
                onDismiss()
                Audio.play(ctx, f)
            },
            OpenWithTool("video", "Pemutar video", Icons.Rounded.VideoFile, Color(0xFF8B5CF6), ToolCategory.VIDEO) { f ->
                onDismiss()
                ops.onOpenVideo?.invoke(f)
            },
            OpenWithTool("pdf", "Penampil PDF", Icons.Rounded.PictureAsPdf, Color(0xFFDC2626), ToolCategory.TEXT) { f ->
                onDismiss()
                ops.onOpenViewer?.invoke(f)
            },
            OpenWithTool("hex", "Editor hex", Icons.Rounded.Code, Color(0xFF475569), ToolCategory.TEXT) { f ->
                onDismiss()
                ops.openUniversalReader(f, 1)
            },
            OpenWithTool("info", "Info properti", Icons.Rounded.Info, Color(0xFF0EA5E9), ToolCategory.BUILT_IN) { f ->
                ops.computeProperties(paneIdx, listOf(f))
            },
            OpenWithTool("system", "Aplikasi sistem", Icons.AutoMirrored.Rounded.OpenInNew, Color(0xFF64748B), ToolCategory.SYSTEM_SUGGESTION) { f ->
                onDismiss()
                launchSystemChooser(ctx, f)
            },
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(t.scrim.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .padding(20.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(t.palette.surface.copy(alpha = 0.95f))
                    .border(1.dp, t.palette.muted.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(16.dp),
            ) {
                Text(
                    text = "Buka dengan...",
                    color = t.palette.text,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = file.name,
                    color = t.palette.muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = t.palette.muted.copy(alpha = 0.2f))
                Spacer(Modifier.height(10.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 340.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(tools, key = { it.id }) { tool ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { tool.action(file) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tool.iconBgColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                skinIcon(
                                    name = "openwith_${tool.id}",
                                    fallback = tool.icon,
                                    contentDescription = tool.title,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Text(
                                text = tool.title,
                                color = t.palette.text,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text("TUTUP", color = t.accent, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

private fun launchSystemChooser(context: Context, file: File) {
    val uri = Prov.uri(file)
    val mime = Prov.mime(file.name)
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { context.startActivity(Intent.createChooser(intent, "Buka dengan…").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
}
