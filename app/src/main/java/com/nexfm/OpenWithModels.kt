package com.nexfm

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.graphics.drawable.toBitmap
import java.io.File

/** Kategori filter untuk tombol JENIS pada dialog "Buka dengan...". */
enum class OpenWithCategory(val label: String, val description: String) {
    ALL("Semua", "Menampilkan seluruh alat built-in & aplikasi sistem"),
    BUILT_IN("Built-in", "Khusus alat bawaan GZ Manager"),
    SYSTEM_SUGGESTION("Saran sistem", "Rekomendasi aplikasi Android sesuai ekstensi/MIME file"),
    TEXT("Teks", "Editor teks, dokumen, XML, skrip & kode"),
    IMAGE("Gambar", "Penampil gambar, SVG & Editor 9-Patch"),
    VIDEO("Video", "Pemutar & stabilisasi video"),
    AUDIO("Audio", "Pemutar musik & audio"),
}

/** Pengelompokan visual di dalam grid 3 kolom dialog "Buka dengan...". */
enum class OpenWithGroup(val title: String) {
    GENERAL_MEDIA("Umum & Media"),
    REVERSE_APK("Reverse Engineering & APK"),
    SYSTEM_APPS("Saran Sistem"),
}

/** Model data satu alat di dialog "Buka dengan...". */
data class OpenWithTool(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val categories: Set<OpenWithCategory>,
    val group: OpenWithGroup,
    val supportedFormats: String,
    val supportsNewTab: Boolean = false,
    val externalIcon: ImageBitmap? = null,
    val isBuiltIn: Boolean = true,
    val action: (File) -> Unit,
    val newTabAction: ((File) -> Unit)? = null,
)

/** Membangun daftar alat built-in (Umum & Media + Reverse Engineering & APK) serta aplikasi eksternal. */
fun buildOpenWithTools(
    context: Context,
    file: File,
    paneIdx: Int,
    ops: Ops,
    onDismiss: () -> Unit,
): List<OpenWithTool> {
    val isArchiveLike = Ops.isAnyArchive(file.name) || Ops.isZip(file.name)
    val builtIn = listOf(
        // ---- Umum & Media ----
        OpenWithTool(
            id = "editor",
            title = "Editor teks",
            description = "Buka & sunting file teks, kode, konfigurasi, atau log.",
            icon = Icons.Rounded.EditNote,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.TEXT),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "txt, md, json, xml, html, kt, java, js, py, sh, log, csv",
            supportsNewTab = true,
            action = { f -> onDismiss(); ops.onOpenEditor?.invoke(f) },
            newTabAction = { f -> onDismiss(); ops.onOpenEditor?.invoke(f) },
        ),
        OpenWithTool(
            id = "archive",
            title = "Penampil arsip",
            description = "Jelajahi isi arsip ZIP, APK, JAR, 7z, TAR, dan lainnya.",
            icon = Icons.Rounded.FolderZip,
            categories = setOf(OpenWithCategory.BUILT_IN),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "zip, apk, jar, 7z, tar, tar.gz, tar.bz2, tar.xz, split .001",
            supportsNewTab = true,
            action = { f ->
                onDismiss()
                if (isArchiveLike) ops.openZip(paneIdx, f) else launchSystemChooser(context, f)
            },
            newTabAction = { f ->
                onDismiss()
                if (isArchiveLike) ops.openArchiveInNewTab(f) else launchSystemChooser(context, f)
            },
        ),
        OpenWithTool(
            id = "image",
            title = "Penampil gambar",
            description = "Lihat gambar dengan zoom 500%, EXIF, putar, crop & slideshow.",
            icon = Icons.Rounded.Image,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.IMAGE),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "jpg, jpeg, png, webp, gif, bmp, heic, avif",
            action = { f -> onDismiss(); ops.onOpenViewer?.invoke(f) },
        ),
        OpenWithTool(
            id = "hex",
            title = "Editor heksagonal",
            description = "Inspeksi isi biner & byte heksadesimal / teks mentah.",
            icon = Icons.Rounded.Memory,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.TEXT),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "Semua format file (teks, hex, metadata)",
            supportsNewTab = true,
            action = { f -> onDismiss(); ops.openUniversalReader(f, 1) },
            newTabAction = { f -> onDismiss(); ops.openUniversalReader(f, 0) },
        ),
        OpenWithTool(
            id = "audio",
            title = "Pemutar musik",
            description = "Putar file audio/musik dengan pemutar mini terintegrasi.",
            icon = Icons.Rounded.AudioFile,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.AUDIO),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "mp3, wav, ogg, m4a, flac, aac, opus",
            action = { f -> onDismiss(); Audio.play(context, f) },
        ),
        OpenWithTool(
            id = "font_viewer",
            title = "Penampil font",
            description = "Uji teks kustom, ukuran glif & metadata TTF/OTF secara langsung.",
            icon = Icons.Rounded.FontDownload,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.IMAGE),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "ttf, otf",
            action = { f -> onDismiss(); ops.openFontStudio(f) },
        ),
        OpenWithTool(
            id = "svg_tools",
            title = "Fungsi SVG / SVGZ",
            description = "Studio pratinjau vektor SVG/SVGZ transparan, kode XML & ekspor PNG.",
            icon = Icons.Rounded.Draw,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.IMAGE, OpenWithCategory.TEXT),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "svg, svgz, xml vector drawable",
            supportsNewTab = true,
            action = { f -> onDismiss(); ops.openSvgStudio(f) },
            newTabAction = { f -> onDismiss(); ops.onOpenEditor?.invoke(f) },
        ),
        OpenWithTool(
            id = "nine_patch",
            title = "Editor 9-Patch",
            description = "Sunting garis stretch/padding .9.png dengan simulasi peregangan nyata.",
            icon = Icons.Rounded.GridOn,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.IMAGE),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "9.png, png",
            supportsNewTab = true,
            action = { f -> onDismiss(); ops.openNinePatchEditor(f) },
            newTabAction = { f -> onDismiss(); ops.openUniversalReader(f, 1) },
        ),
        OpenWithTool(
            id = "compare_result",
            title = "Hasil perbandingan",
            description = "Bandingkan Teks, Arsip ZIP/APK, atau kelas DEX dengan file lain.",
            icon = Icons.AutoMirrored.Rounded.CompareArrows,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.TEXT),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "Diff Teks, ZIP, APK & DEX",
            action = { f ->
                onDismiss()
                ops.openDiffViewer(f)
            },
        ),
        OpenWithTool(
            id = "video",
            title = "Pemutar video",
            description = "Putar video offline dengan kontrol standar.",
            icon = Icons.Rounded.VideoFile,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.VIDEO),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "mp4, mkv, webm, avi, mov, 3gp",
            action = { f -> onDismiss(); ops.onOpenVideo?.invoke(f) },
        ),
        OpenWithTool(
            id = "video_stabilizer",
            title = "Stabilisasi video",
            description = "Buka studio stabilisasi video offline dengan pratinjau Before/After.",
            icon = Icons.Rounded.Videocam,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.VIDEO),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "mp4, mkv, webm, 3gp, mov",
            action = { f -> onDismiss(); ops.openVideoStabilizer(f) },
        ),
        OpenWithTool(
            id = "pdf",
            title = "Penampil PDF",
            description = "Baca, anotasi, tanda tangan, gabung/kompres & bacakan (TTS) PDF.",
            icon = Icons.Rounded.PictureAsPdf,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.TEXT),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "pdf",
            action = { f -> onDismiss(); ops.onOpenViewer?.invoke(f) },
        ),
        OpenWithTool(
            id = "epub_reader",
            title = "Pembaca EPUB",
            description = "Baca buku digital EPUB lengkap dengan daftar bab & navigasi halaman.",
            icon = Icons.Rounded.MenuBook,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.TEXT),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "epub",
            supportsNewTab = true,
            action = { f -> onDismiss(); ops.openEpubReader(f) },
            newTabAction = { f -> onDismiss(); if (isArchiveLike) ops.openArchiveInNewTab(f) else ops.openEpubReader(f) },
        ),
        OpenWithTool(
            id = "comic_reader",
            title = "Pembaca Komik",
            description = "Baca arsip komik CBZ & CBR dengan urutan halaman alami.",
            icon = Icons.Rounded.AutoStories,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.IMAGE),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "cbz, cbr",
            supportsNewTab = true,
            action = { f -> onDismiss(); ops.openComicReader(f) },
            newTabAction = { f -> onDismiss(); if (isArchiveLike) ops.openArchiveInNewTab(f) else ops.openComicReader(f) },
        ),
        OpenWithTool(
            id = "lottie_player",
            title = "Pemutar Lottie",
            description = "Putar animasi vektor Lottie JSON & stiker Telegram TGS.",
            icon = Icons.Rounded.Animation,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.IMAGE),
            group = OpenWithGroup.GENERAL_MEDIA,
            supportedFormats = "json (Lottie), tgs",
            action = { f -> onDismiss(); ops.openLottiePlayer(f) },
        ),

        // ---- Reverse Engineering & APK ----
        OpenWithTool(
            id = "apk_viewer",
            title = "Penampil APK",
            description = "Lihat informasi paket, proteksi/packer, tanda tangan & izin APK.",
            icon = Icons.Rounded.Android,
            categories = setOf(OpenWithCategory.BUILT_IN),
            group = OpenWithGroup.REVERSE_APK,
            supportedFormats = "apk, apks, xapk, apkm",
            action = { f -> onDismiss(); ops.openApkSuite(f, 0) },
        ),
        OpenWithTool(
            id = "apk_tools",
            title = "Fungsi APK",
            description = "Gabung Split APK (.apks/.xapk/.apkm), Signer v1/v2/v3 & inspeksi arsip.",
            icon = Icons.Rounded.Build,
            categories = setOf(OpenWithCategory.BUILT_IN),
            group = OpenWithGroup.REVERSE_APK,
            supportedFormats = "apk, apks, xapk, apkm, zip",
            supportsNewTab = true,
            action = { f ->
                onDismiss()
                val n = f.name.lowercase()
                val tab = if (n.endsWith(".apks") || n.endsWith(".xapk") || n.endsWith(".apkm")) 2 else 0
                ops.openApkSuite(f, tab)
            },
            newTabAction = { f ->
                onDismiss()
                if (isArchiveLike) ops.openArchiveInNewTab(f) else ops.openUniversalReader(f, 0)
            },
        ),
        OpenWithTool(
            id = "axml",
            title = "Fungsi XML",
            description = "Dekompilasi XML biner (AXML) offline lengkap dengan syntax highlighting.",
            icon = Icons.Rounded.Code,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.TEXT),
            group = OpenWithGroup.REVERSE_APK,
            supportedFormats = "xml, axml (Android Binary XML)",
            supportsNewTab = true,
            action = { f -> onDismiss(); ops.openAxmlViewer(f) },
            newTabAction = { f -> onDismiss(); ops.onOpenEditor?.invoke(f) },
        ),
        OpenWithTool(
            id = "dex_tools",
            title = "Fungsi Dex",
            description = "Jelajah paket, kelas, metode DEX & dekompilasi Smali.",
            icon = Icons.Rounded.DataObject,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.TEXT),
            group = OpenWithGroup.REVERSE_APK,
            supportedFormats = "dex, apk",
            action = { f -> onDismiss(); ops.openDexExplorer(f) },
        ),
        OpenWithTool(
            id = "arsc_tools",
            title = "Fungsi ARSC",
            description = "Inspeksi & sunting StringPool tabel resources.arsc biner.",
            icon = Icons.Rounded.TableChart,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.TEXT),
            group = OpenWithGroup.REVERSE_APK,
            supportedFormats = "arsc, apk",
            action = { f -> onDismiss(); ops.openArscEditor(f) },
        ),
        OpenWithTool(
            id = "script_runner",
            title = "Pelaksana skrip",
            description = "Jalankan perintah shell / skrip (.sh) langsung di Command Shell.",
            icon = Icons.Rounded.Terminal,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.TEXT),
            group = OpenWithGroup.REVERSE_APK,
            supportedFormats = "sh, bash, txt",
            supportsNewTab = true,
            action = { f -> onDismiss(); ops.openCommandShell(f) },
            newTabAction = { f -> onDismiss(); ops.onOpenEditor?.invoke(f) },
        ),
        OpenWithTool(
            id = "signature_importer",
            title = "Importir Tanda Tangan",
            description = "Tanda tangani APK (v1/v2/v3) & verifikasi sertifikat kunci.",
            icon = Icons.Rounded.Key,
            categories = setOf(OpenWithCategory.BUILT_IN),
            group = OpenWithGroup.REVERSE_APK,
            supportedFormats = "apk, jks, keystore, p12, bks",
            action = { f -> onDismiss(); ops.openApkSuite(f, 1) },
        ),
        OpenWithTool(
            id = "sqlite_tools",
            title = "Editor SQLite",
            description = "Lihat tabel, jalankan kueri SQL & ubah baris database .db/.sqlite.",
            icon = Icons.Rounded.Storage,
            categories = setOf(OpenWithCategory.BUILT_IN),
            group = OpenWithGroup.REVERSE_APK,
            supportedFormats = "db, sqlite, sqlite3",
            action = { f -> onDismiss(); ops.openSqliteViewer(f) },
        ),
        OpenWithTool(
            id = "ota_payload",
            title = "Ekstraktor OTA Payload",
            description = "Bongkar partisi image Android A/B (.img) dari payload.bin atau OTA ZIP.",
            icon = Icons.Rounded.SystemUpdate,
            categories = setOf(OpenWithCategory.BUILT_IN),
            group = OpenWithGroup.REVERSE_APK,
            supportedFormats = "payload.bin, zip (Android OTA)",
            action = { f -> onDismiss(); ops.openOtaPayload(f) },
        ),
        OpenWithTool(
            id = "plugin_viewer",
            title = "Penampil Plugin",
            description = "Buka paket plugin/ekstensi sebagai arsip atau inspeksi byte.",
            icon = Icons.Rounded.Extension,
            categories = setOf(OpenWithCategory.BUILT_IN),
            group = OpenWithGroup.REVERSE_APK,
            supportedFormats = "apk, zip, jar, dex",
            action = { f ->
                onDismiss()
                if (isArchiveLike) ops.openZip(paneIdx, f) else ops.openUniversalReader(f, 0)
            },
        ),
        OpenWithTool(
            id = "jar_tools",
            title = "Fungsi Jar",
            description = "Jelajahi isi arsip JAR (class & META-INF) di dalam panel.",
            icon = Icons.Rounded.Archive,
            categories = setOf(OpenWithCategory.BUILT_IN),
            group = OpenWithGroup.REVERSE_APK,
            supportedFormats = "jar, war, zip",
            supportsNewTab = true,
            action = { f ->
                onDismiss()
                if (isArchiveLike) ops.openZip(paneIdx, f) else ops.openUniversalReader(f, 1)
            },
            newTabAction = { f ->
                onDismiss()
                if (isArchiveLike) ops.openArchiveInNewTab(f) else ops.openUniversalReader(f, 1)
            },
        ),
        OpenWithTool(
            id = "class_tools",
            title = "Fungsi Class",
            description = "Inspeksi bytecode Java (.class) dalam tampilan Hex & teks.",
            icon = Icons.Rounded.Description,
            categories = setOf(OpenWithCategory.BUILT_IN, OpenWithCategory.TEXT),
            group = OpenWithGroup.REVERSE_APK,
            supportedFormats = "class, dex",
            action = { f -> onDismiss(); ops.openUniversalReader(f, 1) },
        ),
    )

    val systemTools = listOf(
        OpenWithTool(
            id = "system",
            title = "Aplikasi sistem",
            description = "Tampilkan pemilih aplikasi bawaan Android untuk file ini.",
            icon = Icons.AutoMirrored.Rounded.OpenInNew,
            categories = setOf(OpenWithCategory.SYSTEM_SUGGESTION),
            group = OpenWithGroup.SYSTEM_APPS,
            supportedFormats = "Semua aplikasi yang terpasang di perangkat",
            isBuiltIn = false,
            action = { f -> onDismiss(); launchSystemChooser(context, f) },
        ),
    ) + queryExternalViewApps(context, file, onDismiss)

    return builtIn + systemTools
}

/** Mencari aplikasi eksternal nyata yang dapat menangani file via Intent.ACTION_VIEW + FileProvider. */
fun queryExternalViewApps(
    context: Context,
    file: File,
    onDismiss: () -> Unit,
): List<OpenWithTool> = runCatching {
    val pm = context.packageManager
    val uri = Prov.uri(file)
    val mime = Prov.mime(file.name)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    val resolves = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(
            intent,
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
        )
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
    }
    resolves
        .filter { it.activityInfo.packageName != context.packageName }
        .distinctBy { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
        .take(12)
        .map { ri ->
            val pkg = ri.activityInfo.packageName
            val cls = ri.activityInfo.name
            val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault(pkg)
            val bmp = runCatching { ri.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull()
            OpenWithTool(
                id = "ext:$pkg/$cls",
                title = label,
                description = "Buka dengan aplikasi eksternal $label ($mime).",
                icon = Icons.Rounded.PlayArrow,
                categories = setOf(OpenWithCategory.SYSTEM_SUGGESTION),
                group = OpenWithGroup.SYSTEM_APPS,
                supportedFormats = "Aplikasi eksternal ($mime)",
                externalIcon = bmp,
                isBuiltIn = false,
                action = { f ->
                    onDismiss()
                    val launch = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(Prov.uri(f), Prov.mime(f.name))
                        .setClassName(pkg, cls)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching { context.startActivity(launch) }
                        .onFailure { launchSystemChooser(context, f) }
                },
            )
        }
}.getOrDefault(emptyList())

/** Membuka pemilih aplikasi sistem Android via FileProvider. */
fun launchSystemChooser(context: Context, file: File) {
    val uri = Prov.uri(file)
    val mime = Prov.mime(file.name)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching {
        context.startActivity(
            Intent.createChooser(intent, "Buka dengan…")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }
}

fun isAnyArchiveFile(name: String): Boolean {
    val lower = name.lowercase(java.util.Locale.ROOT)
    val exts = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "iso", "apk", "jar", "001")
    return exts.any { lower.endsWith(".$it") }
}

fun displayArchiveExtension(name: String): String {
    val lower = name.lowercase(java.util.Locale.ROOT)
    for (ext in listOf("tar.gz", "tar.bz2", "tar.xz", "tgz", "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso", "apk", "jar")) {
        if (lower.endsWith(".$ext") || lower.endsWith(ext)) return ext.uppercase(java.util.Locale.ROOT)
    }
    return "FILE"
}
