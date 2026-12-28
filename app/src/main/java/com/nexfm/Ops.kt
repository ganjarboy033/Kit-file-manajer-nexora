package com.nexfm

import android.Manifest
import android.app.Application
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.system.Os
import android.text.format.Formatter
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.security.MessageDigest
import java.util.ArrayDeque
import java.util.Collections
import java.util.TreeSet
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class Ops(app: Application) : AndroidViewModel(app) {
    companion object {
        const val TRASH = ".FileLiteTrash"
        private val CODE_EXT = Regex(".*\\.(txt|md|json|xml|yml|yaml|java|kt|js|ts|html|css|py|c|cpp|h|gradle|properties|ini|conf|log|csv|smali)$")
        private val SEARCH_EXT = Regex(".*\\.(txt|md|json|xml|yml|yaml|java|kt|js|ts|html|css|py|c|cpp|h|sh|gradle|properties|ini|conf|log|csv)$")
        private val IMG_EXT = Regex(".*\\.(jpg|jpeg|png|gif|webp|bmp|svg|heic|avif)$")
        private val FONT_EXT = Regex(".*\\.(ttf|otf)$")

        fun isZip(name: String): Boolean {
            val s = name.lowercase()
            return s.endsWith(".zip") || s.endsWith(".jar") || s.endsWith(".apk") || s.endsWith(".zip.mp4")
        }

        fun ext(name: String): String {
            val i = name.lastIndexOf('.')
            return if (i < 0) "" else name.substring(i + 1)
        }

        fun unique(f: File): File {
            val n = f.name
            var dot = n.lastIndexOf('.')
            if (dot <= 0 || f.isDirectory) dot = n.length
            var r = f
            var i = 1
            while (r.exists()) {
                r = File(f.parentFile, "${n.substring(0, dot)} ($i)${n.substring(dot)}")
                i++
            }
            return r
        }

        fun canonical(f: File): String = try {
            val p = f.parentFile?.canonicalFile ?: return ""
            if (File(p, f.name) == f.canonicalFile) f.absolutePath else ""
        } catch (_: IOException) {
            ""
        }

        fun remove(f: File): Boolean {
            val fs = f.listFiles()
            if (fs != null && f.absolutePath == canonical(f)) {
                for (c in fs) remove(c)
            }
            return f.delete()
        }

        fun inside(child: File, parent: File): Boolean =
            (child.canonicalPath + "/").startsWith(parent.canonicalPath + "/")
    }

    private class PaneData(var dir: File) {
        var zip: File? = null
        var prefix: String = ""
        var filter: String = ""
        var index: List<ZipEntry>? = null
        var items: List<FileItem> = emptyList()
        var generation = 0
        val sel = LinkedHashSet<String>()
        var anchor: String? = null
        var last = Loc(dir)
        val back = ArrayDeque<Loc>()
        val fwd = ArrayDeque<Loc>()
    }

    private val ctx: Context get() = getApplication<Application>()
    private val prefs = ctx.getSharedPreferences("set", 0)
    private val panes = listOf(PaneData(initialHome()), PaneData(initialHome()))
    private val cancelFlag = AtomicBoolean(false)

    private var activeIdx = 0
    private var hidden = prefs.getBoolean("hidden", false)
    private var sort = prefs.getInt("sort", 0)
    private var globalFilter = ""

    private val _ui = MutableStateFlow(
        OpsUi(
            panes = panes.mapIndexed { idx, p -> toUi(idx, p) },
            hidden = hidden,
            sort = sort,
            hasPermission = checkStoragePermission(),
        ),
    )
    val ui: StateFlow<OpsUi> = _ui.asStateFlow()

    var onOpenEditor: ((File) -> Unit)? = null
    var onOpenViewer: ((File) -> Unit)? = null
    var onOpenVideo: ((File) -> Unit)? = null
    var onLaunchIntent: ((Intent) -> Unit)? = null

    init {
        remove(File(ctx.cacheDir, "open"))
        refresh()
    }

    private fun initialHome(): File {
        val def = Environment.getExternalStorageDirectory()
        val saved = File(prefs.getString("home", def.path) ?: def.path)
        return if (saved.isDirectory) saved else def
    }

    fun checkStoragePermission(): Boolean = if (Build.VERSION.SDK_INT >= 30) {
        Environment.isExternalStorageManager()
    } else {
        ctx.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    fun updatePermissionState() {
        _ui.update { it.copy(hasPermission = checkStoragePermission()) }
        refresh()
    }

    fun clearToast() {
        _ui.update { it.copy(toast = null) }
    }

    fun toast(msg: String) {
        _ui.update { it.copy(toast = msg) }
    }

    fun dismissModal() {
        _ui.update { it.copy(modal = ActiveModal.None) }
    }

    fun cancelBusy() {
        cancelFlag.set(true)
    }

    fun selectPane(idx: Int) {
        activeIdx = idx.coerceIn(0, 1)
        emit()
    }

    fun refresh() {
        load(0)
        load(1)
    }

    private fun toUi(idx: Int, p: PaneData): PaneUi {
        val folders = p.items.count { it.dir }
        return PaneUi(
            index = idx,
            dir = p.dir,
            zip = p.zip,
            prefix = p.prefix,
            filter = p.filter,
            items = p.items,
            sel = p.sel.toSet(),
            anchor = p.anchor,
            folders = folders,
            files = p.items.size - folders,
            freeText = Formatter.formatShortFileSize(ctx, p.dir.usableSpace),
            totalText = Formatter.formatShortFileSize(ctx, p.dir.totalSpace),
            canBack = p.back.isNotEmpty(),
            canFwd = p.fwd.isNotEmpty(),
        )
    }

    private fun emit() {
        _ui.update {
            it.copy(
                panes = panes.mapIndexed { idx, p -> toUi(idx, p) },
                activePane = activeIdx,
                hidden = hidden,
                sort = sort,
                globalFilter = globalFilter,
                hasPermission = checkStoragePermission(),
            )
        }
    }

    private fun load(idx: Int) {
        val p = panes[idx]
        val gen = ++p.generation
        val dir = p.dir
        val zip = p.zip
        val prefix = p.prefix
        val filter = p.filter.lowercase()
        val cached = p.index
        val showHidden = hidden
        val curFilter = globalFilter
        val curSort = sort

        viewModelScope.launch(Dispatchers.IO) {
            val out = mutableListOf<FileItem>()
            var index = cached
            var err: String? = null
            try {
                if (zip == null) {
                    val fs = dir.listFiles()
                    if (fs != null) {
                        for (f in fs) {
                            if (!showHidden && f.name.startsWith(".")) continue
                            out += FileItem(
                                name = f.name,
                                file = f,
                                dir = f.isDirectory,
                                size = f.length(),
                                time = f.lastModified(),
                            )
                        }
                    }
                } else {
                    if (index == null) {
                        ZipFile(zip).use { z -> index = Collections.list(z.entries()) }
                    }
                    val map = LinkedHashMap<String, FileItem>()
                    for (e in index.orEmpty()) {
                        val n = e.name
                        if (!n.startsWith(prefix) || n.length == prefix.length) continue
                        val rest = n.substring(prefix.length)
                        val s = rest.indexOf('/')
                        val name = if (s < 0) rest else rest.substring(0, s)
                        if (name.isEmpty()) continue
                        val isDir = s >= 0
                        val entryKey = prefix + name + if (isDir) "/" else ""
                        map[entryKey] = FileItem(
                            name = name,
                            entry = entryKey,
                            dir = isDir,
                            size = e.size,
                            time = e.time,
                        )
                    }
                    out.addAll(map.values)
                }

                if (filter.isNotEmpty()) {
                    out.removeAll { !it.name.lowercase().contains(filter) }
                }
                if (curFilter.startsWith(">")) {
                    val min = (curFilter.substring(1).trim().toLongOrNull() ?: 0L) * 1048576L
                    out.removeAll { !it.dir && it.size < min }
                } else if (curFilter.isNotEmpty()) {
                    out.removeAll { !it.dir && !it.name.lowercase().endsWith(curFilter) }
                }

                val comp: Comparator<FileItem> = when (curSort) {
                    1 -> Comparator { a, b -> b.size.compareTo(a.size) }
                    2 -> Comparator { a, b -> b.time.compareTo(a.time) }
                    3 -> Comparator { a, b -> (ext(a.name) + a.name).compareTo(ext(b.name) + b.name, ignoreCase = true) }
                    else -> Comparator { a, b -> a.name.compareTo(b.name, ignoreCase = true) }
                }
                out.sortWith { a, b ->
                    if (a.dir != b.dir) (if (a.dir) -1 else 1) else comp.compare(a, b)
                }
            } catch (e: Exception) {
                err = e.message ?: "Error"
            }

            withContext(Dispatchers.Main) {
                if (gen != p.generation) return@withContext
                p.index = index
                p.items = out
                val keys = out.mapTo(HashSet()) { it.key }
                p.sel.retainAll(keys)
                if (p.anchor !in keys) p.anchor = null
                emit()
                if (err != null) toast("Gagal membaca: $err")
            }
        }
    }

    private fun go(idx: Int) {
        val p = panes[idx]
        val cur = Loc(p.dir, p.zip, p.prefix)
        if (p.last != cur) {
            p.back.push(p.last)
            p.fwd.clear()
            p.last = cur
        }
        p.filter = ""
        p.sel.clear()
        p.anchor = null
        activeIdx = idx
        emit()
        load(idx)
    }

    fun clearSelection(idx: Int = activeIdx) {
        val p = panes[idx]
        p.sel.clear()
        p.anchor = null
        emit()
    }

    fun swipeSelect(idx: Int, pos: Int) {
        val p = panes[idx]
        if (pos < 0 || pos >= p.items.size) return
        activeIdx = idx
        val k = p.items[pos].key
        val from = p.items.indexOfFirst { it.key == p.anchor }
        if (from >= 0 && from != pos) {
            for (i in minOf(from, pos)..maxOf(from, pos)) p.sel.add(p.items[i].key)
            p.anchor = null
        } else if (!p.sel.remove(k)) {
            p.sel.add(k)
            p.anchor = k
        } else {
            p.anchor = null
        }
        emit()
    }

    fun onItemTap(idx: Int, item: FileItem) {
        activeIdx = idx
        val p = panes[idx]
        if (p.sel.isNotEmpty()) {
            val k = item.key
            if (!p.sel.remove(k)) p.sel.add(k)
            else if (k == p.anchor) p.anchor = null
            emit()
            return
        }
        openItem(idx, item)
    }

    fun onItemLongPress(idx: Int, item: FileItem) {
        activeIdx = idx
        val p = panes[idx]
        val list = if (item.key in p.sel) p.items.filter { it.key in p.sel } else listOf(item)
        _ui.update { it.copy(modal = ActiveModal.ActionSheet(idx, list)) }
    }

    fun handleBack(): Boolean {
        val p = panes[activeIdx]
        if (_ui.value.modal !is ActiveModal.None) {
            dismissModal()
            return true
        }
        if (p.sel.isNotEmpty()) {
            clearSelection(activeIdx)
            return true
        }
        if (p.zip == null && p.dir == Environment.getExternalStorageDirectory()) {
            return false
        }
        up()
        return true
    }

    fun history(forward: Boolean) {
        val p = panes[activeIdx]
        val from = if (forward) p.fwd else p.back
        val to = if (forward) p.back else p.fwd
        if (from.isEmpty()) return
        to.push(p.last)
        val l = from.pop()
        p.dir = l.dir
        p.zip = l.zip
        p.prefix = l.prefix
        p.index = null
        p.last = l
        p.filter = ""
        p.sel.clear()
        p.anchor = null
        emit()
        load(activeIdx)
    }

    fun up(idx: Int = activeIdx) {
        val p = panes[idx]
        if (p.zip != null) {
            if (p.prefix.isEmpty()) {
                p.zip = null
                p.index = null
            } else {
                p.prefix = p.prefix.substring(0, p.prefix.lastIndexOf('/', p.prefix.length - 2) + 1)
            }
        } else {
            val parent = p.dir.parentFile
            if (parent != null && parent.canRead()) p.dir = parent
        }
        go(idx)
    }

    fun selectAll(idx: Int = activeIdx) {
        val p = panes[idx]
        activeIdx = idx
        if (p.sel.size == p.items.size && p.items.isNotEmpty()) {
            p.sel.clear()
            p.anchor = null
        } else {
            p.sel.clear()
            p.items.forEach { p.sel.add(it.key) }
            p.anchor = null
        }
        emit()
    }

    fun openActionSheetForPane(idx: Int = activeIdx) {
        val p = panes[idx]
        val list = p.items.filter { it.key in p.sel }
        if (list.isEmpty()) return
        activeIdx = idx
        _ui.update { it.copy(modal = ActiveModal.ActionSheet(idx, list)) }
    }

    fun quickTransferSelected(idx: Int = activeIdx, move: Boolean) {
        val p = panes[idx]
        val list = p.items.filter { it.key in p.sel }
        if (list.isEmpty()) return
        if (p.zip != null) {
            if (move) {
                toast("Isi ZIP hanya bisa diekstrak/disalin")
                return
            }
            extractFromZip(idx, list)
            return
        }
        val files = list.mapNotNull { it.file }
        if (files.isNotEmpty()) copyOrMove(idx, files, move)
    }

    fun quickDeleteSelected(idx: Int = activeIdx) {
        val p = panes[idx]
        if (p.zip != null) {
            toast("Isi ZIP hanya bisa dibaca")
            return
        }
        val files = p.items.filter { it.key in p.sel }.mapNotNull { it.file }
        if (files.isNotEmpty()) promptDelete(idx, files)
    }

    fun syncPanes() {
        val srcIdx = activeIdx
        val dstIdx = 1 - srcIdx
        val src = panes[srcIdx]
        val dst = panes[dstIdx]
        dst.dir = src.dir
        dst.zip = src.zip
        dst.prefix = src.prefix
        dst.index = src.index
        go(dstIdx)
        selectPane(srcIdx)
    }

    private fun browseZip(idx: Int, f: File) {
        val p = panes[idx]
        p.zip = f
        p.prefix = ""
        p.index = null
        go(idx)
    }

    fun openZip(idx: Int, f: File) = browseZip(idx, f)

    private fun openItem(idx: Int, it: FileItem) {
        val p = panes[idx]
        if (p.zip == null) {
            val file = it.file ?: return
            when {
                it.dir -> {
                    p.dir = file
                    go(idx)
                }
                it.name.lowercase().endsWith(".apk") -> {
                    _ui.update { s -> s.copy(modal = ActiveModal.ApkChoice(idx, file)) }
                }
                isZip(it.name) -> browseZip(idx, file)
                else -> openFile(file)
            }
        } else if (it.dir) {
            p.prefix = it.entry
            go(idx)
        } else {
            val zip = p.zip ?: return
            val out = File(ctx.cacheDir, "open/${System.currentTimeMillis()}/${it.name}")
            runJob("Membuka ${it.name}") {
                out.parentFile?.mkdirs()
                ZipFile(zip).use { z ->
                    z.getInputStream(z.getEntry(it.entry)).use { inp -> writeStream(inp, out) }
                }
                withContext(Dispatchers.Main) { openFile(out) }
            }
        }
    }

    fun openFile(f: File) {
        rememberRecent(f)
        val n = f.name.lowercase()
        when {
            n.matches(Regex(Vid.EXT)) -> onOpenVideo?.invoke(f)
            n.matches(Audio.EXT) -> Audio.play(ctx, f)
            n.endsWith(".sh") -> _ui.update { it.copy(modal = ActiveModal.ScriptChoice(f)) }
            n.matches(IMG_EXT) || n.matches(FONT_EXT) || n.endsWith(".apk") -> onOpenViewer?.invoke(f)
            n.matches(CODE_EXT) -> onOpenEditor?.invoke(f)
            else -> viewExternal(f)
        }
    }

    fun viewExternal(f: File) {
        val i = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Prov.uri(f), Prov.mime(f.name))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            onLaunchIntent?.invoke(i)
        } catch (_: Exception) {
            toast("Tidak ada aplikasi untuk membuka file ini")
        }
    }

    fun showCreateMenu() {
        val p = panes[activeIdx]
        if (p.zip != null) {
            toast("Isi ZIP hanya bisa dibaca")
            return
        }
        _ui.update { it.copy(modal = ActiveModal.CreateMenu(p.dir)) }
    }

    fun createFolderOrFile(dir: File, isFolder: Boolean, name: String) {
        if (name.contains("/") || name == "." || name == "..") {
            toast("Nama tidak valid")
            return
        }
        try {
            val f = File(dir, name)
            val ok = name.isNotEmpty() && if (isFolder) f.mkdir() else f.createNewFile()
            if (!ok) toast("Gagal membuat")
        } catch (e: IOException) {
            toast(e.message ?: "Gagal membuat")
        }
        refresh()
    }

    fun showMainMenu() {
        _ui.update { it.copy(modal = ActiveModal.MainMenu) }
    }

    fun showToolsMenu() {
        _ui.update { it.copy(modal = ActiveModal.ToolsMenu) }
    }

    fun showSortMenu() {
        _ui.update { it.copy(modal = ActiveModal.SortMenu) }
    }

    fun setSort(mode: Int) {
        sort = mode
        prefs.edit().putInt("sort", mode).apply()
        dismissModal()
        refresh()
    }

    fun toggleHidden() {
        hidden = !hidden
        prefs.edit().putBoolean("hidden", hidden).apply()
        dismissModal()
        refresh()
    }

    fun setHomeHere() {
        val p = panes[activeIdx]
        prefs.edit().putString("home", p.dir.path).apply()
        dismissModal()
        toast("Homepage disetel")
    }

    fun bookmarkHere() {
        val p = panes[activeIdx]
        val marks = bookmarks()
        marks.add(p.dir.path)
        prefs.edit().putStringSet("marks", marks).apply()
        dismissModal()
        toast("Tersimpan di bookmark")
    }

    fun openPlaces() {
        val vols = LinkedHashSet<String>()
        for (f in ctx.getExternalFilesDirs(null)) {
            if (f == null) continue
            val i = f.path.indexOf("/Android/data")
            if (i > 0) vols.add(f.path.substring(0, i))
        }
        if (File("/").canRead()) vols.add("/")
        val marks = bookmarks().toList()
        _ui.update { it.copy(modal = ActiveModal.PlacesDialog(vols.toList(), marks)) }
    }

    fun jumpTo(dir: File) {
        val p = panes[activeIdx]
        p.dir = dir
        p.zip = null
        p.index = null
        p.prefix = ""
        dismissModal()
        go(activeIdx)
    }

    fun removeBookmark(path: String) {
        val marks = bookmarks()
        if (marks.remove(path)) {
            prefs.edit().putStringSet("marks", marks).apply()
            toast("Bookmark dihapus")
            openPlaces()
        }
    }

    fun bookmarks(): MutableSet<String> = TreeSet(prefs.getStringSet("marks", emptySet()) ?: emptySet())

    fun promptGlobalFilter() {
        _ui.update {
            it.copy(
                modal = ActiveModal.InputPrompt(
                    title = "Saring file",
                    initial = globalFilter,
                    hint = ".jpg atau >10 (MB), kosong = semua",
                    allowPath = false,
                ) { raw ->
                    val s = raw.lowercase()
                    globalFilter = if (s.startsWith(">") && !s.matches(Regex(">\\s*\\d{1,9}"))) "" else s
                    refresh()
                },
            )
        }
    }

    fun promptSearch() {
        val p = panes[activeIdx]
        _ui.update {
            it.copy(
                modal = ActiveModal.SearchPrompt(
                    dir = p.dir,
                    storageRoot = Environment.getExternalStorageDirectory(),
                    initialFilter = p.filter,
                    isZip = p.zip != null,
                    defaultHidden = hidden,
                ),
            )
        }
    }

    fun runSearch(
        root: File,
        query: String,
        searchContent: Boolean,
        includeHidden: Boolean,
        searchZip: Boolean,
        isZipPane: Boolean,
    ) {
        val q = query.trim().lowercase()
        if (isZipPane) {
            dismissModal()
            val p = panes[activeIdx]
            val zip = p.zip ?: return
            if (q.isEmpty()) {
                p.filter = ""
                load(activeIdx)
                return
            }
            val matches = p.index.orEmpty()
                .filter { it.name.lowercase().contains(q) }
                .map { e ->
                    FileItem(
                        name = e.name,
                        entry = e.name,
                        file = zip,
                        dir = e.isDirectory,
                        size = e.size,
                        time = e.time,
                    )
                }
            if (matches.isEmpty()) toast("Tidak ditemukan di arsip")
            else _ui.update { it.copy(modal = ActiveModal.SearchResults(zip, q, matches, scanning = false, scannedDirs = 1)) }
            return
        }
        if (q.isEmpty()) return

        cancelFlag.set(false)
        _ui.update {
            it.copy(modal = ActiveModal.SearchResults(root, q, emptyList(), scanning = true, scannedDirs = 0))
        }

        viewModelScope.launch(Dispatchers.IO) {
            val found = mutableListOf<FileItem>()
            val visited = HashSet<String>()
            val queue = ArrayDeque<File>()
            var scannedDirs = 0
            var lastEmitMs = System.currentTimeMillis()
            queue.addLast(root)

            while (queue.isNotEmpty() && !cancelFlag.get()) {
                val dir = queue.removeFirst()
                val canon = try { dir.canonicalPath } catch (_: IOException) { dir.absolutePath }
                if (!visited.add(canon)) continue
                scannedDirs++

                val fs = dir.listFiles() ?: continue
                fs.sortBy { it.name.lowercase() }
                for (f in fs) {
                    if (cancelFlag.get()) break
                    val n = f.name
                    if (n == TRASH || (!includeHidden && n.startsWith("."))) continue

                    val isVirtualSys = f.path.startsWith("/proc") || f.path.startsWith("/sys") || f.path.startsWith("/dev")
                    val nameMatch = n.lowercase().contains(q)
                    val contentMatch = !nameMatch && searchContent && !isVirtualSys && f.isFile && hasText(f, q)
                    if (nameMatch || contentMatch) {
                        found += FileItem(
                            name = n,
                            file = f,
                            dir = f.isDirectory,
                            size = if (f.isDirectory) 0L else f.length(),
                            time = f.lastModified(),
                        )
                    }

                    if (searchZip && !isVirtualSys && f.isFile && isZip(n)) {
                        try {
                            ZipFile(f).use { z ->
                                val entries = z.entries()
                                while (entries.hasMoreElements() && !cancelFlag.get()) {
                                    val e = entries.nextElement()
                                    if (e.name.lowercase().contains(q)) {
                                        found += FileItem(
                                            name = "${f.name}/${e.name}",
                                            entry = e.name,
                                            file = f,
                                            dir = e.isDirectory,
                                            size = e.size,
                                            time = e.time,
                                        )
                                    }
                                }
                            }
                        } catch (_: Exception) {
                        }
                    }

                    if (f.isDirectory) {
                        queue.addLast(f)
                    }

                    val now = System.currentTimeMillis()
                    if (now - lastEmitMs >= 160L) {
                        lastEmitMs = now
                        val snap = found.toList()
                        val dirsCount = scannedDirs
                        withContext(Dispatchers.Main) {
                            if (_ui.value.modal is ActiveModal.SearchResults) {
                                _ui.update { it.copy(modal = ActiveModal.SearchResults(root, q, snap, scanning = true, scannedDirs = dirsCount)) }
                            }
                        }
                    }
                }
            }

            val finalList = found.toList()
            val finalDirs = scannedDirs
            withContext(Dispatchers.Main) {
                if (_ui.value.modal is ActiveModal.SearchResults) {
                    _ui.update {
                        it.copy(modal = ActiveModal.SearchResults(root, q, finalList, scanning = false, scannedDirs = finalDirs))
                    }
                }
                if (finalList.isEmpty()) toast("Tidak ditemukan")
            }
        }
    }

    fun openSearchHit(item: FileItem) {
        if (item.entry.isNotEmpty() && item.file != null) {
            val p = panes[activeIdx]
            p.dir = item.file.parentFile ?: p.dir
            p.zip = item.file
            p.index = null
            val slash = item.entry.lastIndexOf('/', item.entry.length - if (item.dir) 2 else 1)
            p.prefix = if (slash >= 0) item.entry.substring(0, slash + 1) else ""
            dismissModal()
            go(activeIdx)
            return
        }
        val f = item.file ?: return
        if (f.isDirectory) jumpTo(f)
        else {
            dismissModal()
            openFile(f)
        }
    }

    fun jumpToSearchHitParent(item: FileItem) {
        if (item.entry.isNotEmpty() && item.file != null) {
            openSearchHit(item)
            return
        }
        item.file?.parentFile?.let { jumpTo(it) }
    }

    private fun hasText(f: File, q: String): Boolean {
        if (f.length() > 1048576 || !f.name.lowercase().matches(SEARCH_EXT)) return false
        return try {
            BufferedReader(InputStreamReader(FileInputStream(f), Charsets.UTF_8)).use { reader ->
                while (!cancelFlag.get()) {
                    val line = reader.readLine() ?: break
                    if (line.lowercase().contains(q)) return true
                }
            }
            false
        } catch (_: IOException) {
            false
        }
    }

    // ---------- Actions on selected items ----------
    fun extractFromZip(paneIdx: Int, items: List<FileItem>) {
        val zip = panes[paneIdx].zip ?: return
        val target = panes[1 - paneIdx].dir
        dismissModal()
        clearSelection(paneIdx)
        runJob("Mengekstrak") {
            for (x in items) extractZip(zip, x.entry, unique(File(target, x.name)))
        }
    }

    fun copyOrMove(paneIdx: Int, files: List<File>, move: Boolean) {
        val target = panes[1 - paneIdx].dir
        dismissModal()
        clearSelection(paneIdx)
        runJob(if (move) "Memindahkan" else "Menyalin") {
            for (src in files) {
                if (cancelFlag.get()) break
                if (move && target == src.parentFile) continue
                if (src.isDirectory && inside(target, src)) throw IOException("Tidak bisa ke dalam folder itu sendiri")
                val out = unique(File(target, src.name))
                if (move && src.renameTo(out)) continue
                copyRecursive(src, out)
                if (move) remove(src)
            }
        }
    }

    fun createSymlinks(paneIdx: Int, files: List<File>) {
        val target = panes[1 - paneIdx].dir
        dismissModal()
        clearSelection(paneIdx)
        runJob("Membuat tautan") {
            for (x in files) Os.symlink(x.absolutePath, unique(File(target, x.name)).absolutePath)
        }
    }

    fun promptRename(paneIdx: Int, files: List<File>) {
        clearSelection(paneIdx)
        if (files.size == 1) {
            val f = files[0]
            _ui.update {
                it.copy(
                    modal = ActiveModal.InputPrompt("Ganti nama", f.name, "Nama baru") { name ->
                        val to = File(f.parentFile, name)
                        if (name.isEmpty() || to.exists() || !f.renameTo(to)) toast("Gagal, nama mungkin sudah ada")
                        refresh()
                    },
                )
            }
        } else {
            _ui.update { it.copy(modal = ActiveModal.MultiRename(files)) }
        }
    }

    fun applyMultiRename(files: List<File>, prefix: String, suffix: String, find: String, replace: String, startNo: String) {
        if ((prefix + suffix + replace).contains("/")) {
            toast("Nama tidak valid")
            return
        }
        val parsed = if (startNo.isBlank()) -1 else startNo.trim().toIntOrNull()
        if (startNo.isNotBlank() && parsed == null) {
            toast("Nomor tidak valid")
            return
        }
        var no = parsed ?: -1
        var fail = 0
        for (f in files) {
            val n = f.name
            val dot = if (f.isDirectory) -1 else n.lastIndexOf('.')
            var base = if (dot > 0) n.substring(0, dot) else n
            val end = if (dot > 0) n.substring(dot) else ""
            if (find.isNotEmpty()) base = base.replace(find, replace)
            val name = prefix + base + suffix + (if (no < 0) "" else "_${no++}") + end
            val to = File(f.parentFile, name)
            if (name != n && (to.exists() || !f.renameTo(to))) fail++
        }
        dismissModal()
        if (fail > 0) toast("$fail item gagal (nama bentrok)")
        refresh()
    }

    fun compressFiles(paneIdx: Int, files: List<File>) {
        val target = panes[1 - paneIdx].dir
        dismissModal()
        clearSelection(paneIdx)
        runJob("Mengompres") {
            for (s in files) if (s.isDirectory && inside(target, s)) throw IOException("Pilih tujuan di luar folder ini")
            val out = unique(File(target, (if (files.size == 1) files[0].name else "arsip") + ".zip"))
            var done = false
            try {
                ZipOutputStream(BufferedOutputStream(FileOutputStream(out))).use { z ->
                    for (s in files) addToZip(z, s, s.name)
                    done = true
                }
            } finally {
                if (!done) out.delete()
            }
        }
    }

    fun promptExtractTo(paneIdx: Int, file: File) {
        val target = panes[1 - paneIdx].dir
        clearSelection(paneIdx)
        _ui.update {
            it.copy(
                modal = ActiveModal.InputPrompt(
                    title = "Ekstrak ke folder",
                    initial = File(target, "${file.name}_extract").path,
                    hint = "Path tujuan",
                    allowPath = true,
                ) { path ->
                    val out = unique(File(path))
                    runJob("Mengekstrak") { extractZip(file, "", out) }
                },
            )
        }
    }

    fun computeProperties(paneIdx: Int, files: List<File>) {
        dismissModal()
        clearSelection(paneIdx)
        runJob("Menghitung") {
            val sb = StringBuilder()
            val f = files[0]
            if (files.size > 1 || f.isDirectory) {
                var total = 0L
                for (x in files) total += calcSize(x)
                sb.append("${files.size} item\nTotal $total byte\n${f.parent}")
            } else {
                sb.append("${f.path}\n${f.length()} byte\n${java.util.Date(f.lastModified())}")
                for (algo in listOf("MD5", "SHA-256")) {
                    val md = MessageDigest.getInstance(algo)
                    FileInputStream(f).use { inp ->
                        val buf = ByteArray(65536)
                        while (true) {
                            val n = inp.read(buf)
                            if (n <= 0) break
                            if (cancelFlag.get()) throw IOException("Dibatalkan")
                            md.update(buf, 0, n)
                        }
                    }
                    sb.append("\n\n$algo: ")
                    for (b in md.digest()) sb.append(String.format("%02x", b.toInt() and 255))
                }
            }
            withContext(Dispatchers.Main) {
                _ui.update { it.copy(modal = ActiveModal.Properties("Properti", sb.toString())) }
            }
        }
    }

    fun shareFiles(paneIdx: Int, files: List<File>) {
        dismissModal()
        clearSelection(paneIdx)
        val uris = ArrayList<Uri>()
        var clip: ClipData? = null
        for (f in files) {
            if (f.isDirectory) {
                toast("Folder tidak bisa dibagikan, kompres dulu")
                return
            }
            val u = Prov.uri(f)
            uris.add(u)
            if (clip == null) clip = ClipData.newRawUri("", u) else clip.addItem(ClipData.Item(u))
        }
        val i = Intent(Intent.ACTION_SEND_MULTIPLE)
            .setType("*/*")
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = clip
        onLaunchIntent?.invoke(Intent.createChooser(i, "Bagikan"))
    }

    fun addBookmarks(paneIdx: Int, files: List<File>) {
        val marks = bookmarks()
        for (x in files) if (x.isDirectory) marks.add(x.path)
        prefs.edit().putStringSet("marks", marks).apply()
        dismissModal()
        clearSelection(paneIdx)
        toast("Folder tersimpan di bookmark")
    }

    // ---------- Delete & Trash ----------
    fun promptDelete(paneIdx: Int, files: List<File>) {
        clearSelection(paneIdx)
        val inBin = files.any { (it.path + "/").contains("/$TRASH/") }
        _ui.update { it.copy(modal = ActiveModal.DeleteDialog(files, inBin)) }
    }

    fun moveToTrash(files: List<File>) {
        dismissModal()
        runJob("Memindahkan ke sampah") { toBin(files) }
    }

    fun erasePermanent(files: List<File>) {
        dismissModal()
        runJob("Menghapus") {
            var fail = 0
            for (f in files) {
                if (cancelFlag.get()) break
                if (!remove(f)) fail++
            }
            if (fail > 0) throw IOException("$fail item gagal dihapus")
        }
    }

    private fun volumes(): List<File> {
        val r = mutableListOf<File>()
        for (f in ctx.getExternalFilesDirs(null)) {
            if (f == null) continue
            val i = f.path.indexOf("/Android/data")
            if (i > 0) r += File(f.path.substring(0, i))
        }
        return r
    }

    private fun toBin(files: List<File>) {
        val vols = volumes()
        var fail = 0
        var n = 0
        for (f in files) {
            if (cancelFlag.get()) break
            val vol = vols.firstOrNull { f.path.startsWith(it.path + "/") }
            if (vol == null) {
                fail++
                continue
            }
            val slot = File(vol, "$TRASH/${System.currentTimeMillis()}-${n++}")
            val data = File(slot, "d")
            val info = File(slot, "asal")
            if (!data.mkdirs()) {
                fail++
                continue
            }
            OutputStreamWriter(FileOutputStream(info), Charsets.UTF_8).use { it.write(f.path) }
            if (!f.renameTo(File(data, f.name))) {
                info.delete(); data.delete(); slot.delete(); fail++
            }
        }
        if (fail > 0) throw IOException("$fail item tidak bisa dipindah ke sampah (tidak dihapus)")
    }

    fun openTrash() {
        val entries = mutableListOf<TrashEntry>()
        for (v in volumes()) {
            val s = File(v, TRASH).listFiles() ?: continue
            for (slot in s) {
                val d = File(slot, "d").listFiles()
                if (d.isNullOrEmpty()) continue
                try {
                    BufferedReader(InputStreamReader(FileInputStream(File(slot, "asal")), Charsets.UTF_8)).use { inp ->
                        val origin = inp.readLine() ?: return@use
                        entries += TrashEntry(slot, d[0], origin)
                    }
                } catch (_: IOException) {
                }
            }
        }
        if (entries.isEmpty()) {
            dismissModal()
            toast("Tempat sampah kosong")
            return
        }
        _ui.update { it.copy(modal = ActiveModal.TrashDialog(entries)) }
    }

    fun restoreTrash(entry: TrashEntry) {
        dismissModal()
        runJob("Memulihkan") {
            val to = File(entry.origin)
            to.parentFile?.mkdirs()
            if (!entry.data.renameTo(unique(to))) throw IOException("Gagal memulihkan")
            remove(entry.slot)
        }
    }

    // ---------- Recent, Folder Size, Junk ----------
    private fun rememberRecent(f: File) {
        if (f.path.startsWith(ctx.cacheDir.path)) return
        val l = historyList()
        l.remove(f.path)
        l.add(0, f.path)
        prefs.edit().putString("recent", l.take(30).joinToString("\n")).apply()
    }

    private fun historyList(): MutableList<String> =
        (prefs.getString("recent", "") ?: "").split("\n").filter { it.isNotEmpty() }.toMutableList()

    fun openRecent() {
        val l = historyList().filter { File(it).isFile }
        if (l.isEmpty()) {
            dismissModal()
            toast("Belum ada riwayat")
            return
        }
        _ui.update { it.copy(modal = ActiveModal.RecentDialog(l)) }
    }

    fun clearRecent() {
        prefs.edit().remove("recent").apply()
        dismissModal()
    }

    fun analyzeSizes(dir: File = panes[activeIdx].dir) {
        if (panes[activeIdx].zip != null) {
            toast("Keluar dari ZIP dulu")
            return
        }
        dismissModal()
        runJob("Menghitung ukuran") {
            val fs = dir.listFiles() ?: throw IOException("Tidak bisa membaca folder")
            val entries = fs.map { SizeEntry(it, calcSize(it)) }.sortedByDescending { it.bytes }
            withContext(Dispatchers.Main) {
                _ui.update { it.copy(modal = ActiveModal.FolderSizes(dir, entries)) }
            }
        }
    }

    fun scanJunk(root: File = panes[activeIdx].dir) {
        if (panes[activeIdx].zip != null) {
            toast("Keluar dari ZIP dulu")
            return
        }
        dismissModal()
        runJob("Memindai") {
            val found = LinkedHashMap<File, String>()
            val bySize = HashMap<Long, MutableList<File>>()
            walkJunk(root, false, found, bySize)
            for (same in bySize.values) {
                if (same.size < 2) continue
                val first = HashMap<String, File>()
                same.sort()
                for (f in same) {
                    val h = md5(f) ?: continue
                    val prev = first.putIfAbsent(h, f)
                    if (prev != null) found[f] = "Duplikat dari ${prev.name}"
                }
            }
            val list = found.entries.map { JunkEntry(it.key, it.value) }
            withContext(Dispatchers.Main) {
                if (list.isEmpty()) toast("Tidak ada temuan")
                else _ui.update { it.copy(modal = ActiveModal.JunkResults(root, list)) }
            }
        }
    }

    private fun walkJunk(dir: File, cache: Boolean, found: MutableMap<File, String>, bySize: MutableMap<Long, MutableList<File>>) {
        val fs = dir.listFiles() ?: return
        for (f in fs) {
            if (cancelFlag.get()) throw IOException("Dibatalkan")
            val n = f.name.lowercase()
            if (n == TRASH.lowercase() || canonical(f).isEmpty()) continue
            if (f.isDirectory) {
                if (f.path.endsWith("/Android")) continue
                val c = f.list()
                if (c != null && c.isEmpty()) found[f] = "Folder kosong"
                else walkJunk(f, cache || n == "cache" || n == ".cache" || n == ".thumbnails", found, bySize)
            } else if (n.endsWith(".tmp") || n.endsWith(".log")) {
                found[f] = "File .${ext(n)}"
            } else if (cache) {
                found[f] = "Cache"
            } else if (f.length() > 0) {
                bySize.getOrPut(f.length()) { mutableListOf() }.add(f)
            }
        }
    }

    private fun md5(f: File): String? = try {
        FileInputStream(f).use { inp ->
            val md = MessageDigest.getInstance("MD5")
            val buf = ByteArray(65536)
            while (true) {
                val n = inp.read(buf)
                if (n <= 0) break
                if (cancelFlag.get()) throw IOException("Dibatalkan")
                md.update(buf, 0, n)
            }
            md.digest().contentToString()
        }
    } catch (_: Exception) {
        null
    }

    // ---------- Job & Stream Helpers ----------
    private fun runJob(label: String, block: suspend () -> Unit) {
        cancelFlag.set(false)
        _ui.update { it.copy(busyLabel = "$label…") }
        viewModelScope.launch(Dispatchers.IO) {
            var error: String? = null
            try {
                block()
            } catch (e: Exception) {
                error = if (cancelFlag.get()) "Dibatalkan" else e.message ?: "Gagal"
            }
            withContext(Dispatchers.Main) {
                _ui.update { it.copy(busyLabel = null) }
                if (error != null) toast(error)
                refresh()
            }
        }
    }

    private fun writeStream(inp: InputStream, out: File) {
        var done = false
        try {
            FileOutputStream(out).use { os ->
                val buf = ByteArray(65536)
                while (true) {
                    val n = inp.read(buf)
                    if (n <= 0) break
                    if (cancelFlag.get()) throw IOException("Dibatalkan")
                    os.write(buf, 0, n)
                }
                done = true
            }
        } finally {
            if (!done) out.delete()
        }
    }

    private fun copyRecursive(src: File, out: File) {
        if (src.isDirectory) {
            val fs = src.listFiles()
            if (fs == null || !(out.mkdirs() || out.isDirectory)) throw IOException("Tidak bisa menyalin ${src.name}")
            for (f in fs) copyRecursive(f, File(out, f.name))
        } else {
            FileInputStream(src).use { inp -> writeStream(inp, out) }
        }
    }

    private fun calcSize(f: File): Long {
        if (cancelFlag.get()) throw IOException("Dibatalkan")
        if (!f.isDirectory) return f.length()
        var t = 0L
        val fs = if (f.absolutePath == canonical(f)) f.listFiles() else null
        if (fs != null) for (c in fs) t += calcSize(c)
        return t
    }

    private fun extractZip(zip: File, base: String, out: File) {
        ZipFile(zip).use { z ->
            val single = base.isNotEmpty() && !base.endsWith("/")
            for (e in Collections.list(z.entries())) {
                if (cancelFlag.get()) throw IOException("Dibatalkan")
                val n = e.name
                if (if (single) n != base else !n.startsWith(base)) continue
                val f = if (single) out else File(out, n.substring(base.length))
                if (!single && !inside(f, out)) throw IOException("ZIP berbahaya: path keluar folder")
                if (e.isDirectory) f.mkdirs()
                else {
                    f.parentFile?.mkdirs()
                    z.getInputStream(e).use { inp -> writeStream(inp, f) }
                }
            }
        }
    }

    private fun addToZip(z: ZipOutputStream, f: File, name: String) {
        if (cancelFlag.get()) throw IOException("Dibatalkan")
        if (f.isDirectory) {
            val fs = f.listFiles() ?: throw IOException("Tidak bisa membaca $name")
            z.putNextEntry(ZipEntry("$name/"))
            for (c in fs) addToZip(z, c, "$name/${c.name}")
        } else {
            z.putNextEntry(ZipEntry(name))
            FileInputStream(f).use { inp ->
                val buf = ByteArray(65536)
                while (true) {
                    val n = inp.read(buf)
                    if (n <= 0) break
                    if (cancelFlag.get()) throw IOException("Dibatalkan")
                    z.write(buf, 0, n)
                }
            }
        }
    }
}
