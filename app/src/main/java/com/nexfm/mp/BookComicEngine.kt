package com.nexfm.mp

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.text.Html
import com.github.junrar.Archive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.StringReader
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.ZipFile

data class EpubChapter(
    val index: Int,
    val title: String,
    val href: String,
    val htmlRaw: String,
    val plainParagraphs: List<String>,
)

data class EpubBook(
    val title: String,
    val author: String,
    val chapters: List<EpubChapter>,
)

data class ComicPageEntry(
    val index: Int,
    val entryName: String,
    val displayName: String,
    val sizeBytes: Long,
)

data class ComicBook(
    val file: File,
    val isRar: Boolean,
    val pages: List<ComicPageEntry>,
)

object BookComicEngine {

    private val IMG_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

    suspend fun loadEpub(file: File): EpubBook = withContext(Dispatchers.IO) {
        ZipFile(file).use { zip ->
            val containerXml = zip.getEntry("META-INF/container.xml")?.let {
                zip.getInputStream(it).use { s -> String(s.readBytes(), Charsets.UTF_8) }
            } ?: throw IllegalStateException("META-INF/container.xml tidak ditemukan (bukan EPUB valid)")

            val opfPath = parseOpfPathFromContainer(containerXml)
                ?: zip.entries().toList().firstOrNull { it.name.endsWith(".opf", ignoreCase = true) }?.name
                ?: throw IllegalStateException("Berkas paket .opf tidak ditemukan di EPUB")

            val opfDir = opfPath.substringBeforeLast('/', "")
            val opfEntry = zip.getEntry(opfPath) ?: throw IllegalStateException("Entri $opfPath tidak ditemukan")
            val opfXml = zip.getInputStream(opfEntry).use { String(it.readBytes(), Charsets.UTF_8) }

            val parsedOpf = parseOpf(opfXml)
            val chapters = mutableListOf<EpubChapter>()

            parsedOpf.spineIds.forEachIndexed { idx, idRef ->
                currentCoroutineContext().ensureActive()
                val href = parsedOpf.manifest[idRef] ?: return@forEachIndexed
                val fullPath = if (opfDir.isEmpty()) href else "$opfDir/$href"
                val entry = zip.getEntry(fullPath) ?: zip.getEntry(href) ?: return@forEachIndexed
                val html = zip.getInputStream(entry).use { String(it.readBytes(), Charsets.UTF_8) }
                val titleFromHtml = extractHtmlHeadingOrTitle(html)
                val title = parsedOpf.tocTitles[fullPath] ?: parsedOpf.tocTitles[href] ?: titleFromHtml ?: "Bab ${idx + 1}"
                val paragraphs = htmlToParagraphs(html)
                if (paragraphs.isNotEmpty()) {
                    chapters.add(EpubChapter(chapters.size, title, fullPath, html, paragraphs))
                }
            }

            if (chapters.isEmpty()) {
                // Fallback: collect all xhtml/html entries alphabetically
                val htmlEntries = zip.entries().toList()
                    .filter { !it.isDirectory && (it.name.endsWith(".html", true) || it.name.endsWith(".xhtml", true) || it.name.endsWith(".htm", true)) }
                    .sortedBy { it.name }
                htmlEntries.forEachIndexed { idx, e ->
                    val html = zip.getInputStream(e).use { String(it.readBytes(), Charsets.UTF_8) }
                    val paras = htmlToParagraphs(html)
                    if (paras.isNotEmpty()) {
                        chapters.add(EpubChapter(chapters.size, extractHtmlHeadingOrTitle(html) ?: "Bagian ${idx + 1}", e.name, html, paras))
                    }
                }
            }

            EpubBook(
                title = parsedOpf.title.ifBlank { file.nameWithoutExtension },
                author = parsedOpf.author,
                chapters = chapters,
            )
        }
    }

    private data class OpfData(
        val title: String,
        val author: String,
        val manifest: Map<String, String>,
        val spineIds: List<String>,
        val tocTitles: Map<String, String>,
    )

    private fun parseOpfPathFromContainer(xml: String): String? {
        val factory = XmlPullParserFactory.newInstance()
        val p = factory.newPullParser()
        p.setInput(StringReader(xml))
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && p.name.equals("rootfile", ignoreCase = true)) {
                val path = p.getAttributeValue(null, "full-path")
                if (!path.isNullOrBlank()) return path
            }
            ev = p.next()
        }
        return null
    }

    private fun parseOpf(xml: String): OpfData {
        var title = ""
        var author = ""
        val manifest = linkedMapOf<String, String>()
        val spine = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val p = factory.newPullParser()
        p.setInput(StringReader(xml))
        var ev = p.eventType
        var currentTag = ""
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    currentTag = p.name.lowercase(Locale.ROOT)
                    if (currentTag == "item") {
                        val id = p.getAttributeValue(null, "id")
                        val href = p.getAttributeValue(null, "href")
                        val mediaType = p.getAttributeValue(null, "media-type").orEmpty()
                        if (!id.isNullOrBlank() && !href.isNullOrBlank()) {
                            if (mediaType.isBlank() || mediaType.contains("html") || mediaType.contains("xml")) {
                                manifest[id] = java.net.URLDecoder.decode(href, "UTF-8")
                            }
                        }
                    } else if (currentTag == "itemref") {
                        val idref = p.getAttributeValue(null, "idref")
                        if (!idref.isNullOrBlank()) spine.add(idref)
                    }
                }
                XmlPullParser.TEXT -> {
                    val txt = p.text?.trim().orEmpty()
                    if (txt.isNotEmpty()) {
                        if (currentTag == "title" && title.isEmpty()) title = txt
                        if (currentTag == "creator" && author.isEmpty()) author = txt
                    }
                }
                XmlPullParser.END_TAG -> currentTag = ""
            }
            ev = p.next()
        }
        return OpfData(title, author, manifest, spine, emptyMap())
    }

    private fun extractHtmlHeadingOrTitle(html: String): String? {
        val h1 = Regex("<h[12][^>]*>(.*?)</h[12]>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1)
        val t = h1 ?: Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.getOrNull(1)
        val cleaned = t?.let { Html.fromHtml(it, Html.FROM_HTML_MODE_COMPACT).toString().trim() }
        return cleaned?.takeIf { it.isNotBlank() && it.length < 100 }
    }

    private fun htmlToParagraphs(html: String): List<String> {
        val noHead = html
            .replace(Regex("<head[\\s\\S]*?</head>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
        val withBreaks = noHead
            .replace(Regex("</(p|div|h1|h2|h3|h4|li|blockquote)>", RegexOption.IGNORE_CASE), "\n\n")
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
        val plain = Html.fromHtml(withBreaks, Html.FROM_HTML_MODE_COMPACT).toString()
        return plain
            .split(Regex("\\n{2,}"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    // ---- Comic Archive Loader (CBZ ZIP + CBR RAR via Junrar) ----

    suspend fun loadComicBook(file: File): ComicBook = withContext(Dispatchers.IO) {
        val lower = file.name.lowercase(Locale.ROOT)
        val isRar = lower.endsWith(".cbr") || lower.endsWith(".rar") || hasRarMagic(file)
        val rawPages = if (isRar) {
            Archive(file).use { rar ->
                rar.fileHeaders
                    .filter { !it.isDirectory && isImageEntry(it.fileName) }
                    .map { h -> h.fileName to h.fullUnpackSize }
            }
        } else {
            ZipFile(file).use { zip ->
                zip.entries().toList()
                    .filter { !it.isDirectory && isImageEntry(it.name) }
                    .map { e -> e.name to e.size }
            }
        }
        val sorted = rawPages.sortedWith { a, b -> compareNatural(a.first, b.first) }
        ComicBook(
            file = file,
            isRar = isRar,
            pages = sorted.mapIndexed { idx, (name, sz) ->
                ComicPageEntry(idx, name, name.substringAfterLast('/').substringAfterLast('\\'), sz)
            },
        )
    }

    suspend fun loadComicPageBitmap(book: ComicBook, page: ComicPageEntry): Bitmap? = withContext(Dispatchers.IO) {
        val bytes = if (book.isRar) {
            Archive(book.file).use { rar ->
                val hdr = rar.fileHeaders.firstOrNull { it.fileName == page.entryName } ?: return@use null
                rar.getInputStream(hdr).use { it.readBytes() }
            }
        } else {
            ZipFile(book.file).use { zip ->
                val e = zip.getEntry(page.entryName) ?: return@use null
                zip.getInputStream(e).use { it.readBytes() }
            }
        } ?: return@withContext null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxDim / sample > 2048) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    fun readLottieJsonString(file: File): String {
        val isGz = file.name.lowercase(Locale.ROOT).endsWith(".tgs") || hasGzipMagic(file)
        return if (isGz) {
            GZIPInputStream(FileInputStream(file)).use { String(it.readBytes(), Charsets.UTF_8) }
        } else {
            file.readText(Charsets.UTF_8)
        }
    }

    private fun hasGzipMagic(file: File): Boolean = runCatching {
        FileInputStream(file).use { s ->
            val b0 = s.read()
            val b1 = s.read()
            b0 == 0x1F && b1 == 0x8B
        }
    }.getOrDefault(false)

    private fun hasRarMagic(file: File): Boolean = runCatching {
        FileInputStream(file).use { s ->
            val hdr = ByteArray(4)
            s.read(hdr) == 4 && hdr[0] == 0x52.toByte() && hdr[1] == 0x61.toByte() && hdr[2] == 0x72.toByte()
        }
    }.getOrDefault(false)

    private fun isImageEntry(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return ext in IMG_EXTS && !name.contains("__MACOSX", ignoreCase = true)
    }

    private fun compareNatural(a: String, b: String): Int {
        val pa = splitTokens(a.lowercase(Locale.ROOT))
        val pb = splitTokens(b.lowercase(Locale.ROOT))
        val len = minOf(pa.size, pb.size)
        for (i in 0 until len) {
            val ta = pa[i]
            val tb = pb[i]
            val na = ta.toLongOrNull()
            val nb = tb.toLongOrNull()
            val cmp = if (na != null && nb != null) na.compareTo(nb) else ta.compareTo(tb)
            if (cmp != 0) return cmp
        }
        return pa.size.compareTo(pb.size)
    }

    private fun splitTokens(s: String): List<String> =
        Regex("\\d+|\\D+").findAll(s).map { it.value }.toList()
}
