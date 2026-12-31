package com.nexfm.ui.theme

import com.nexfm.ui.presets.BgKind
import com.nexfm.ui.presets.CornerStyle
import com.nexfm.ui.presets.DensityStyle
import com.nexfm.ui.presets.FontStyleId
import com.nexfm.ui.presets.GlassLevel
import com.nexfm.ui.presets.LoaderKind
import com.nexfm.ui.presets.SurfaceStyle
import com.nexfm.ui.presets.TabStyle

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
    /** Paket skin ZIP aktif (opsional); null = gunakan tema bawaan NexFM. */
    val activeSkin: SkinManifest? get() = null
    /** Aktifkan wallpaper dari paket skin (jika tersedia) dengan opacity rendah. */
    val useSkinWallpaper: Boolean get() = false
    // ---- v3 (UX, Security & Customization) ----
    val autoHideBars: Boolean get() = true
    val showFullSinglePaneButton: Boolean get() = true
    val doubleConfirmDelete: Boolean get() = true
    val slideToConfirmDelete: Boolean get() = true
    val permanentDeleteWarning: Boolean get() = true
    val openWithAdvancedActions: Boolean get() = true
    val showTopBarFilters: Boolean get() = true
    val showQuickCompareSync: Boolean get() = true
    val uiGlassMode: String get() = "glass" // solid, glass, translucent
    val dialogBgOpacity: Float get() = 0.94f
    val dialogScrimOpacity: Float get() = 0.48f
    val dialogCornerRadius: Int get() = 16
    val dialogFineBorder: Boolean get() = true
    val notifMode: String get() = "island" // island, snackbar, dialog, toast
    val showTopBarTaskLoader: Boolean get() = true
    val notifDurationSec: Int get() = 3
    val wallpaperOpacity: Float get() = 0.28f
    val customSkinIconsEnabled: Boolean get() = true
    val autoHideTarget: String get() = "both" // both, top, bottom
    val autoHideSensitivityPx: Int get() = 36
    val allowMinimizeTasks: Boolean get() = true
    val openResultsInTab: Boolean get() = true
    val fastEngineParallel: Boolean get() = true
    val archivePreviewEnabled: Boolean get() = true
    /** Checkbox "Samakan dengan Wallpaper" — sinkronkan latar belakang dengan wallpaper aktif. */
    val syncWithWallpaper: Boolean get() = false
    /** Tooltip tekan-lama (long-press) tunggal & ganda untuk tombol fitur. */
    val tooltipsEnabled: Boolean get() = true
    /** Counter revisi cache-busting untuk reload ikon skin ZIP secara instan. */
    val skinRevision: Int get() = 0
    /** Terapkan skin otomatis saat membuka/membagikan file ZIP skin dari luar. Default OFF. */
    val autoApplySkin: Boolean get() = false
    /** Tampilkan tombol tujuan tambahan ('Ke panel ini' & 'Pilih tujuan…'). Default ON. */
    val extraDestPicker: Boolean get() = true
    /** Kirim notifikasi saat operasi file gagal (dengan dialog detail jika diblokir). Default ON. */
    val notifyOpFailure: Boolean get() = true
}
