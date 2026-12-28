package com.nexoracloud.app.ui.theme

import com.nexoracloud.app.ui.presets.BgKind
import com.nexoracloud.app.ui.presets.CornerStyle
import com.nexoracloud.app.ui.presets.DensityStyle
import com.nexoracloud.app.ui.presets.FontStyleId
import com.nexoracloud.app.ui.presets.GlassLevel
import com.nexoracloud.app.ui.presets.LoaderKind
import com.nexoracloud.app.ui.presets.SurfaceStyle
import com.nexoracloud.app.ui.presets.TabStyle

/**
 * Kontrak netral antara tema dan penyimpanan pengaturan aplikasi.
 * 7 properti pertama sama dengan SettingsStore asli; sisanya punya nilai bawaan,
 * jadi SettingsStore lama cukup menambahkan ": ThemeSettings" + kata "override" tanpa fitur baru.
 * Implementasi penuh siap pakai: NxThemeStore.
 * Agar Compose ikut rekomposisi, backing field harus mutableStateOf.
 */
interface ThemeSettings {
    val themeId: UiThemeId
    val darkMode: DarkMode
    val motion: MotionLevel
    val animatedBg: Boolean
    val navLabels: Boolean
    val gridColumns: Int
    val cardAlpha: Float

    // ---- v2 ----
    val surface: SurfaceStyle get() = SurfaceStyle.GLASS
    /** null = pakai cardAlpha apa adanya. Bila diset, NxThemeStore sudah menyesuaikan cardAlpha. */
    val glass: GlassLevel? get() = null
    val tab: TabStyle get() = TabStyle.GLASS_FLOAT
    val corner: CornerStyle get() = CornerStyle.ROUND
    val bg: BgKind get() = BgKind.AUTO
    /** Path berkas foto latar di penyimpanan internal aplikasi (diisi lewat importBackground). */
    val bgImagePath: String? get() = null
    val bgDim: Float get() = 0.25f
    val bgBlurDp: Int get() = 0
    /** 1f = normal. Mengalikan alpha partikel latar. */
    val bgBrightness: Float get() = 1f
    /** 1f = normal. Mengalikan kecepatan partikel latar. */
    val bgSpeed: Float get() = 1f
    val loader: LoaderKind get() = LoaderKind.GOOGLE_DOTS
    /** Warna RGB 0xRRGGBB; null = aksen tema. */
    val accentOverride: Long? get() = null
    val radiusOverrideDp: Int? get() = null
    val density: DensityStyle get() = DensityStyle.COMFORTABLE
    val font: FontStyleId get() = FontStyleId.SYSTEM
    /** null = skala font sistem. small=1.0, medium=1.14, large=1.29 (setara 14/16/18px). */
    val textScale: Float? get() = null
}
