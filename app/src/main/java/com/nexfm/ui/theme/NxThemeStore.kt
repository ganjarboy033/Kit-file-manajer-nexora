package com.nexfm.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nexfm.ui.command.NxAction
import com.nexfm.ui.command.NxCommand
import com.nexfm.ui.command.NxRegistry
import com.nexfm.ui.presets.BgKind
import com.nexfm.ui.presets.BuildTarget
import com.nexfm.ui.presets.CornerStyle
import com.nexfm.ui.presets.DensityStyle
import com.nexfm.ui.presets.FontStyleId
import com.nexfm.ui.presets.GlassLevel
import com.nexfm.ui.presets.LoaderKind
import com.nexfm.ui.presets.MotionClip
import com.nexfm.ui.presets.SurfaceStyle
import com.nexfm.ui.presets.TabStyle
import java.io.File
import kotlin.random.Random

data class NxRunResult(val lines: List<String>, val errors: List<String>, val effects: List<NxAction>) {
    val ok: Boolean get() = errors.isEmpty()
}

/**
 * Penyimpanan tema siap pakai (SharedPreferences + mutableStateOf) sekaligus pelaksana perintah slash.
 *   val store = NxThemeStore(context)
 *   store.run("/theme kosmik /tab material you")
 */
class NxThemeStore(context: Context) : ThemeSettings {
    private val appContext = context.applicationContext
    private val sp = appContext.getSharedPreferences("nexora_theme_v2", Context.MODE_PRIVATE)

    private inline fun <reified E : Enum<E>> enumOf(key: String, default: E): E =
        runCatching { enumValueOf<E>(sp.getString(key, default.name) ?: default.name) }.getOrDefault(default)

    private inline fun <reified E : Enum<E>> enumOrNull(key: String): E? =
        sp.getString(key, null)?.let { s -> runCatching { enumValueOf<E>(s) }.getOrNull() }

    override var themeId: UiThemeId by mutableStateOf(enumOf("theme", UiThemeId.LIQUID)); private set
    override var darkMode: DarkMode by mutableStateOf(enumOf("dark", DarkMode.SYSTEM)); private set
    override var motion: MotionLevel by mutableStateOf(enumOf("motion", MotionLevel.PREMIUM)); private set
    override var animatedBg: Boolean by mutableStateOf(sp.getBoolean("animbg", true)); private set
    override var navLabels: Boolean by mutableStateOf(sp.getBoolean("navlabels", true)); private set
    override var gridColumns: Int by mutableStateOf(sp.getInt("cols", 3)); private set
    override var cardAlpha: Float by mutableStateOf(sp.getFloat("alpha", 0.62f)); private set

    override var surface: SurfaceStyle by mutableStateOf(enumOf("surface", SurfaceStyle.GLASS)); private set
    override var glass: GlassLevel? by mutableStateOf(enumOrNull<GlassLevel>("glass")); private set
    override var tab: TabStyle by mutableStateOf(enumOf("tab", TabStyle.GLASS_FLOAT)); private set
    override var corner: CornerStyle by mutableStateOf(enumOf("corner", CornerStyle.ROUND)); private set
    override var bg: BgKind by mutableStateOf(enumOf("bg", BgKind.AUTO)); private set
    override var bgImagePath: String? by mutableStateOf(sp.getString("bgpath", null)); private set
    override var bgDim: Float by mutableStateOf(sp.getFloat("dim", 0.25f)); private set
    override var bgBlurDp: Int by mutableStateOf(sp.getInt("blur", 0)); private set
    override var bgBrightness: Float by mutableStateOf(sp.getFloat("bright", 1f)); private set
    override var bgSpeed: Float by mutableStateOf(sp.getFloat("speed", 1f)); private set
    override var loader: LoaderKind by mutableStateOf(enumOf("loader", LoaderKind.GOOGLE_DOTS)); private set
    override var accentOverride: Long? by mutableStateOf(if (sp.contains("accent")) sp.getLong("accent", 0L) else null); private set
    override var radiusOverrideDp: Int? by mutableStateOf(if (sp.contains("radius")) sp.getInt("radius", 28) else null); private set
    override var density: DensityStyle by mutableStateOf(enumOf("density", DensityStyle.COMFORTABLE)); private set
    override var font: FontStyleId by mutableStateOf(enumOf("font", FontStyleId.SYSTEM)); private set
    override var textScale: Float? by mutableStateOf(if (sp.contains("tscale")) sp.getFloat("tscale", 1f) else null); private set

    /** Hanya untuk demo/galeri; tidak mempengaruhi tema. */
    var lottie: MotionClip by mutableStateOf(enumOf("lottie", MotionClip.HEART_POP)); private set
    var target: BuildTarget by mutableStateOf(enumOf("target", BuildTarget.NATIVE)); private set
    private var alphaUser: Boolean = sp.getBoolean("alphauser", false)

    // ------------------------------------------------------------------ custom skin ZIP
    var activeSkinId: String? by mutableStateOf(sp.getString("active_skin_id", null)); private set
    override var activeSkin: SkinManifest? by mutableStateOf(SkinManager.loadSkin(appContext, sp.getString("active_skin_id", null))); private set
    var installedSkins: List<SkinManifest> by mutableStateOf(SkinManager.listInstalledSkins(appContext)); private set
    override var useSkinWallpaper: Boolean by mutableStateOf(sp.getBoolean("skin_wallpaper", true)); private set

    // ------------------------------------------------------------------ v3 customisation options
    override var autoHideBars: Boolean by mutableStateOf(sp.getBoolean("v3_autohide", true)); private set
    override var showFullSinglePaneButton: Boolean by mutableStateOf(sp.getBoolean("v3_singlepane_btn", true)); private set
    override var doubleConfirmDelete: Boolean by mutableStateOf(sp.getBoolean("v3_double_del", true)); private set
    override var slideToConfirmDelete: Boolean by mutableStateOf(sp.getBoolean("v3_slide_del", true)); private set
    override var permanentDeleteWarning: Boolean by mutableStateOf(sp.getBoolean("v3_perm_warn", true)); private set
    override var openWithAdvancedActions: Boolean by mutableStateOf(sp.getBoolean("v3_openwith_adv", true)); private set
    override var showTopBarFilters: Boolean by mutableStateOf(sp.getBoolean("v3_topbar_filters", true)); private set
    override var showQuickCompareSync: Boolean by mutableStateOf(sp.getBoolean("v3_compare_sync", true)); private set
    override var uiGlassMode: String by mutableStateOf(sp.getString("v3_glass_mode", "glass") ?: "glass"); private set
    override var dialogBgOpacity: Float by mutableStateOf(sp.getFloat("v3_dlg_bg_op", 0.94f)); private set
    override var dialogScrimOpacity: Float by mutableStateOf(sp.getFloat("v3_dlg_scrim_op", 0.48f)); private set
    override var dialogCornerRadius: Int by mutableStateOf(sp.getInt("v3_dlg_radius", 16)); private set
    override var dialogFineBorder: Boolean by mutableStateOf(sp.getBoolean("v3_dlg_border", true)); private set
    override var notifMode: String by mutableStateOf(sp.getString("v3_notif_mode", "island") ?: "island"); private set
    override var showTopBarTaskLoader: Boolean by mutableStateOf(sp.getBoolean("v3_task_loader", true)); private set
    override var notifDurationSec: Int by mutableStateOf(sp.getInt("v3_notif_dur", 3)); private set
    override var wallpaperOpacity: Float by mutableStateOf(sp.getFloat("v3_wall_op", 0.28f)); private set
    override var customSkinIconsEnabled: Boolean by mutableStateOf(sp.getBoolean("v3_skin_icons", true)); private set
    override var autoHideTarget: String by mutableStateOf(sp.getString("v3_autohide_target", "both") ?: "both"); private set
    override var autoHideSensitivityPx: Int by mutableStateOf(sp.getInt("v3_autohide_sens", 36)); private set
    override var allowMinimizeTasks: Boolean by mutableStateOf(sp.getBoolean("v3_allow_min_task", true)); private set
    override var openResultsInTab: Boolean by mutableStateOf(sp.getBoolean("v3_results_tab", true)); private set
    override var fastEngineParallel: Boolean by mutableStateOf(sp.getBoolean("v3_fast_engine", true)); private set
    override var archivePreviewEnabled: Boolean by mutableStateOf(sp.getBoolean("v3_arc_preview", true)); private set
    override var syncWithWallpaper: Boolean by mutableStateOf(sp.getBoolean("v3_sync_wallpaper", false)); private set
    override var tooltipsEnabled: Boolean by mutableStateOf(sp.getBoolean("v3_tooltips", true)); private set
    override var skinRevision: Int by mutableIntStateOf(0); private set
    override var autoApplySkin: Boolean by mutableStateOf(sp.getBoolean("v3_auto_apply_skin", false)); private set
    override var extraDestPicker: Boolean by mutableStateOf(sp.getBoolean("v3_extra_dest", true)); private set
    override var notifyOpFailure: Boolean by mutableStateOf(sp.getBoolean("v3_notify_fail", true)); private set

    // ------------------------------------------------------------------ perintah
    fun run(command: String): NxRunResult {
        val parsed = NxCommand.parse(command)
        val applied = apply(parsed.actions)
        return NxRunResult(applied.lines, parsed.errors + applied.errors, applied.effects)
    }

    fun apply(actions: List<NxAction>): NxRunResult {
        val lines = mutableListOf<String>()
        val errors = mutableListOf<String>()
        val effects = mutableListOf<NxAction>()
        for (a in actions) {
            when (a) {
                is NxAction.Say -> lines += a.text
                is NxAction.Reset -> { resetInternal(); lines += "Dikembalikan ke bawaan Nexora." }
                is NxAction.Random -> lines += randomize()
                is NxAction.Export, is NxAction.Install, is NxAction.Ui -> effects += a
                is NxAction.Set -> setValue(a.key, a.value)?.let { lines += it }
            }
        }
        save()
        return NxRunResult(lines, errors, effects)
    }

    private fun slugLabel(domain: String, id: String): String =
        NxRegistry.items[domain]?.firstOrNull { it.id == id }?.label ?: id

    private fun setValue(key: String, v: Any?): String? {
        fun slug() = v as? String
        when (key) {
            "theme" -> {
                val id = UiThemeId.fromSlug(slug()) ?: return "Tema tidak dikenal: $v"
                themeId = id
                if (!alphaUser) cardAlpha = metaFor(id).suggestedAlpha ?: 0.62f
                return "tema → ${slugLabel("theme", id.slug)}"
            }
            "mode" -> { darkMode = runCatching { DarkMode.valueOf(slug()!!.uppercase()) }.getOrNull() ?: return "Mode tidak valid"; return "mode → $v" }
            "surface" -> { surface = SurfaceStyle.fromSlug(slug()) ?: return "Surface tidak valid: $v"; return "surface → ${surface.label}" }
            "glass" -> {
                val g = GlassLevel.fromSlug(slug()) ?: return "Level kaca tidak valid: $v"
                glass = g
                // Native tidak memakai blur sungguhan (sengaja, demi performa); level kaca hanya mengatur alpha kartu.
                val al = when (g) { GlassLevel.OFF -> 1f; GlassLevel.SUBTLE -> 0.92f; GlassLevel.DEEP -> 0.84f }
                cardAlpha = al; alphaUser = true
                return "glass → ${g.label} (alpha $al)"
            }
            "tab" -> { tab = TabStyle.fromSlug(slug()) ?: return "Gaya tab tidak valid: $v"; return "tab → ${tab.label}" }
            "corner" -> { corner = CornerStyle.fromSlug(slug()) ?: return "Sudut tidak valid: $v"; return "sudut → ${corner.label}" }
            "bg" -> { bg = BgKind.fromSlug(slug()) ?: return "Latar tidak valid: $v"; return "latar → ${bg.label}" }
            "loader" -> { loader = LoaderKind.fromSlug(slug()) ?: return "Loader tidak valid: $v"; return "loader → ${loader.label}" }
            "lottie" -> { lottie = MotionClip.fromSlug(slug()) ?: return "Animasi tidak valid: $v"; return "animasi → ${lottie.label}" }
            "motion" -> { motion = runCatching { MotionLevel.valueOf(slug()!!.uppercase()) }.getOrNull() ?: return "Motion tidak valid"; return "gerak → $v" }
            "density" -> { density = DensityStyle.fromSlug(slug()) ?: return "Density tidak valid"; return "density → ${density.label}" }
            "font" -> { font = FontStyleId.fromSlug(slug()) ?: return "Font tidak valid"; return "font → ${font.label}" }
            "target" -> { target = BuildTarget.fromSlug(slug()) ?: return "Target tidak valid"; return "target → ${target.slug}" }
            "accent" -> {
                accentOverride = (v as? String)?.removePrefix("#")?.toLongOrNull(16)
                return "aksen → ${v ?: "bawaan tema"}"
            }
            "radius" -> { radiusOverrideDp = (v as? Number)?.toInt(); return "radius → $v" }
            "alpha" -> { cardAlpha = (v as Number).toFloat(); alphaUser = true; return "alpha → $v" }
            "grid" -> { gridColumns = (v as Number).toInt(); return "grid → $v" }
            "labels" -> { navLabels = v as Boolean; return "label tab → $v" }
            "animbg" -> { animatedBg = v as Boolean; return "animasi latar → $v" }
            "dim" -> { bgDim = (v as Number).toFloat(); return "dim → $v" }
            "blur" -> { bgBlurDp = (v as Number).toInt(); return "blur → $v" }
            "bgSpeed" -> { bgSpeed = (v as Number).toFloat() / 100f; return "kecepatan → $v%" }
            "bgBright" -> { bgBrightness = (v as Number).toFloat() / 100f; return "kecerahan → $v%" }
            "textSize" -> {
                textScale = when (v as? String) { "small" -> 1f; "medium" -> 1.14f; "large" -> 1.29f; else -> null }
                return "ukuran teks → ${v ?: "sistem"}"
            }
            "engine" -> return "engine hanya untuk versi web (native sudah memakai Canvas)."
            "photoUrl" -> return "URL foto tidak dipakai di native; pakai /bg photo lalu pilih foto dari galeri."
        }
        return null
    }

    fun setCustomTextScale(scale: Float?) {
        textScale = scale?.coerceIn(0.80f, 1.45f)
        save()
    }

    private fun randomize(): String {
        val r = Random.Default
        val themes = ThemePacks.filter { metaFor(it.id).category != "transparent" }
        themeId = themes.random(r).id
        surface = SurfaceStyle.entries.random(r); tab = TabStyle.entries.random(r)
        corner = CornerStyle.entries.random(r); loader = LoaderKind.entries.random(r)
        bg = BgKind.entries.filter { it != BgKind.PHOTO }.random(r)
        darkMode = if (r.nextBoolean()) DarkMode.DARK else DarkMode.LIGHT
        glass = null; alphaUser = false; cardAlpha = metaFor(themeId).suggestedAlpha ?: 0.62f
        return "Acak: ${packFor(themeId).name} / ${surface.label} / ${tab.label}"
    }

    private fun resetInternal() {
        themeId = UiThemeId.LIQUID; darkMode = DarkMode.SYSTEM; motion = MotionLevel.PREMIUM; animatedBg = true; navLabels = true
        gridColumns = 3; cardAlpha = 0.62f; surface = SurfaceStyle.GLASS; glass = null; tab = TabStyle.GLASS_FLOAT
        corner = CornerStyle.ROUND; bg = BgKind.AUTO; bgDim = 0.25f; bgBlurDp = 0; bgBrightness = 1f; bgSpeed = 1f
        loader = LoaderKind.GOOGLE_DOTS; accentOverride = null; radiusOverrideDp = null; density = DensityStyle.COMFORTABLE
        font = FontStyleId.SYSTEM; textScale = null; alphaUser = false
    }

    // ------------------------------------------------------------------ foto latar
    /** Salin + kecilkan foto pilihan pengguna ke penyimpanan internal, lalu aktifkan latar foto. Panggil dari coroutine IO. */
    fun importBackground(uri: Uri, maxSide: Int = 1600): Boolean = runCatching {
        val resolver = appContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return false
        val file = File(appContext.filesDir, "nx_bg_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bgImagePath?.let { File(it).delete() }
        bgImagePath = file.absolutePath
        bg = BgKind.PHOTO
        save()
        true
    }.getOrDefault(false)

    fun clearBackground() {
        bgImagePath?.let { File(it).delete() }
        bgImagePath = null
        if (bg == BgKind.PHOTO) bg = BgKind.AUTO
        save()
    }

    // ------------------------------------------------------------------ manajemen skin ZIP
    fun refreshSkins() {
        installedSkins = SkinManager.listInstalledSkins(appContext)
        activeSkin = SkinManager.loadSkin(appContext, activeSkinId)
        if (activeSkin == null && activeSkinId != null) {
            activeSkinId = null
            save()
        }
    }

    fun importSkin(uri: Uri): Result<SkinManifest> {
        return importSkinWithReport(uri).map { it.manifest }
    }

    fun importSkinWithReport(uri: Uri): Result<SkinImportReport> {
        val res = SkinManager.importSkinZipWithReport(appContext, uri)
        res.onSuccess { report ->
            installedSkins = SkinManager.listInstalledSkins(appContext)
            activeSkinId = report.manifest.id
            activeSkin = report.manifest
            wallpaperOpacity = report.manifest.backdropOpacity.coerceIn(0.05f, 0.85f)
            if (report.manifest.syncWithWallpaperDefault) syncWithWallpaper = true
            skinRevision++
            save()
        }
        return res
    }

    /** Muat ulang seluruh preferensi dari SharedPreferences (dipakai setelah Restore backup). */
    fun reloadFromPrefs() {
        themeId = enumOf("theme", UiThemeId.LIQUID)
        darkMode = enumOf("dark", DarkMode.SYSTEM)
        motion = enumOf("motion", MotionLevel.PREMIUM)
        animatedBg = sp.getBoolean("animbg", true)
        navLabels = sp.getBoolean("navlabels", true)
        gridColumns = sp.getInt("cols", 3)
        cardAlpha = sp.getFloat("alpha", 0.62f)
        surface = enumOf("surface", SurfaceStyle.GLASS)
        glass = enumOrNull<GlassLevel>("glass")
        tab = enumOf("tab", TabStyle.GLASS_FLOAT)
        corner = enumOf("corner", CornerStyle.ROUND)
        bg = enumOf("bg", BgKind.AUTO)
        bgImagePath = sp.getString("bgpath", null)
        bgDim = sp.getFloat("dim", 0.25f)
        bgBlurDp = sp.getInt("blur", 0)
        bgBrightness = sp.getFloat("bright", 1f)
        bgSpeed = sp.getFloat("speed", 1f)
        loader = enumOf("loader", LoaderKind.GOOGLE_DOTS)
        accentOverride = if (sp.contains("accent")) sp.getLong("accent", 0L) else null
        radiusOverrideDp = if (sp.contains("radius")) sp.getInt("radius", 28) else null
        density = enumOf("density", DensityStyle.COMFORTABLE)
        font = enumOf("font", FontStyleId.SYSTEM)
        textScale = if (sp.contains("tscale")) sp.getFloat("tscale", 1f) else null
        alphaUser = sp.getBoolean("alphauser", false)
        activeSkinId = sp.getString("active_skin_id", null)
        useSkinWallpaper = sp.getBoolean("skin_wallpaper", true)
        autoHideBars = sp.getBoolean("v3_autohide", true)
        showFullSinglePaneButton = sp.getBoolean("v3_singlepane_btn", true)
        doubleConfirmDelete = sp.getBoolean("v3_double_del", true)
        slideToConfirmDelete = sp.getBoolean("v3_slide_del", true)
        permanentDeleteWarning = sp.getBoolean("v3_perm_warn", true)
        openWithAdvancedActions = sp.getBoolean("v3_openwith_adv", true)
        showTopBarFilters = sp.getBoolean("v3_topbar_filters", true)
        showQuickCompareSync = sp.getBoolean("v3_compare_sync", true)
        uiGlassMode = sp.getString("v3_glass_mode", "glass") ?: "glass"
        dialogBgOpacity = sp.getFloat("v3_dlg_bg_op", 0.94f)
        dialogScrimOpacity = sp.getFloat("v3_dlg_scrim_op", 0.48f)
        dialogCornerRadius = sp.getInt("v3_dlg_radius", 16)
        dialogFineBorder = sp.getBoolean("v3_dlg_border", true)
        notifMode = sp.getString("v3_notif_mode", "island") ?: "island"
        showTopBarTaskLoader = sp.getBoolean("v3_task_loader", true)
        notifDurationSec = sp.getInt("v3_notif_dur", 3)
        wallpaperOpacity = sp.getFloat("v3_wall_op", 0.28f)
        customSkinIconsEnabled = sp.getBoolean("v3_skin_icons", true)
        autoHideTarget = sp.getString("v3_autohide_target", "both") ?: "both"
        autoHideSensitivityPx = sp.getInt("v3_autohide_sens", 36)
        allowMinimizeTasks = sp.getBoolean("v3_allow_min_task", true)
        openResultsInTab = sp.getBoolean("v3_results_tab", true)
        fastEngineParallel = sp.getBoolean("v3_fast_engine", true)
        archivePreviewEnabled = sp.getBoolean("v3_arc_preview", true)
        syncWithWallpaper = sp.getBoolean("v3_sync_wallpaper", false)
        tooltipsEnabled = sp.getBoolean("v3_tooltips", true)
        autoApplySkin = sp.getBoolean("v3_auto_apply_skin", false)
        extraDestPicker = sp.getBoolean("v3_extra_dest", true)
        notifyOpFailure = sp.getBoolean("v3_notify_fail", true)
        SkinManager.clearIconCache()
        skinRevision++
        refreshSkins()
    }

    fun applySkin(skinId: String): Boolean {
        val loaded = SkinManager.loadSkin(appContext, skinId) ?: return false
        SkinManager.clearIconCache()
        activeSkinId = loaded.id
        activeSkin = loaded
        skinRevision++
        save()
        return true
    }

    fun clearSkin() {
        SkinManager.clearIconCache()
        activeSkinId = null
        activeSkin = null
        skinRevision++
        save()
    }

    fun deleteSkin(skinId: String): Boolean {
        val ok = SkinManager.deleteSkin(appContext, skinId)
        if (activeSkinId == skinId) {
            activeSkinId = null
            activeSkin = null
        }
        installedSkins = SkinManager.listInstalledSkins(appContext)
        skinRevision++
        save()
        return ok
    }

    fun setSkinWallpaperEnabled(enabled: Boolean) {
        useSkinWallpaper = enabled
        save()
    }

    fun setV3Setting(key: String, value: Any) {
        when (key) {
            "autohide" -> autoHideBars = value as Boolean
            "singlepane_btn" -> showFullSinglePaneButton = value as Boolean
            "double_del" -> doubleConfirmDelete = value as Boolean
            "slide_del" -> slideToConfirmDelete = value as Boolean
            "perm_warn" -> permanentDeleteWarning = value as Boolean
            "openwith_adv" -> openWithAdvancedActions = value as Boolean
            "topbar_filters" -> showTopBarFilters = value as Boolean
            "compare_sync" -> showQuickCompareSync = value as Boolean
            "glass_mode" -> uiGlassMode = value as String
            "dlg_bg_op" -> dialogBgOpacity = (value as Number).toFloat()
            "dlg_scrim_op" -> dialogScrimOpacity = (value as Number).toFloat()
            "dlg_radius" -> dialogCornerRadius = (value as Number).toInt()
            "dlg_border" -> dialogFineBorder = value as Boolean
            "notif_mode" -> notifMode = value as String
            "task_loader" -> showTopBarTaskLoader = value as Boolean
            "notif_dur" -> notifDurationSec = (value as Number).toInt()
            "wall_op" -> wallpaperOpacity = (value as Number).toFloat()
            "skin_icons" -> customSkinIconsEnabled = value as Boolean
            "autohide_target" -> autoHideTarget = value as String
            "autohide_sens" -> autoHideSensitivityPx = (value as Number).toInt()
            "allow_min_task" -> allowMinimizeTasks = value as Boolean
            "results_tab" -> openResultsInTab = value as Boolean
            "fast_engine" -> fastEngineParallel = value as Boolean
            "arc_preview" -> archivePreviewEnabled = value as Boolean
            "sync_wallpaper" -> syncWithWallpaper = value as Boolean
            "tooltips" -> tooltipsEnabled = value as Boolean
            "auto_apply_skin" -> autoApplySkin = value as Boolean
            "extra_dest" -> extraDestPicker = value as Boolean
            "notify_fail" -> notifyOpFailure = value as Boolean
        }
        save()
    }

    // ------------------------------------------------------------------ simpan
    private fun save() {
        sp.edit().apply {
            putString("theme", themeId.name); putString("dark", darkMode.name); putString("motion", motion.name)
            putBoolean("animbg", animatedBg); putBoolean("navlabels", navLabels); putInt("cols", gridColumns); putFloat("alpha", cardAlpha)
            putString("surface", surface.name); putString("tab", tab.name); putString("corner", corner.name); putString("bg", bg.name)
            putString("loader", loader.name); putString("density", density.name); putString("font", font.name)
            putString("lottie", lottie.name); putString("target", target.name)
            glass?.let { putString("glass", it.name) } ?: remove("glass")
            bgImagePath?.let { putString("bgpath", it) } ?: remove("bgpath")
            putFloat("dim", bgDim); putInt("blur", bgBlurDp); putFloat("bright", bgBrightness); putFloat("speed", bgSpeed)
            accentOverride?.let { putLong("accent", it) } ?: remove("accent")
            radiusOverrideDp?.let { putInt("radius", it) } ?: remove("radius")
            textScale?.let { putFloat("tscale", it) } ?: remove("tscale")
            putBoolean("alphauser", alphaUser)
            activeSkinId?.let { putString("active_skin_id", it) } ?: remove("active_skin_id")
            putBoolean("skin_wallpaper", useSkinWallpaper)
            putBoolean("v3_autohide", autoHideBars)
            putBoolean("v3_singlepane_btn", showFullSinglePaneButton)
            putBoolean("v3_double_del", doubleConfirmDelete)
            putBoolean("v3_slide_del", slideToConfirmDelete)
            putBoolean("v3_perm_warn", permanentDeleteWarning)
            putBoolean("v3_openwith_adv", openWithAdvancedActions)
            putBoolean("v3_topbar_filters", showTopBarFilters)
            putBoolean("v3_compare_sync", showQuickCompareSync)
            putString("v3_glass_mode", uiGlassMode)
            putFloat("v3_dlg_bg_op", dialogBgOpacity)
            putFloat("v3_dlg_scrim_op", dialogScrimOpacity)
            putInt("v3_dlg_radius", dialogCornerRadius)
            putBoolean("v3_dlg_border", dialogFineBorder)
            putString("v3_notif_mode", notifMode)
            putBoolean("v3_task_loader", showTopBarTaskLoader)
            putInt("v3_notif_dur", notifDurationSec)
            putFloat("v3_wall_op", wallpaperOpacity)
            putBoolean("v3_skin_icons", customSkinIconsEnabled)
            putString("v3_autohide_target", autoHideTarget)
            putInt("v3_autohide_sens", autoHideSensitivityPx)
            putBoolean("v3_allow_min_task", allowMinimizeTasks)
            putBoolean("v3_results_tab", openResultsInTab)
            putBoolean("v3_fast_engine", fastEngineParallel)
            putBoolean("v3_arc_preview", archivePreviewEnabled)
            putBoolean("v3_sync_wallpaper", syncWithWallpaper)
            putBoolean("v3_tooltips", tooltipsEnabled)
            putBoolean("v3_auto_apply_skin", autoApplySkin)
            putBoolean("v3_extra_dest", extraDestPicker)
            putBoolean("v3_notify_fail", notifyOpFailure)
        }.apply()
    }

    /** Skrip JS untuk menyinkronkan halaman WebView (mode semi). Hanya memuat slug enum dan angka, aman disuntik. */
    fun webAttributes(): String {
        val dark = when (darkMode) { DarkMode.SYSTEM -> "system"; DarkMode.LIGHT -> "light"; DarkMode.DARK -> "dark" }
        val m = motion.name.lowercase()
        val sb = StringBuilder("(function(){var h=document.documentElement;")
        fun at(k: String, v: String) = sb.append("h.setAttribute('data-nx-$k','$v');")
        at("theme", themeId.slug); at("mode", dark); at("surface", surface.slug); at("tab", tab.slug); at("corner", corner.slug)
        at("bg", bg.slug); at("motion", m); at("density", density.slug); at("font", font.slug)
        at("labels", if (navLabels) "on" else "off"); at("animbg", if (animatedBg) "on" else "off")
        sb.append(if (glass != null) "h.setAttribute('data-nx-glass','${glass!!.slug}');" else "h.removeAttribute('data-nx-glass');")
        sb.append("h.style.setProperty('--nx-alpha','$cardAlpha');h.style.setProperty('--nx-cols','$gridColumns');")
        sb.append("h.style.setProperty('--nx-bright','$bgBrightness');h.style.setProperty('--nx-bgspeed','$bgSpeed');")
        val acc = accentOverride
        if (acc != null) sb.append("h.style.setProperty('--nx-accent','#${"%06X".format(acc and 0xFFFFFF)}');")
        else sb.append("h.style.removeProperty('--nx-accent');")
        sb.append("})();")
        return sb.toString()
    }
}
