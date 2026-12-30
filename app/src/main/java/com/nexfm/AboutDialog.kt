package com.nexfm

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.theme.Nx

@Composable
fun AboutGzDialog(
    onDismiss: () -> Unit,
    onOpenIconSwitcher: () -> Unit,
) {
    val ctx = LocalContext.current
    val t = Nx.tokens
    val activeIcon by remember { mutableStateOf(IconSwitcherHelper.getActiveAppIcon(ctx)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp)),
            strong = true,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Tentang & Informasi",
                        color = t.palette.text,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = t.palette.muted)
                    }
                }

                // Ikon 3D Interaktif (geser untuk memiringkan, ketuk 2x untuk putar 360°)
                Interactive3DAppIcon(
                    iconResId = activeIcon.iconResId,
                    size = 112.dp,
                    contentDescription = "Ikon 3D GZ Manager Jize Edition",
                )
                Text(
                    "Geser ikon untuk efek 3D · Ketuk 2x untuk putar 360°",
                    color = t.palette.muted,
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center,
                )

                Text(
                    "GZ Manager • Jize Edition",
                    color = t.palette.text,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 19.sp,
                    textAlign = TextAlign.Center,
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(t.accent.copy(alpha = 0.16f))
                        .border(1.dp, t.accent.copy(alpha = 0.45f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        stringResource(R.string.app_subtitle),
                        color = t.accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                    )
                }

                Spacer(Modifier.height(2.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(t.palette.surface.copy(alpha = 0.55f))
                        .border(1.dp, t.palette.variant.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AboutInfoRow(
                        icon = Icons.Rounded.Person,
                        label = "Diproduksi oleh",
                        value = stringResource(R.string.dev_name),
                    )
                    AboutInfoRow(
                        icon = Icons.Rounded.Code,
                        label = "Nama Panggilan / Belakang",
                        value = "gandzar / DEV BAGJA",
                    )
                    AboutInfoRow(
                        icon = Icons.Rounded.Verified,
                        label = "Status Lisensi",
                        value = stringResource(R.string.license_status),
                        valueHighlight = true,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                runCatching {
                                    ctx.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ganjarboy033")),
                                    )
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Buka GitHub",
                            tint = t.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text("Situs Web / Repo", color = t.palette.muted, fontSize = 10.5.sp)
                            Text(
                                "github.com/ganjarboy033",
                                color = t.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PrimaryButton(
                        text = "Ganti Ikon Aplikasi",
                        onClick = onOpenIconSwitcher,
                        modifier = Modifier.weight(1f).testTag("about_switch_icon_btn"),
                    )
                }

                TextButton(onClick = onDismiss) {
                    Text("Tutup", color = t.accent, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AboutInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    valueHighlight: Boolean = false,
) {
    val t = Nx.tokens
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = t.accent, modifier = Modifier.size(18.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = t.palette.muted, fontSize = 10.5.sp)
            Text(
                value,
                color = if (valueHighlight) t.success else t.palette.text,
                fontWeight = if (valueHighlight) FontWeight.ExtraBold else FontWeight.SemiBold,
                fontSize = 13.sp,
            )
        }
    }
}
