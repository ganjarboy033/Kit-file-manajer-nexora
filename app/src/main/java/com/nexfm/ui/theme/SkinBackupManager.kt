package com.nexfm.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class RestoreReport(
    val themePrefsRestored: Int,
    val archivePrefsRestored: Int,
    val skinsRestored: Int,
) {
    fun summaryText(): String =
        "Backup dipulihkan: $themePrefsRestored pengaturan tema, $archivePrefsRestored pengaturan arsip, $skinsRestored skin terpasang."
}

/**
 * Pengelola Ekspor Skin Aktif ke ZIP, Backup Penuh (Tema + Pengaturan Arsip + Semua Skin),
 * dan Pulihkan Backup (Restore) dengan validasi Zip Slip & penulisan prefs bertipe.
 */
object SkinBackupManager {
    private const val THEME_PREFS = "nexora_theme_v2"
    private const val ARCHIVE_PREFS = "archive_prefs"
    private const val SET_PREFS = "set"
    private const val OPENWITH_PREFS = "openwith_prefs"
    private const val BACKUP_META = "nexora_backup_meta.json"
    private const val THEME_JSON = "backup_theme_prefs.json"
    private const val ARCHIVE_JSON = "backup_archive_prefs.json"
    private const val SET_JSON = "backup_app_settings.json"
    private const val OPENWITH_JSON = "backup_openwith_prefs.json"
    private const val MAX_RESTORE_BYTES = 80L * 1024L * 1024L

    private fun colorHex(c: Color): String = String.format(Locale.ROOT, "#%06X", c.toArgb() and 0xFFFFFF)

    private fun buildManifestJson(store: NxThemeStore, baseSkin: SkinManifest?, isDark: Boolean): JSONObject {
        val pack = packFor(store.themeId)
        val pal = if (isDark) pack.dark else pack.light
        val sp = baseSkin?.palette
        val accentColor = store.accentOverride?.let { Color(0xFF000000L or (it and 0xFFFFFF)) }
            ?: sp?.accentPrimary
            ?: pack.accent

        return JSONObject().apply {
            put("id", baseSkin?.id ?: "nexfm_export_${pack.id.slug}")
            put("name", baseSkin?.name ?: "${pack.name} (Export)")
            put("version", baseSkin?.version ?: "2.1.0")
            put("min_app_version", "1.0")
            put("theme_mode", when (store.darkMode) {
                DarkMode.DARK -> "dark"
                DarkMode.LIGHT -> "light"
                DarkMode.SYSTEM -> baseSkin?.themeMode ?: "system"
            })
            put("backdrop_opacity", store.wallpaperOpacity.toDouble())
            if (baseSkin?.wallpaperFile != null) {
                put("wallpaper", "wallpapers/${baseSkin.wallpaperFile.name}")
            }
            if (baseSkin?.badgeFile != null) {
                put("badge", "badges/${baseSkin.badgeFile.name}")
            }
            put("custom_overrides", JSONObject().apply {
                put("dialog_bg_opacity", store.dialogBgOpacity.toDouble())
                put("dialog_scrim_opacity", store.dialogScrimOpacity.toDouble())
                put("dialog_corner_radius", store.dialogCornerRadius)
                put("dialog_fine_border", store.dialogFineBorder)
                put("card_alpha", store.cardAlpha.toDouble())
                put("skin_icons_enabled", store.customSkinIconsEnabled)
            })
            put("palette", JSONObject().apply {
                put("bg_primary", colorHex(sp?.bgPrimary ?: pal.bg))
                put("bg_secondary", colorHex(sp?.bgSecondary ?: pal.variant))
                put("surface_card", colorHex(sp?.surfaceCard ?: pal.surface))
                put("accent_primary", colorHex(accentColor))
                put("accent_light", colorHex(sp?.accentLight ?: pal.mesh1))
                put("accent_silver", colorHex(sp?.accentSilver ?: pal.mesh2))
                put("text_primary", colorHex(sp?.textPrimary ?: pal.text))
                put("text_secondary", colorHex(sp?.textSecondary ?: pal.mesh3))
                put("text_muted", colorHex(sp?.textMuted ?: pal.muted))
                put("danger", colorHex(sp?.danger ?: Color(0xFFEF4444)))
                put("success", colorHex(sp?.success ?: Color(0xFF22C55E)))
            })
        }
    }

    /** Ekspor skin aktif (beserta kustomisasi pengguna) menjadi file ZIP yang bisa dibagikan. */
    fun exportActiveSkinZip(context: Context, store: NxThemeStore, outUri: Uri): Result<String> = runCatching {
        val out = context.applicationContext.contentResolver.openOutputStream(outUri)
            ?: throw IllegalStateException("Tidak dapat membuka lokasi tujuan ekspor")
        val baseSkin = store.activeSkin
        val isDark = store.darkMode != DarkMode.LIGHT
        val manifestJson = buildManifestJson(store, baseSkin, isDark)
        var entryCount = 0

        out.use { rawOut ->
            ZipOutputStream(BufferedOutputStream(rawOut, 32 * 1024)).use { zos ->
                // Selalu tulis skin_manifest.json yang sudah disinkronkan dengan kustomisasi terbaru
                zos.putNextEntry(ZipEntry("skin_manifest.json"))
                zos.write(manifestJson.toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
                entryCount++

                val rootDir = baseSkin?.rootDir
                if (rootDir != null && rootDir.isDirectory) {
                    rootDir.walkTopDown().filter { it.isFile && it.name != "skin_manifest.json" }.forEach { f ->
                        val rel = f.relativeTo(rootDir).invariantSeparatorsPath
                        zos.putNextEntry(ZipEntry(rel))
                        FileInputStream(f).use { it.copyTo(zos) }
                        zos.closeEntry()
                        entryCount++
                    }
                } else {
                    zos.putNextEntry(ZipEntry("README.md"))
                    val readme = "Paket skin diekspor dari GZ Manager (${manifestJson.optString("name")}).\n"
                    zos.write(readme.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                    entryCount++
                }
            }
        }
        "Skin \"${manifestJson.optString("name")}\" berhasil diekspor ($entryCount berkas)"
    }

    private fun serializePrefs(sp: SharedPreferences): JSONObject {
        val root = JSONObject()
        sp.all.forEach { (key, value) ->
            if (value == null) return@forEach
            val item = JSONObject()
            when (value) {
                is Boolean -> { item.put("t", "bool"); item.put("v", value) }
                is Int -> { item.put("t", "int"); item.put("v", value) }
                is Long -> { item.put("t", "long"); item.put("v", value) }
                is Float -> { item.put("t", "float"); item.put("v", value.toDouble()) }
                is String -> { item.put("t", "string"); item.put("v", value) }
                else -> return@forEach
            }
            root.put(key, item)
        }
        return root
    }

    private fun applyPrefsJson(sp: SharedPreferences, json: JSONObject): Int {
        val edit = sp.edit()
        var count = 0
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val item = json.optJSONObject(key) ?: continue
            when (item.optString("t")) {
                "bool" -> { edit.putBoolean(key, item.optBoolean("v")); count++ }
                "int" -> { edit.putInt(key, item.optInt("v")); count++ }
                "long" -> { edit.putLong(key, item.optLong("v")); count++ }
                "float" -> { edit.putFloat(key, item.optDouble("v").toFloat()); count++ }
                "string" -> { edit.putString(key, item.optString("v")); count++ }
            }
        }
        edit.apply()
        return count
    }

    /** Backup seluruh pengaturan tema, pengaturan arsip, dan semua skin terpasang ke satu ZIP. */
    fun backupAllToZip(context: Context, outUri: Uri): Result<String> = runCatching {
        val app = context.applicationContext
        val out = app.contentResolver.openOutputStream(outUri)
            ?: throw IllegalStateException("Tidak dapat membuka tujuan file backup")
        val themeSp = app.getSharedPreferences(THEME_PREFS, Context.MODE_PRIVATE)
        val archiveSp = app.getSharedPreferences(ARCHIVE_PREFS, Context.MODE_PRIVATE)
        val setSp = app.getSharedPreferences(SET_PREFS, Context.MODE_PRIVATE)
        val openWithSp = app.getSharedPreferences(OPENWITH_PREFS, Context.MODE_PRIVATE)
        val skinsRoot = SkinManager.skinsRoot(app)
        var skinFiles = 0

        out.use { rawOut ->
            ZipOutputStream(BufferedOutputStream(rawOut, 32 * 1024)).use { zos ->
                val meta = JSONObject().apply {
                    put("app", "NexFM")
                    put("format_version", 2)
                    put("created_at", System.currentTimeMillis())
                }
                zos.putNextEntry(ZipEntry(BACKUP_META))
                zos.write(meta.toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry(THEME_JSON))
                zos.write(serializePrefs(themeSp).toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry(ARCHIVE_JSON))
                zos.write(serializePrefs(archiveSp).toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry(SET_JSON))
                zos.write(serializePrefs(setSp).toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry(OPENWITH_JSON))
                zos.write(serializePrefs(openWithSp).toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                if (skinsRoot.isDirectory) {
                    skinsRoot.walkTopDown().filter { it.isFile }.forEach { f ->
                        val rel = "skins/" + f.relativeTo(skinsRoot).invariantSeparatorsPath
                        zos.putNextEntry(ZipEntry(rel))
                        FileInputStream(f).use { it.copyTo(zos) }
                        zos.closeEntry()
                        skinFiles++
                    }
                }
            }
        }
        "Backup berhasil disimpan ($skinFiles berkas skin & seluruh pengaturan tema/arsip)"
    }

    /** Pulihkan backup ZIP ke aplikasi dengan proteksi Zip Slip & validasi metadata. */
    fun restoreBackupFromZip(context: Context, inUri: Uri, store: NxThemeStore): Result<RestoreReport> = runCatching {
        val app = context.applicationContext
        val tempDir = File(app.cacheDir, "skin_restore_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val stream = app.contentResolver.openInputStream(inUri)
                ?: throw IllegalStateException("Tidak dapat membuka file backup")
            var totalBytes = 0L
            stream.use { rawIn ->
                ZipInputStream(rawIn).use { zis ->
                    val buf = ByteArray(8192)
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val outFile = File(tempDir, entry.name)
                        if (!isChildPath(outFile, tempDir)) {
                            throw SecurityException("File backup tidak aman (path traversal)")
                        }
                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos ->
                                while (true) {
                                    val r = zis.read(buf)
                                    if (r <= 0) break
                                    totalBytes += r
                                    if (totalBytes > MAX_RESTORE_BYTES) {
                                        throw IllegalStateException("Ukuran file backup melebihi batas aman")
                                    }
                                    fos.write(buf, 0, r)
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            val metaFile = File(tempDir, BACKUP_META)
            val themeFile = File(tempDir, THEME_JSON)
            if (!metaFile.isFile && !themeFile.isFile) {
                throw IllegalArgumentException("File ini bukan backup tema/skin GZ Manager yang valid")
            }

            var themeCount = 0
            if (themeFile.isFile) {
                val json = JSONObject(themeFile.readText(Charsets.UTF_8))
                themeCount = applyPrefsJson(app.getSharedPreferences(THEME_PREFS, Context.MODE_PRIVATE), json)
            }

            var archiveCount = 0
            val archiveFile = File(tempDir, ARCHIVE_JSON)
            if (archiveFile.isFile) {
                val json = JSONObject(archiveFile.readText(Charsets.UTF_8))
                archiveCount = applyPrefsJson(app.getSharedPreferences(ARCHIVE_PREFS, Context.MODE_PRIVATE), json)
            }
            val setFile = File(tempDir, SET_JSON)
            if (setFile.isFile) {
                val json = JSONObject(setFile.readText(Charsets.UTF_8))
                applyPrefsJson(app.getSharedPreferences(SET_PREFS, Context.MODE_PRIVATE), json)
            }
            val owFile = File(tempDir, OPENWITH_JSON)
            if (owFile.isFile) {
                val json = JSONObject(owFile.readText(Charsets.UTF_8))
                applyPrefsJson(app.getSharedPreferences(OPENWITH_PREFS, Context.MODE_PRIVATE), json)
            }

            var skinsCount = 0
            val restoredSkinsDir = File(tempDir, "skins")
            if (restoredSkinsDir.isDirectory) {
                val destRoot = SkinManager.skinsRoot(app).apply { mkdirs() }
                restoredSkinsDir.listFiles()?.filter { it.isDirectory }?.forEach { skinDir ->
                    val safeName = SkinManager.sanitizeSkinId(skinDir.name)
                    val dest = File(destRoot, safeName)
                    if (dest.exists()) dest.deleteRecursively()
                    dest.mkdirs()
                    skinDir.copyRecursively(dest, overwrite = true)
                    skinsCount++
                }
            }

            store.reloadFromPrefs()
            RestoreReport(themeCount, archiveCount, skinsCount)
        } finally {
            runCatching { tempDir.deleteRecursively() }
        }
    }
}
