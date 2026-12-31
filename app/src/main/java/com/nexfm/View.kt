package com.nexfm

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.Gravity
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.nexfm.mp.ComicReaderScreen
import com.nexfm.mp.EpubReaderScreen
import com.nexfm.mp.FontStudioScreen
import com.nexfm.mp.LottiePlayerScreen
import com.nexfm.mp.NinePatchEditorScreen
import com.nexfm.mp.SvgStudioScreen
import com.nexfm.ui.background.NexoraBackground
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.theme.NexoraTheme
import com.nexfm.ui.theme.Nx
import java.io.File
import java.io.IOException
import java.io.InputStreamReader

class View : ComponentActivity() {
    companion object {
        val IMAGE = Regex(".*\\.(jpg|jpeg|png|gif|webp|bmp|svg|svgz|heic|avif)$")
        val MEDIA = Regex(".*\\.(mp3|m4a|aac|ogg|opus|wav|flac|amr|mid|mp4|mkv|webm|3gp)$")
        val FONT = Regex(".*\\.(ttf|otf)$")
    }

    private var videoRef: VideoView? = null
    private var position = 0
    private var process: Process? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val path = intent.getStringExtra("path") ?: run { finish(); return }
        val mode = intent.getStringExtra("mode").orEmpty()
        val file = File(path)
        val n = file.name.lowercase()
        val store = App.theme(this)

        setContent {
            NexoraTheme(store) {
                val tk = Nx.tokens
                when {
                    mode == "nine_patch" || n.endsWith(".9.png") -> {
                        NinePatchEditorScreen(file = file, onBack = { finish() })
                    }
                    mode == "epub_reader" || n.endsWith(".epub") -> {
                        EpubReaderScreen(file = file, onBack = { finish() })
                    }
                    mode == "comic_reader" || n.endsWith(".cbz") || n.endsWith(".cbr") -> {
                        ComicReaderScreen(file = file, onBack = { finish() })
                    }
                    mode == "lottie_player" || n.endsWith(".tgs") -> {
                        LottiePlayerScreen(file = file, onBack = { finish() })
                    }
                    mode == "svg_tools" || n.endsWith(".svg") || n.endsWith(".svgz") -> {
                        SvgStudioScreen(file = file, onBack = { finish() })
                    }
                    mode == "font_viewer" || n.matches(FONT) -> {
                        FontStudioScreen(file = file, onBack = { finish() })
                    }
                    n.matches(IMAGE) -> {
                        PremiumImageViewer(initialFile = file, store = store, onBack = { finish() })
                    }
                    n.endsWith(".pdf") -> {
                        PremiumPdfViewer(file = file, onBack = { finish() })
                    }
                    n.endsWith(".xml") -> {
                        AxmlViewerDialog(file = file, onDismiss = { finish() })
                    }
                    else -> {
                        var showStabilizer by remember { mutableStateOf(false) }
                        val isVideo = n.matches(Regex(".*\\.(mp4|mkv|webm|3gp|mov|avi)$"))

                        Box(Modifier.fillMaxSize()) {
                            NexoraBackground()
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .navigationBarsPadding(),
                            ) {
                                GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), shape = CircleShape, strong = true) {
                                    Row(Modifier.fillMaxWidth().padding(end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { finish() }) {
                                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", tint = tk.palette.text)
                                        }
                                        Text(file.name, color = tk.palette.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        if (isVideo) {
                                            IconButton(onClick = { showStabilizer = true }) {
                                                Icon(Icons.Rounded.Videocam, "Stabilisasi Video Offline", tint = tk.accent)
                                            }
                                        }
                                    }
                                }
                                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)) {
                                    when {
                                        n.matches(MEDIA) -> MediaViewer(file)
                                        n.matches(FONT) -> FontViewer(file)
                                        n.endsWith(".apk") -> ApkViewer(file)
                                        n.endsWith(".sh") -> ScriptViewer(file)
                                        else -> Text("Format tidak didukung", color = tk.palette.muted, modifier = Modifier.align(Alignment.Center))
                                    }
                                }
                            }

                            MiniAudioCard(
                                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp),
                            )

                            if (showStabilizer) {
                                VideoStabilizerDialog(
                                    inputFile = file,
                                    onDismiss = { showStabilizer = false },
                                    onFinished = { showStabilizer = false },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun ImageViewer(f: File) {
        GlassSurface(Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.allowFileAccess = true
                        settings.blockNetworkLoads = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        setBackgroundColor(AndroidColor.BLACK)
                        val base = "file://${Uri.encode(f.parent ?: "/", "/")}/"
                        val html = "<meta name='viewport' content='width=device-width'><body style='margin:0;background:#000'>" +
                            "<img style='width:100%' src='${Uri.encode(f.name).replace("'", "%27")}'>"
                        loadDataWithBaseURL(base, html, "text/html", "utf-8", null)
                    }
                },
            )
        }
    }

    @Composable
    private fun MediaViewer(f: File) {
        GlassSurface(Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        val vv = VideoView(ctx)
                        videoRef = vv
                        addView(vv, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
                        val c = MediaController(ctx)
                        c.setAnchorView(this)
                        vv.setMediaController(c)
                        vv.setOnPreparedListener { vv.start(); c.show(0) }
                        vv.setVideoURI(Uri.fromFile(f))
                    }
                },
            )
        }
    }

    @Composable
    private fun FontViewer(f: File) {
        val tk = Nx.tokens
        val family = remember(f.path) { runCatching { FontFamily(Typeface.createFromFile(f)) }.getOrNull() }
        GlassSurface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                listOf(14, 20, 28, 40).forEach { sz ->
                    Text(
                        "ABCDEFGHIJKLMNOPQRSTUVWXYZ\nabcdefghijklmnopqrstuvwxyz\n0123456789 !?@#&%\n$sz sp",
                        color = tk.palette.text,
                        fontSize = sz.sp,
                        fontFamily = family ?: FontFamily.Default,
                    )
                }
            }
        }
    }

    @Composable
    private fun ApkViewer(f: File) {
        val tk = Nx.tokens
        val data = remember(f.path) {
            runCatching {
                val pm = packageManager
                @Suppress("DEPRECATION")
                val p = pm.getPackageArchiveInfo(f.path, PackageManager.GET_PERMISSIONS) ?: throw IOException("APK tidak bisa dibaca")
                p.applicationInfo?.sourceDir = f.path
                p.applicationInfo?.publicSourceDir = f.path
                val d = p.applicationInfo?.loadIcon(pm)
                val iconBmp: ImageBitmap? = d?.let {
                    if (it is BitmapDrawable && it.bitmap != null) it.bitmap.asImageBitmap()
                    else {
                        val b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
                        val c = Canvas(b)
                        it.setBounds(0, 0, 128, 128)
                        it.draw(c)
                        b.asImageBitmap()
                    }
                }
                val sb = StringBuilder()
                @Suppress("DEPRECATION")
                sb.append(p.applicationInfo?.loadLabel(pm) ?: f.name)
                    .append("\n\nPackage: ").append(p.packageName)
                    .append("\nVersi: ").append(p.versionName).append(" (").append(p.versionCode).append(")")
                    .append("\nMin SDK: ").append(p.applicationInfo?.minSdkVersion ?: 0)
                    .append("\nTarget SDK: ").append(p.applicationInfo?.targetSdkVersion ?: 0)
                    .append("\n\nIzin:\n")
                val perms = p.requestedPermissions
                if (perms == null) sb.append("(tidak ada)")
                else perms.forEach { sb.append("• ").append(it).append('\n') }
                iconBmp to sb.toString()
            }
        }

        GlassSurface(Modifier.fillMaxSize()) {
            data.onSuccess { (icon, text) ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (icon != null) {
                        Image(icon, contentDescription = null, modifier = Modifier.size(72.dp).align(Alignment.CenterHorizontally))
                    }
                    SelectionContainer {
                        Text(text, color = tk.palette.text, fontSize = 13.sp)
                    }
                }
            }.onFailure {
                Text("Gagal membuka: ${it.message}", color = tk.palette.muted, modifier = Modifier.padding(18.dp))
            }
        }
    }

    @Composable
    private fun PdfViewer(f: File) {
        val tk = Nx.tokens
        var pageIndex by remember(f.path) { mutableIntStateOf(0) }
        val holder = remember(f.path) {
            runCatching {
                val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                pfd to renderer
            }.getOrNull()
        }
        DisposableEffect(f.path) {
            onDispose {
                runCatching { holder?.second?.close() }
                runCatching { holder?.first?.close() }
            }
        }
        if (holder == null) {
            GlassSurface(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Gagal membuka dokumen PDF", color = tk.palette.muted)
                }
            }
            return
        }
        val renderer = holder.second
        val pageCount = renderer.pageCount.coerceAtLeast(1)
        val bmp = remember(f.path, pageIndex) {
            runCatching {
                renderer.openPage(pageIndex.coerceIn(0, pageCount - 1)).use { page ->
                    val scale = 2
                    val w = (page.width * scale).coerceAtMost(1800)
                    val h = (page.height * scale).coerceAtMost(2600)
                    Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
                        b.eraseColor(AndroidColor.WHITE)
                        page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }.asImageBitmap()
                }
            }.getOrNull()
        }

        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassSurface(Modifier.weight(1f).fillMaxWidth()) {
                if (bmp != null) {
                    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp), contentAlignment = Alignment.Center) {
                        Image(bmp, contentDescription = "Halaman PDF ${pageIndex + 1}", modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Halaman tidak bisa dirender", color = tk.palette.muted)
                    }
                }
            }
            GlassSurface(Modifier.fillMaxWidth(), shape = CircleShape, strong = true) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
                        Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Halaman sebelumnya", tint = if (pageIndex > 0) tk.accent else tk.palette.muted.copy(0.4f))
                    }
                    Text("Halaman ${pageIndex + 1} / $pageCount", color = tk.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    IconButton(onClick = { if (pageIndex + 1 < pageCount) pageIndex++ }, enabled = pageIndex + 1 < pageCount) {
                        Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Halaman berikutnya", tint = if (pageIndex + 1 < pageCount) tk.accent else tk.palette.muted.copy(0.4f))
                    }
                }
            }
        }
    }

    @Composable
    private fun ScriptViewer(f: File) {
        val tk = Nx.tokens
        var output by remember { mutableStateOf("") }
        var askConfirm by remember { mutableStateOf(true) }

        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassSurface(Modifier.weight(1f).fillMaxWidth()) {
                SelectionContainer {
                    Text(
                        output.ifEmpty { "Menunggu…" },
                        color = tk.palette.text,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
                    )
                }
            }
            PrimaryButton("Hentikan", onClick = { process?.destroy() })
        }

        if (askConfirm) {
            Dialog(onDismissRequest = { finish() }) {
                GlassSurface(Modifier.fillMaxWidth(), strong = true) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Jalankan Skrip?", color = tk.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Text("Jalankan ${f.name}? Skrip bisa mengubah atau menghapus file.", color = tk.palette.muted, fontSize = 13.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { finish() }) { Text("Batal", color = tk.palette.muted) }
                            TextButton(onClick = {
                                askConfirm = false
                                Thread {
                                    try {
                                        val p = ProcessBuilder("sh", f.path).directory(f.parentFile).redirectErrorStream(true).start()
                                        process = p
                                        p.outputStream.close()
                                        InputStreamReader(p.inputStream).use { inp ->
                                            val buf = CharArray(2048)
                                            var total = 0
                                            while (true) {
                                                val k = inp.read(buf)
                                                if (k <= 0) break
                                                if (total < 65536) {
                                                    val part = String(buf, 0, k)
                                                    runOnUiThread { output += part }
                                                }
                                                total += k
                                            }
                                        }
                                        val code = p.waitFor()
                                        runOnUiThread { output += "\n[selesai, kode $code]" }
                                    } catch (e: Exception) {
                                        runOnUiThread { output += "\n[berhenti: ${e.message}]" }
                                    }
                                }.start()
                            }) { Text("Jalankan", color = tk.accent, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }

    override fun onPause() {
        videoRef?.let {
            position = it.currentPosition
            it.pause()
        }
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        videoRef?.let { if (position > 0) it.seekTo(position) }
    }

    override fun onDestroy() {
        process?.destroy()
        super.onDestroy()
    }
}
