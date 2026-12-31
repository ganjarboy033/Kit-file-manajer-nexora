package com.nexfm

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.theme.Nx

enum class GzAppIcon(
    val aliasName: String,
    val title: String,
    val desc: String,
    val iconResId: Int,
) {
    JIZE_RIBBON(
        aliasName = ".LauncherJizeRibbon",
        title = "Classic Jize Ribbon",
        desc = "Tema ungu-perak Jize Edition dengan pita heksagonal",
        iconResId = R.drawable.launcher_black,
    ),
    JIZE_METAL(
        aliasName = ".LauncherJizeMetal",
        title = "Cyber Dual-Pane Metal",
        desc = "Gaya logam cyber cyan dengan indikator panel ganda",
        iconResId = R.drawable.launcher_blue,
    ),
    NEON_DARK(
        aliasName = ".LauncherNeonDark",
        title = "Neon Stealth Dark",
        desc = "Latar hitam pekat beraksen heksagon hijau zamrud",
        iconResId = R.drawable.launcher_neon,
    ),
    CHIBI_KAWAII(
        aliasName = ".LauncherChibiKawaii",
        title = "Chibi Jize Kawaii",
        desc = "Warna pastel manis dengan kilau bintang dan pita",
        iconResId = R.drawable.launcher_chibi,
    ),
    GLASS_CRYSTAL(
        aliasName = ".LauncherGlassCrystal",
        title = "Glassmorphism Crystal",
        desc = "Efek prisma kristal es transparan bertekstur kaca",
        iconResId = R.drawable.launcher_glass,
    ),
    ROYAL_GOLD(
        aliasName = ".LauncherRoyalGold",
        title = "Royal Violet & Gold",
        desc = "Perpaduan royal ungu mewah dan mahkota emas megah",
        iconResId = R.drawable.launcher_gold,
    ),
    ANIME_CLASSIC(
        aliasName = ".LauncherAnimeClassic",
        title = "Jize Anime Classic",
        desc = "Folder ungu gelap elegan dengan karakter anime & pita Jize",
        iconResId = R.drawable.launcher_anime_classic,
    ),
    ANIME_NEON(
        aliasName = ".LauncherAnimeNeon",
        title = "Neon Cyber Cat",
        desc = "Gaya cyberpunk neon ungu-pink dengan telinga kucing & sirkuit",
        iconResId = R.drawable.launcher_anime_neon,
    ),
    ANIME_CHIBI(
        aliasName = ".LauncherAnimeChibi",
        title = "Chibi Sakura Pastel",
        desc = "Tema pastel lavender imut dengan ritsleting folder & bunga sakura",
        iconResId = R.drawable.launcher_anime_chibi,
    ),
    ANIME_CYBER(
        aliasName = ".LauncherAnimeCyber",
        title = "Cyber Dual-Pane Anime",
        desc = "Metal gelap futuristik dual-pane dengan aksen sirkuit ungu",
        iconResId = R.drawable.launcher_anime_cyber,
    ),
    ANIME_GLASS(
        aliasName = ".LauncherAnimeGlass",
        title = "Glassmorphism Anime",
        desc = "Efek kaca buram kristal lavender dengan ilustrasi anime lembut",
        iconResId = R.drawable.launcher_anime_glass,
    );

    companion object {
        fun fromAlias(alias: String?): GzAppIcon {
            return entries.firstOrNull { it.aliasName == alias } ?: JIZE_RIBBON
        }
    }
}

object IconSwitcherHelper {
    private const val PREF_KEY = "active_launcher_icon_alias"

    fun getActiveAppIcon(context: Context): GzAppIcon {
        val sp = context.getSharedPreferences("gz_icon_switcher", Context.MODE_PRIVATE)
        val saved = sp.getString(PREF_KEY, null)
        if (saved != null) {
            return GzAppIcon.fromAlias(saved)
        }
        val pm = context.packageManager
        val pkg = context.packageName
        for (icon in GzAppIcon.entries) {
            val comp = ComponentName(pkg, "$pkg${icon.aliasName}")
            val state = pm.getComponentEnabledSetting(comp)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return icon
            }
        }
        return GzAppIcon.JIZE_RIBBON
    }

    fun switchAppIcon(context: Context, selected: GzAppIcon): Boolean {
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            for (icon in GzAppIcon.entries) {
                val comp = ComponentName(pkg, "$pkg${icon.aliasName}")
                val newState = if (icon == selected) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                pm.setComponentEnabledSetting(
                    comp,
                    newState,
                    PackageManager.DONT_KILL_APP,
                )
            }
            context.getSharedPreferences("gz_icon_switcher", Context.MODE_PRIVATE)
                .edit().putString(PREF_KEY, selected.aliasName).apply()
            true
        }.getOrElse { false }
    }
}

@Composable
fun IconSwitcherDialog(
    onDismiss: () -> Unit,
    onIconChanged: (GzAppIcon) -> Unit = {},
) {
    val ctx = LocalContext.current
    val t = Nx.tokens
    var currentIcon by remember { mutableStateOf(IconSwitcherHelper.getActiveAppIcon(ctx)) }
    var selectedForConfirm by remember { mutableStateOf<GzAppIcon?>(null) }
    var successMsg by remember { mutableStateOf<String?>(null) }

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
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = t.accent,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Pengubah Ikon Aplikasi",
                            color = t.palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                        )
                        Text(
                            "GZ Manager • Jize Edition",
                            color = t.palette.muted,
                            fontSize = 12.sp,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = t.palette.muted)
                    }
                }

                Text(
                    "Pilih variasi ikon launcher di layar beranda. Ikon aktif saat ini: ${currentIcon.title}.",
                    color = t.palette.text,
                    fontSize = 12.5.sp,
                )

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(GzAppIcon.entries) { icon ->
                        val isCurrent = icon == currentIcon
                        val borderCol = if (isCurrent) t.accent else t.palette.variant.copy(alpha = 0.6f)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isCurrent) t.accent.copy(alpha = 0.15f) else t.palette.surface.copy(alpha = 0.5f))
                                .border(if (isCurrent) 2.dp else 1.dp, borderCol, RoundedCornerShape(16.dp))
                                .clickable {
                                    if (!isCurrent) {
                                        selectedForConfirm = icon
                                    }
                                }
                                .padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    Image(
                                        painter = painterResource(id = icon.iconResId),
                                        contentDescription = icon.title,
                                        modifier = Modifier
                                            .size(68.dp)
                                            .clip(RoundedCornerShape(14.dp)),
                                    )
                                    if (isCurrent) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Aktif",
                                            tint = t.accent,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .background(t.palette.surface, CircleShape),
                                        )
                                    }
                                }
                                Text(
                                    icon.title,
                                    color = t.palette.text,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    icon.desc,
                                    color = t.palette.muted,
                                    fontSize = 10.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 13.sp,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Tutup", color = t.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    selectedForConfirm?.let { iconToApply ->
        AlertDialog(
            onDismissRequest = { selectedForConfirm = null },
            title = {
                Text("Ganti Ikon Aplikasi?", color = t.palette.text, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Apakah Anda ingin mengubah ikon launcher beranda menjadi \"${iconToApply.title}\"?\n\nSistem Android mungkin memerlukan waktu 1-3 detik untuk memperbarui ikon di layar utama.",
                    color = t.palette.text,
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                PrimaryButton(
                    text = "Terapkan Ikon",
                    onClick = {
                        val ok = IconSwitcherHelper.switchAppIcon(ctx, iconToApply)
                        if (ok) {
                            currentIcon = iconToApply
                            onIconChanged(iconToApply)
                            android.widget.Toast.makeText(
                                ctx,
                                "Ikon launcher diganti ke \"${iconToApply.title}\". Tunggu 1-3 detik di layar beranda.",
                                android.widget.Toast.LENGTH_LONG,
                            ).show()
                        } else {
                            android.widget.Toast.makeText(
                                ctx,
                                "Gagal mengganti ikon launcher.",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                        selectedForConfirm = null
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { selectedForConfirm = null }) {
                    Text("Batal", color = t.palette.muted)
                }
            },
        )
    }
}
