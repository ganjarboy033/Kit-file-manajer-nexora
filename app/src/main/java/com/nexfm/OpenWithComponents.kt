package com.nexfm

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.skinIcon
import java.io.File

/**
 * Dropdown menu filter kategori untuk tombol JENIS di footer dialog "Buka dengan..."
 * dengan indikator checkbox di sisi kanan. Sepenuhnya mengikuti NexoraTokens.
 */
@Composable
fun OpenWithFilterMenu(
    expanded: Boolean,
    selectedCategory: OpenWithCategory,
    onSelectCategory: (OpenWithCategory) -> Unit,
    onDismiss: () -> Unit,
) {
    val t = Nx.tokens
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .widthIn(min = 216.dp)
            .background(t.palette.surface),
    ) {
        OpenWithCategory.entries.forEach { cat ->
            val checked = selectedCategory == cat
            DropdownMenuItem(
                modifier = Modifier.testTag("openwith_filter_${cat.name.lowercase()}"),
                text = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cat.label,
                                color = if (checked) t.accent else t.palette.text,
                                fontSize = 13.5.sp,
                                fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                            )
                            Text(
                                text = cat.description,
                                color = t.palette.muted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Icon(
                            imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                            contentDescription = if (checked) "Dipilih" else "Tidak dipilih",
                            tint = if (checked) t.accent else t.palette.muted,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                onClick = {
                    onSelectCategory(cat)
                    onDismiss()
                },
            )
        }
    }
}

/**
 * Item tunggal dalam grid 3 kolom dialog "Buka dengan...".
 * Menggunakan ikon rounded square seragam berbasis token tema, single-tap membuka file,
 * dan long-press membuka menu "Selalu buka dengan", tooltip deskripsi, pin, geser, serta sembunyikan.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OpenWithGridItem(
    tool: OpenWithTool,
    file: File,
    ext: String,
    advanced: Boolean,
    isPinned: Boolean,
    isDefault: Boolean,
    menuExpanded: Boolean,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onToggleDefault: () -> Unit,
    onTogglePin: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onHide: () -> Unit,
    onShowInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = Nx.tokens
    val tileBg = if (tool.externalIcon != null) {
        t.palette.variant.copy(alpha = 0.25f)
    } else if (tool.group == OpenWithGroup.REVERSE_APK) {
        t.accent.copy(alpha = if (t.isDark) 0.22f else 0.14f)
    } else {
        t.palette.variant.copy(alpha = if (t.isDark) 0.72f else 0.65f)
    }
    val tileTint = if (tool.group == OpenWithGroup.REVERSE_APK) {
        t.accent
    } else {
        t.palette.text
    }

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(
                    width = if (isDefault) 1.5.dp else 0.dp,
                    color = if (isDefault) t.accent else t.palette.surface.copy(alpha = 0f),
                    shape = RoundedCornerShape(14.dp),
                )
                .combinedClickable(
                    onClick = { tool.action(file) },
                    onLongClick = { onOpenMenu() },
                )
                .padding(vertical = 8.dp, horizontal = 4.dp)
                .testTag("openwith_item_${tool.id.replace(':', '_').replace('/', '_')}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(tileBg)
                        .border(
                            width = 1.dp,
                            color = if (isDefault) t.accent else t.palette.text.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(14.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (tool.externalIcon != null) {
                        Image(
                            bitmap = tool.externalIcon,
                            contentDescription = tool.title,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    } else {
                        skinIcon(
                            name = "openwith_${tool.id}",
                            fallback = tool.icon,
                            contentDescription = tool.title,
                            tint = tileTint,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                if (isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Disematkan",
                        tint = t.accent,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(15.dp)
                            .background(t.palette.surface, CircleShape)
                            .padding(1.5.dp),
                    )
                }
                if (isDefault) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Default",
                        tint = t.accent,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .size(15.dp)
                            .background(t.palette.surface, CircleShape)
                            .padding(1.5.dp),
                    )
                }
            }
            Text(
                text = tool.title,
                color = if (isDefault) t.accent else t.palette.text,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = if (isDefault) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = onDismissMenu,
            modifier = Modifier.background(t.palette.surface),
        ) {
            if (ext.isNotEmpty()) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (isDefault) "Hapus default untuk .$ext" else "Selalu buka .$ext dengan ini",
                            color = t.palette.text,
                        )
                    },
                    onClick = {
                        onDismissMenu()
                        onToggleDefault()
                    },
                )
            }
            if (tool.supportsNewTab && tool.newTabAction != null) {
                DropdownMenuItem(
                    text = { Text("Buka di tab baru", color = t.palette.text) },
                    onClick = {
                        onDismissMenu()
                        tool.newTabAction.invoke(file)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("Deskripsi & format", color = t.palette.text) },
                onClick = {
                    onDismissMenu()
                    onShowInfo()
                },
            )
            if (advanced) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (isPinned) "Lepas sematan (Pin)" else "Sematkan ke atas (Pin)",
                            color = t.palette.text,
                        )
                    },
                    onClick = {
                        onDismissMenu()
                        onTogglePin()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Geser ke kiri", color = t.palette.text) },
                    onClick = {
                        onDismissMenu()
                        onMoveLeft()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Geser ke kanan", color = t.palette.text) },
                    onClick = {
                        onDismissMenu()
                        onMoveRight()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Sembunyikan tool ini", color = t.error) },
                    onClick = {
                        onDismissMenu()
                        onHide()
                    },
                )
            }
        }
    }
}
