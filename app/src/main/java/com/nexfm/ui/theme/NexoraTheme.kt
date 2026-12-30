package com.nexfm.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.nexfm.ui.presets.BgKind
import com.nexfm.ui.presets.CornerStyle
import com.nexfm.ui.presets.DensityStyle
import com.nexfm.ui.presets.GlassLevel
import com.nexfm.ui.presets.LoaderKind
import com.nexfm.ui.presets.SurfaceStyle
import com.nexfm.ui.presets.TabStyle

/** Token desain yang dibaca semua komponen (warna sudah beranimasi saat ganti tema). */
data class NexoraTokens(
    val pack: ThemePack,
    val isDark: Boolean,
    val palette: Palette,
    val accent: Color,
    val motion: MotionLevel,
    val animatedBg: Boolean,
    val cardAlpha: Float,
    val radius: Dp,
    val gridColumns: Int,
    // ---- v2 (bernilai bawaan agar kode lama tetap kompatibel) ----
    val onAccent: Color = Color.White,
    val surface: SurfaceStyle = SurfaceStyle.GLASS,
    val glass: GlassLevel? = null,
    val tab: TabStyle = TabStyle.GLASS_FLOAT,
    val corner: CornerStyle = CornerStyle.ROUND,
    val bg: BgKind = BgKind.AUTO,
    val bgImagePath: String? = null,
    val bgDim: Float = 0.25f,
    val bgBlurDp: Int = 0,
    val bgBrightness: Float = 1f,
    val bgSpeed: Float = 1f,
    val loader: LoaderKind = LoaderKind.GOOGLE_DOTS,
    val density: DensityStyle = DensityStyle.COMFORTABLE,
    // ---- Semantic & Skin tokens ----
    val error: Color = Color(0xFFEF4444),
    val onError: Color = Color.White,
    val scrim: Color = Color.Black,
    val success: Color = Color(0xFF22C55E),
    val skin: SkinManifest? = null,
    val useSkinWallpaper: Boolean = false,
    val wallpaperOpacity: Float = 0.28f,
    val customSkinIconsEnabled: Boolean = true,
    val syncWithWallpaper: Boolean = false,
    val tooltipsEnabled: Boolean = true,
    val skinRevision: Int = 0,
)

val LocalNexora = compositionLocalOf<NexoraTokens> { error("NexoraTheme belum dipasang") }

/** Posisi sentuhan terakhir (koordinat root) untuk efek partikel yang menghindari jari. null = tidak menyentuh. */
val LocalNxTouch = compositionLocalOf { mutableStateOf<Offset?>(null) }

object Nx {
    val tokens: NexoraTokens
        @Composable @ReadOnlyComposable get() = LocalNexora.current
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

private fun rgb(v: Long) = Color(0xFF000000L or (v and 0xFFFFFF))

@Composable
fun NexoraTheme(settings: ThemeSettings, content: @Composable () -> Unit) {
    val system = isSystemInDarkTheme()
    val skin = settings.activeSkin
    val effectiveDarkMode = skin?.resolveDarkMode(settings.darkMode) ?: settings.darkMode
    val dark = when (effectiveDarkMode) {
        DarkMode.SYSTEM -> system
        DarkMode.LIGHT -> false
        DarkMode.DARK -> true
    }
    val pack = packFor(settings.themeId)
    val meta = metaFor(pack.id)
    val baseTarget = if (dark) pack.dark else pack.light
    val sp = skin?.palette
    val target = if (sp != null) {
        Palette(
            bg = sp.bgPrimary ?: baseTarget.bg,
            surface = sp.surfaceCard ?: baseTarget.surface,
            variant = sp.bgSecondary ?: baseTarget.variant,
            text = sp.textPrimary ?: baseTarget.text,
            muted = sp.textMuted ?: sp.textSecondary ?: baseTarget.muted,
            mesh1 = sp.accentLight ?: baseTarget.mesh1,
            mesh2 = sp.accentSilver ?: baseTarget.mesh2,
            mesh3 = sp.textSecondary ?: sp.accentPrimary ?: baseTarget.mesh3,
        )
    } else {
        baseTarget
    }
    val accentTarget = when {
        settings.accentOverride != null -> rgb(settings.accentOverride!!).let { if (dark) lerp(it, Color.White, 0.28f) else it }
        sp?.accentPrimary != null -> sp.accentPrimary
        dark -> meta.accentDark?.let { rgb(it) } ?: lerp(pack.accent, Color.White, 0.28f)
        else -> pack.accent
    }
    val errorTarget = sp?.danger ?: if (dark) Color(0xFFF87171) else Color(0xFFDC2626)
    val successTarget = sp?.success ?: if (dark) Color(0xFF4ADE80) else Color(0xFF16A34A)

    val spec = tween<Color>(if (settings.motion == MotionLevel.OFF) 0 else 550)
    val bg by animateColorAsState(target.bg, spec, label = "bg")
    val surface by animateColorAsState(target.surface, spec, label = "surface")
    val variant by animateColorAsState(target.variant, spec, label = "variant")
    val text by animateColorAsState(target.text, spec, label = "text")
    val muted by animateColorAsState(target.muted, spec, label = "muted")
    val m1 by animateColorAsState(target.mesh1, spec, label = "m1")
    val m2 by animateColorAsState(target.mesh2, spec, label = "m2")
    val m3 by animateColorAsState(target.mesh3, spec, label = "m3")
    val accent by animateColorAsState(accentTarget, spec, label = "accent")
    val errorColor by animateColorAsState(errorTarget, spec, label = "error")
    val successColor by animateColorAsState(successTarget, spec, label = "success")

    val palette = Palette(bg, surface, variant, text, muted, m1, m2, m3)
    val container = lerp(accent, surface, if (dark) 0.78f else 0.86f)
    // Teks di atas aksen: otomatis gelap/terang sesuai kecerahan aksen (aksen terang di mode gelap butuh teks gelap).
    val onAccent = if (accent.luminance() > 0.40f) Color(0xFF101018) else Color.White
    val onErrorColor = if (errorColor.luminance() > 0.40f) Color(0xFF101018) else Color.White

    val scheme = if (dark) {
        darkColorScheme(
            primary = accent, onPrimary = onAccent, primaryContainer = container, onPrimaryContainer = text,
            secondary = accent, background = bg, onBackground = text, surface = surface, onSurface = text,
            surfaceVariant = variant, onSurfaceVariant = muted, outline = muted.copy(alpha = 0.4f),
            outlineVariant = accent.copy(alpha = 0.18f),
            error = errorColor, onError = onErrorColor,
        )
    } else {
        lightColorScheme(
            primary = accent, onPrimary = onAccent, primaryContainer = container, onPrimaryContainer = text,
            secondary = accent, background = bg, onBackground = text, surface = surface, onSurface = text,
            surfaceVariant = variant, onSurfaceVariant = muted, outline = muted.copy(alpha = 0.4f),
            outlineVariant = accent.copy(alpha = 0.18f),
            error = errorColor, onError = onErrorColor,
        )
    }

    val tokens = NexoraTokens(
        pack = pack, isDark = dark, palette = palette, accent = accent, motion = settings.motion,
        animatedBg = settings.animatedBg, cardAlpha = settings.cardAlpha,
        radius = (settings.radiusOverrideDp ?: pack.radiusDp).dp, gridColumns = settings.gridColumns,
        onAccent = onAccent, surface = settings.surface, glass = settings.glass, tab = settings.tab, corner = settings.corner,
        bg = settings.bg, bgImagePath = settings.bgImagePath, bgDim = settings.bgDim, bgBlurDp = settings.bgBlurDp,
        bgBrightness = settings.bgBrightness, bgSpeed = settings.bgSpeed, loader = settings.loader, density = settings.density,
        error = errorColor, onError = onErrorColor, scrim = Color.Black, success = successColor,
        skin = skin, useSkinWallpaper = settings.useSkinWallpaper,
        wallpaperOpacity = settings.wallpaperOpacity,
        customSkinIconsEnabled = settings.customSkinIconsEnabled,
        syncWithWallpaper = settings.syncWithWallpaper,
        tooltipsEnabled = settings.tooltipsEnabled,
        skinRevision = settings.skinRevision,
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    val touch = remember { mutableStateOf<Offset?>(null) }
    val base = LocalDensity.current
    val scaled = settings.textScale?.let { Density(base.density, base.fontScale * it) } ?: base

    CompositionLocalProvider(LocalNexora provides tokens, LocalNxTouch provides touch, LocalDensity provides scaled) {
        MaterialTheme(colorScheme = scheme, typography = nxTypography(settings.font)) {
            Surface(
                modifier = Modifier.fillMaxSize().trackNxTouch(touch),
                color = Color.Transparent,
                contentColor = text,
            ) {
                content()
            }
        }
    }
}
