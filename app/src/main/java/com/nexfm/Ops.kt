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
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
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

        fun inside(child: File, parent: File): Boolean =
            (child.canonicalPath + "/").startsWith(parent.canonicalPath + "/")
    }

    private class PaneData(var dir: File) {
        var zip: File? = null
        var prefix: String = ""
        var filter: String = ""
        var index: List<ZipNode>? = null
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
    val saf = SafBridge(ctx)

    private val panes = listOf(PaneData(initialHome()), PaneData(initialHome()))
    private val cancelFlag = AtomicBoolean(false)
    private val searchCancelFlag = AtomicBoolean(false)
    private var searchJob: Job? = null

    private var activeIdx = 0
    private var hidden = prefs.getBoolean("hidden", false)
    private var sort = prefs.getInt("sort", 0)
    private var globalFilter = ""
    private var pendingHighlight: HighlightTarget? = null

    private var densityConfig = UiDensityConfig(
        compactMode = prefs.getBoolean("ui_compact", false),
        rowTextSp = prefs.getFloat("ui_text_sp", 12.5f),
        rowPaddingDp = prefs.getInt("ui_row_pad", 7),
    )

    private val _ui = MutableStateFlow(
        OpsUi(
            panes = panes.mapIndexed { idx, p -> toUi(idx, p) },
            hidden = hidden,
            sort = sort,
            hasPermission = checkStoragePermission(),
            volumes = saf.listVolumes(),
            history = loadHistory(),
            bookmarks = bookmarks().toList(),
            densityConfig = densityConfig,
        ),
    )
    val ui: StateFlow<OpsUi> = _ui.asStateFlow()

    var onOpenEditor: ((File) -> Unit)? = null
    var onOpenViewer: ((File) -> Unit)? = null
    var onOpenVideo: ((File) -> Unit)? = null
    var onLaunchIntent: ((Intent) -> Unit)? = null
    var onRequestSafTree: ((String, Intent) -> Unit)? = null

    init {
        removeRecursive(File(ctx.cacheDir, "open"))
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
        _ui.update {
            it.copy(
                hasPermission = checkStoragePermission(),
                volumes = saf.listVolumes(),
            )
        }
        refresh()
    }

    fun refreshVolumes() {
        viewModelScope.launch(Dispatchers.IO) {
            val vols = saf.listVolumes()
            withContext(Dispatchers.Main) {
                _ui.update { it.copy(volumes = vols) }
            }
        }
    }

    fun requestSafAccess(rootPath: String) {
        onRequestSafTree?.invoke(rootPath, saf.buildOpenTreeIntent(rootPath))
    }

    fun onSafTreeGranted(rootPath: String, uri: Uri) {
        saf.saveTreeUri(rootPath, uri)
        refreshVolumes()
        refresh()
        toast("Izin akses penyimpanan eksternal tersimpan")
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
        refreshVolumes()
    }

    // ---------- Density / MT Compact Customization ----------
    fun setCompactPreset(compact: Boolean) {
        densityConfig = if (compact) {
            UiDensityConfig(compactMode = true, rowTextSp = 11f, rowPaddingDp = 3)
        } else {
            UiDensityConfig(compactMode = false, rowTextSp = 12.5f, rowPaddingDp = 7)
        }
        saveDensity()
    }

    fun setRowTextSp(sp: Float) {
        densityConfig = densityConfig.copy(rowTextSp = sp.coerceIn(9.5f, 17f))
        saveDensity()
    }

    fun setRowPaddingDp(dp: Int) {
        densityConfig = densityConfig.copy(rowPaddingDp = dp.coerceIn(1, 14))
        saveDensity()
    }

    private fun saveDensity() {
        prefs.edit()
            .putBoolean("ui_compact", densityConfig.compactMode)
            .putFloat("ui_text_sp", densityConfig.rowTextSp)
            .putInt("ui_row_pad", densityConfig.rowPaddingDp)
            .apply()
        _ui.update { it.copy(densityConfig = densityConfig) }
    }

    private fun toUi(idx: Int, p: PaneData): PaneUi {
        val folders = p.items.count { it.dir }
        val (used, total, free) = saf.statsFor(p.dir)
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
            usedText = Formatter.formatShortFileSize(ctx, used),
            freeText = Formatter.formatShortFileSize(ctx, free),
            totalText = Formatter.formatShortFileSize(ctx, total),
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
                bookmarks = bookmarks().toList(),
                densityConfig = densityConfig,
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
                                size = if (f.isDirectory) 0L else f.length(),
                                time = f.lastModified(),
                            )
                        }
                    } else {
                        val safItems = saf.listViaSaf(dir, showHidden)
                        if (safItems != null) out.addAll(safItems)
                    }
                } else {
                    // Lazy Open: hanya membaca Central Directory header ZIP tanpa mengekstrak isi
                    if (index == null) {
                        ZipFile(zip).use { z ->
                            val list = ArrayList<ZipNode>()
                            val en = z.entries()
                            while (en.hasMoreElements()) {
                                val e = en.nextElement()
                                list += ZipNode(
                                    name = e.name,
                                    size = e.size,
                                    compressedSize = e.compressedSize,
                                    time = e.time,
                                    isDir = e.isDirectory,
                                    method = e.method,
                                )
                            }
                            index = list
                        }
                    }
                    val map = LinkedHashMap<String, FileItem>()
                    for (e in index.orEmpty()) {
                        val n = e.name
                        if (!n.startsWith(prefix) || n.length == prefix.length) continue
                        val rest = n.substring(prefix.length)
                        val s = rest.indexOf('/')
                        val name = if (s < 0) rest else rest.substring(0, s)
                        if (name.isEmpty()) continue
                        val isDir = s >= 0 || e.isDir
                        val entryKey = prefix + name + if (isDir) "/" else ""
                        map[entryKey] = FileItem(
                            name = name,
                            entry = entryKey,
                            dir = isDir,
                            size = if (isDir) 0L else e.size,
                            time = e.time,
                            compressedSize = if (isDir) -1L else e.compressedSize,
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
                val hl = pendingHighlight
                if (hl != null && hl.paneIdx == idx) {
                    pendingHighlight = null
                    _ui.update { it.copy(highlightTarget = hl) }
                }
                emit()
                if (err != null) toast("Gagal membaca: $err")
            }
        }
    }

    fun clearHighlight() {
        _ui.update { it.copy(highlightTarget = null) }
    }

    private fun go(idx: Int, record: Boolean = true) {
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
        if (record) {
            if (p.zip != null && p.prefix.isEmpty()) {
                recordHistory(HistoryEntry(HistoryKind.ARCHIVE, p.zip!!.name, p.zip!!.path))
            } else if (p.zip == null) {
                recordHistory(HistoryEntry(HistoryKind.FOLDER, p.dir.name.ifEmpty { "/" }, p.dir.path))
            }
        }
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
            if (k in p.sel) {
                openActionSheetForPane(idx)
            } else {
                p.sel.add(k)
                p.anchor = k
                emit()
            }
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
            if (parent != null && (parent.canRead() || saf.resolveDocument(parent) != null)) p.dir = parent
        }
        go(idx, record = false)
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

    fun selectAllForSheet(idx: Int = activeIdx) {
        val p = panes[idx]
        if (p.items.isEmpty()) return
        activeIdx = idx
        p.sel.clear()
        p.items.forEach { p.sel.add(it.key) }
        p.anchor = null
        emit()
        _ui.update { it.copy(modal = ActiveModal.ActionSheet(idx, p.items.toList())) }
    }

    fun quickTransferSelected(idx: Int = activeIdx, move: Boolean) {
        val p = panes[idx]
        val list = p.items.filter { it.key in p.sel }
        if (list.isEmpty()) return
        if (p.zip != null) {
            if (move) {
                toast("Gunakan Ekstrak atau Hapus dari menu arsip")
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
            val list = p.items.filter { it.key in p.sel }
            if (list.isNotEmpty()) promptDeleteFromZip(idx, list)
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
        go(dstIdx, record = false)
        selectPane(srcIdx)
    }

    private fun browseZip(idx: Int, f: File) {
        if (!f.canRead() && saf.resolveDocument(f) != null) {
            val cached = File(ctx.cacheDir, "open/saf_zip_${f.name}")
            runJob("Membuka ${f.name}") {
                cached.parentFile?.mkdirs()
                saf.openInput(f).use { inp -> writeStream(inp, cached) }
                withContext(Dispatchers.Main) {
                    val p = panes[idx]
                    p.zip = cached
                    p.prefix = ""
                    p.index = null
                    go(idx)
                }
            }
            return
        }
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
            go(idx, record = false)
        } else {
            // Klik satu kali pada file di dalam ZIP/APK: ekstrak hanya file tersebut ke cache temp lalu buka
            val zip = p.zip ?: return
            val out = File(ctx.cacheDir, "open/${System.currentTimeMillis()}/${it.name}")
            runJob("Membuka ${it.name}") {
                out.parentFile?.mkdirs()
                ZipFile(zip).use { z ->
                    val ze = z.getEntry(it.entry) ?: throw IOException("Entry tidak ditemukan")
                    z.getInputStream(ze).use { inp -> writeStream(inp, out) }
                }
                withContext(Dispatchers.Main) { openFile(out) }
            }
        }
    }

    fun openFile(f: File) {
        if (!f.canRead() && saf.resolveDocument(f) != null) {
            val out = File(ctx.cacheDir, "open/${System.currentTimeMillis()}/${f.name}")
            runJob("Menyiapkan ${f.name}") {
                out.parentFile?.mkdirs()
                saf.openInput(f).use { inp -> writeStream(inp, out) }
                withContext(Dispatchers.Main) { launchInternalOrExternal(out) }
            }
            return
        }
        rememberRecent(f)
        launchInternalOrExternal(f)
    }

    private fun launchInternalOrExternal(f: File) {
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
            toast("Gunakan tombol + dari folder untuk menyalin masuk ke ZIP")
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
            val ok = name.isNotEmpty() && if (isFolder) saf.mkdir(f) else saf.createNewFile(f)
            if (!ok) toast("Gagal membuat — periksa izin folder")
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
        emit()
        toast("Tersimpan di bookmark")
    }

    fun openPlaces() {
        val vols = saf.listVolumes().map { it.path }
        val marks = bookmarks().toList()
        _ui.update { it.copy(modal = ActiveModal.PlacesDialog(vols, marks)) }
    }

    fun openVolume(vol: StorageVolumeInfo) {
        val dir = File(vol.path)
        if (!dir.canRead() && !vol.safGranted && vol.kind != VolumeKind.ROOT) {
            toast("Pilih folder root ${vol.label} untuk memberi izin akses")
            requestSafAccess(vol.path)
            return
        }
        jumpTo(dir)
    }

    fun jumpTo(dir: File, paneIdx: Int = activeIdx) {
        val p = panes[paneIdx]
        p.dir = dir
        p.zip = null
        p.index = null
        p.prefix = ""
        dismissModal()
        go(paneIdx)
    }

    fun removeBookmark(path: String) {
        val marks = bookmarks()
        if (marks.remove(path)) {
            prefs.edit().putStringSet("marks", marks).apply()
            toast("Bookmark dihapus")
            emit()
            if (_ui.value.modal is ActiveModal.PlacesDialog) openPlaces()
        }
    }

    fun bookmarks(): MutableSet<String> = TreeSet(prefs.getStringSet("marks", emptySet()) ?: emptySet())

    // ---------- History (Sejarah: folder, arsip, //SEARCH//) ----------
    private fun loadHistory(): List<HistoryEntry> {
        val raw = prefs.getString("hist_v2", "") ?: return emptyList()
        return raw.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split("\t")
                if (parts.size < 4) return@mapNotNull null
                val kind = runCatching { HistoryKind.valueOf(parts[0]) }.getOrNull() ?: return@mapNotNull null
                HistoryEntry(
                    kind = kind,
                    title = parts[1],
                    path = parts[2],
                    query = parts[3],
                    timestamp = parts.getOrNull(4)?.toLongOrNull() ?: 0L,
                )
            }
            .toList()
    }

    private fun recordHistory(entry: HistoryEntry) {
        val list = loadHistory().toMutableList()
        list.removeAll { it.kind == entry.kind && it.path == entry.path && it.query == entry.query }
        list.add(0, entry)
        val trimmed = list.take(60)
        val serialized = trimmed.joinToString("\n") { e ->
            listOf(
                e.kind.name,
                e.title.replace("\t", " ").replace("\n", " "),
                e.path.replace("\t", " ").replace("\n", " "),
                e.query.replace("\t", " ").replace("\n", " "),
                e.timestamp.toString(),
            ).joinToString("\t")
        }
        prefs.edit().putString("hist_v2", serialized).apply()
        _ui.update { it.copy(history = trimmed) }
    }

    fun clearHistory() {
        prefs.edit().remove("hist_v2").apply()
        _ui.update { it.copy(history = emptyList()) }
        toast("Sejarah dibersihkan")
    }

    fun openHistoryEntry(entry: HistoryEntry) {
        when (entry.kind) {
            HistoryKind.FOLDER -> {
                val d = File(entry.path)
                if (d.isDirectory || saf.resolveDocument(d) != null) jumpTo(d)
                else toast("Folder tidak ditemukan")
            }
            HistoryKind.ARCHIVE -> {
                val f = File(entry.path)
                if (f.isFile) openZip(activeIdx, f)
                else toast("Arsip tidak ditemukan")
            }
            HistoryKind.SEARCH -> {
                val last = _ui.value.lastSearch
                if (last != null && last.query.equals(entry.query, ignoreCase = true) && last.root.path == entry.path) {
                    _ui.update { it.copy(modal = last) }
                } else {
                    val rootDir = File(entry.path).takeIf { it.exists() } ?: Environment.getExternalStorageDirectory()
                    _ui.update {
                        it.copy(
                            modal = ActiveModal.SearchPrompt(
                                dir = rootDir,
                                storageRoot = Environment.getExternalStorageDirectory(),
                                initialFilter = entry.query,
                                isZip = false,
                                defaultHidden = hidden,
                            ),
                        )
                    }
                }
            }
        }
    }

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

    // ---------- Fast Parallel Search, Fullscreen, Reopen & RGB Highlight ----------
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

    fun reopenLastSearch() {
        val last = _ui.value.lastSearch ?: return
        _ui.update { it.copy(modal = last) }
    }

    fun toggleSearchFullscreen() {
        _ui.update { state ->
            val modal = state.modal as? ActiveModal.SearchResults
            val updatedLast = state.lastSearch?.let { it.copy(isFullscreen = !it.isFullscreen) }
            val updatedModal = modal?.copy(isFullscreen = !modal.isFullscreen) ?: state.modal
            state.copy(modal = updatedModal, lastSearch = updatedLast)
        }
    }

    fun stopSearch() {
        searchCancelFlag.set(true)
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
            recordHistory(HistoryEntry(HistoryKind.SEARCH, "//SEARCH//$q", zip.path, q))
            val matches = p.index.orEmpty()
                .filter { it.name.lowercase().contains(q) }
                .map { e ->
                    FileItem(
                        name = e.name,
                        entry = e.name,
                        file = zip,
                        dir = e.isDir,
                        size = e.size,
                        time = e.time,
                        compressedSize = e.compressedSize,
                    )
                }
            val sr = ActiveModal.SearchResults(zip, q, matches, scanning = false, scannedDirs = 1)
            _ui.update { it.copy(modal = sr, lastSearch = sr) }
            if (matches.isEmpty()) toast("Tidak ditemukan di arsip")
            return
        }
        if (q.isEmpty()) return

        recordHistory(HistoryEntry(HistoryKind.SEARCH, "//SEARCH//$q", root.path, q))
        searchJob?.cancel()
        searchCancelFlag.set(false)

        val initial = ActiveModal.SearchResults(root, q, emptyList(), scanning = true, scannedDirs = 0)
        _ui.update { it.copy(modal = initial, lastSearch = initial) }

        searchJob = viewModelScope.launch(Dispatchers.IO) {
            val foundQueue = ConcurrentLinkedQueue<FileItem>()
            val visited = ConcurrentHashMap.newKeySet<String>()
            val channel = Channel<File>(Channel.UNLIMITED)
            val pendingDirs = AtomicInteger(1)
            val scannedDirs = AtomicInteger(0)
            channel.trySend(root)

            val workerCount = Runtime.getRuntime().availableProcessors().coerceIn(4, 8)

            // Batching / Throttling UI updater (every 150ms)
            val tickerJob = launch {
                while (isActive && !searchCancelFlag.get() && pendingDirs.get() > 0) {
                    delay(150L)
                    val snap = foundQueue.toList()
                    val dirs = scannedDirs.get()
                    withContext(Dispatchers.Main) {
                        _ui.update { st ->
                            val fs = st.lastSearch?.isFullscreen ?: false
                            val next = ActiveModal.SearchResults(root, q, snap, scanning = true, scannedDirs = dirs, isFullscreen = fs)
                            st.copy(
                                lastSearch = next,
                                modal = if (st.modal is ActiveModal.SearchResults) next else st.modal,
                            )
                        }
                    }
                }
            }

            val workers = List(workerCount) {
                launch(Dispatchers.IO) {
                    for (dir in channel) {
                        if (searchCancelFlag.get()) {
                            if (pendingDirs.decrementAndGet() <= 0) channel.close()
                            continue
                        }
                        val canon = try { dir.canonicalPath } catch (_: IOException) { dir.absolutePath }
                        if (visited.add(canon)) {
                            scannedDirs.incrementAndGet()
                            // File.list() jauh lebih ringan dibanding File.listFiles() sebelum alokasi File
                            val names = dir.list()
                            if (names != null) {
                                for (n in names) {
                                    if (searchCancelFlag.get()) break
                                    if (n == TRASH || (!includeHidden && n.startsWith("."))) continue
                                    val f = File(dir, n)
                                    val isDir = f.isDirectory
                                    val path = f.path
                                    val isVirtualSys = path.startsWith("/proc") || path.startsWith("/sys") || path.startsWith("/dev")

                                    val nameMatch = n.lowercase().contains(q)
                                    val contentMatch = !nameMatch && searchContent && !isVirtualSys && !isDir && hasText(f, q)
                                    if (nameMatch || contentMatch) {
                                        foundQueue.add(
                                            FileItem(
                                                name = n,
                                                file = f,
                                                dir = isDir,
                                                size = if (isDir) 0L else f.length(),
                                                time = f.lastModified(),
                                            ),
                                        )
                                    }

                                    if (searchZip && !isVirtualSys && !isDir && isZip(n)) {
                                        try {
                                            ZipFile(f).use { z ->
                                                val entries = z.entries()
                                                while (entries.hasMoreElements() && !searchCancelFlag.get()) {
                                                    val e = entries.nextElement()
                                                    if (e.name.lowercase().contains(q)) {
                                                        foundQueue.add(
                                                            FileItem(
                                                                name = "${f.name}/${e.name}",
                                                                entry = e.name,
                                                                file = f,
                                                                dir = e.isDirectory,
                                                                size = e.size,
                                                                time = e.time,
                                                                compressedSize = e.compressedSize,
                                                            ),
                                                        )
                                                    }
                                                }
                                            }
                                        } catch (_: Exception) {
                                        }
                                    }

                                    if (isDir) {
                                        pendingDirs.incrementAndGet()
                                        channel.trySend(f)
                                    }
                                }
                            }
                        }
                        if (pendingDirs.decrementAndGet() <= 0) {
                            channel.close()
                        }
                    }
                }
            }

            workers.forEach { it.join() }
            tickerJob.cancel()

            val finalList = foundQueue.toList().sortedWith(compareBy<FileItem> { !it.dir }.thenBy { it.name.lowercase() })
            val finalDirs = scannedDirs.get()
            withContext(Dispatchers.Main) {
                _ui.update { st ->
                    val fs = st.lastSearch?.isFullscreen ?: false
                    val doneState = ActiveModal.SearchResults(root, q, finalList, scanning = false, scannedDirs = finalDirs, isFullscreen = fs)
                    st.copy(
                        lastSearch = doneState,
                        modal = if (st.modal is ActiveModal.SearchResults) doneState else st.modal,
                    )
                }
                if (finalList.isEmpty()) toast("Tidak ditemukan")
            }
        }
    }

    /**
     * Klik item hasil pencarian: tutup dialog, panel aktif langsung pindah ke folder induknya,
     * daftar scroll ke item tersebut, dan nyalakan sorotan kedip RGB 3-4 detik.
     */
    fun revealSearchHit(item: FileItem) {
        dismissModal()
        val paneIdx = activeIdx
        val p = panes[paneIdx]
        if (item.entry.isNotEmpty() && item.file != null) {
            p.dir = item.file.parentFile ?: p.dir
            p.zip = item.file
            p.index = null
            val trimmed = item.entry.trimEnd('/')
            val slash = trimmed.lastIndexOf('/')
            val parentPrefix = if (slash >= 0) trimmed.substring(0, slash + 1) else ""
            p.prefix = parentPrefix
            val targetKey = item.entry
            pendingHighlight = HighlightTarget(paneIdx, targetKey, System.currentTimeMillis())
            go(paneIdx)
            return
        }
        val f = item.file ?: return
        val parent = f.parentFile ?: f
        p.dir = parent
        p.zip = null
        p.index = null
        p.prefix = ""
        pendingHighlight = HighlightTarget(paneIdx, f.path, System.currentTimeMillis())
        go(paneIdx)
    }

    fun openSearchHitDirect(item: FileItem) {
        if (item.entry.isNotEmpty() && item.file != null) {
            revealSearchHit(item)
            return
        }
        val f = item.file ?: return
        if (f.isDirectory) jumpTo(f)
        else {
            dismissModal()
            openFile(f)
        }
    }

    private fun hasText(f: File, q: String): Boolean {
        if (f.length() > 1048576 || !f.name.lowercase().matches(SEARCH_EXT)) return false
        return try {
            BufferedReader(InputStreamReader(FileInputStream(f), Charsets.UTF_8)).use { reader ->
                while (!searchCancelFlag.get()) {
                    val line = reader.readLine() ?: break
                    if (line.lowercase().contains(q)) return true
                }
            }
            false
        } catch (_: IOException) {
            false
        }
    }

    // ---------- Actions on selected items & Full ZIP context menu ----------
    fun extractFromZip(paneIdx: Int, items: List<FileItem>) {
        val zip = panes[paneIdx].zip ?: return
        val target = panes[1 - paneIdx].dir
        dismissModal()
        clearSelection(paneIdx)
        runJob("Mengekstrak") {
            for (x in items) extractZip(zip, x.entry, unique(File(target, x.name)))
        }
    }

    fun openZipEntryExternal(paneIdx: Int, item: FileItem, internalViewer: Boolean) {
        val zip = panes[paneIdx].zip ?: return
        dismissModal()
        clearSelection(paneIdx)
        val out = File(ctx.cacheDir, "open/${System.currentTimeMillis()}/${item.name}")
        runJob("Menyiapkan ${item.name}") {
            out.parentFile?.mkdirs()
            ZipFile(zip).use { z ->
                val ze = z.getEntry(item.entry) ?: throw IOException("Entry tidak ditemukan")
                z.getInputStream(ze).use { inp -> writeStream(inp, out) }
            }
            withContext(Dispatchers.Main) {
                if (internalViewer) openFile(out) else viewExternal(out)
            }
        }
    }

    fun promptDeleteFromZip(paneIdx: Int, items: List<FileItem>) {
        clearSelection(paneIdx)
        _ui.update {
            it.copy(
                modal = ActiveModal.ConfirmDialog(
                    title = "Hapus dari arsip?",
                    message = "Hapus ${items.size} item dari ${panes[paneIdx].zip?.name ?: "ZIP"}?",
                    confirmLabel = "Hapus",
                ) { deleteFromZip(paneIdx, items) },
            )
        }
    }

    fun deleteFromZip(paneIdx: Int, items: List<FileItem>) {
        val zip = panes[paneIdx].zip ?: return
        val targets = items.map { it.entry }
        dismissModal()
        clearSelection(paneIdx)
        runJob("Memperbarui arsip") {
            rewriteZip(zip) { entryName ->
                val remove = targets.any { t ->
                    if (t.endsWith("/")) entryName.startsWith(t) else entryName == t
                }
                if (remove) null else entryName
            }
            panes[paneIdx].index = null
        }
    }

    fun promptRenameZipEntry(paneIdx: Int, item: FileItem) {
        val zip = panes[paneIdx].zip ?: return
        val p = panes[paneIdx]
        clearSelection(paneIdx)
        _ui.update {
            it.copy(
                modal = ActiveModal.InputPrompt("Ganti nama di arsip", item.name, "Nama baru") { newName ->
                    if (newName.isEmpty() || newName.contains("/")) {
                        toast("Nama tidak valid")
                        return@InputPrompt
                    }
                    val oldEntry = item.entry
                    val newEntry = p.prefix + newName + if (item.dir) "/" else ""
                    if (oldEntry == newEntry) return@InputPrompt
                    runJob("Mengubah nama di arsip") {
                        rewriteZip(zip) { entryName ->
                            when {
                                item.dir && entryName.startsWith(oldEntry) -> newEntry + entryName.removePrefix(oldEntry)
                                !item.dir && entryName == oldEntry -> newEntry
                                else -> entryName
                            }
                        }
                        panes[paneIdx].index = null
                    }
                },
            )
        }
    }

    fun computeZipProperties(paneIdx: Int, items: List<FileItem>) {
        val p = panes[paneIdx]
        val zip = p.zip ?: return
        dismissModal()
        clearSelection(paneIdx)
        val index = p.index.orEmpty()
        var totalSize = 0L
        var totalComp = 0L
        var count = 0
        var methodName = "-"
        for (it in items) {
            if (it.dir) {
                for (n in index) {
                    if (n.name.startsWith(it.entry) && !n.isDir) {
                        totalSize += maxOf(0L, n.size)
                        totalComp += maxOf(0L, n.compressedSize)
                        count++
                    }
                }
            } else {
                val node = index.firstOrNull { n -> n.name == it.entry }
                totalSize += maxOf(0L, node?.size ?: it.size)
                totalComp += maxOf(0L, node?.compressedSize ?: it.compressedSize)
                count++
                methodName = when (node?.method) {
                    ZipEntry.STORED -> "Stored (0%)"
                    ZipEntry.DEFLATED -> "Deflated"
                    else -> "ZIP"
                }
            }
        }
        val ratio = if (totalSize > 0L) (((totalSize - totalComp) * 100.0) / totalSize).coerceAtLeast(0.0) else 0.0
        val body = buildString {
            append("Arsip: ${zip.name}\n")
            append("Entry: ${if (items.size == 1) items[0].entry else "${items.size} dipilih"}\n")
            append("Berkas: $count item\n")
            append("Ukuran Asli: ${Formatter.formatShortFileSize(ctx, totalSize)} ($totalSize B)\n")
            append("Terkompresi: ${Formatter.formatShortFileSize(ctx, totalComp)} ($totalComp B)\n")
            append("Rasio Hemat: ${"%.1f".format(ratio)}%\n")
            append("Metode: $methodName")
        }
        _ui.update { it.copy(modal = ActiveModal.Properties("Detail Arsip", body)) }
    }

    private fun rewriteZip(zip: File, mapper: (String) -> String?) {
        val tmp = File(ctx.cacheDir, "zip_tmp_${System.currentTimeMillis()}.zip")
        var ok = false
        try {
            ZipFile(zip).use { srcZip ->
                ZipOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { zos ->
                    val buf = ByteArray(65536)
                    val entries = srcZip.entries()
                    while (entries.hasMoreElements()) {
                        if (cancelFlag.get()) throw IOException("Dibatalkan")
                        val e = entries.nextElement()
                        val mappedName = mapper(e.name) ?: continue
                        val newEntry = ZipEntry(mappedName).apply { time = e.time }
                        zos.putNextEntry(newEntry)
                        if (!e.isDirectory) {
                            srcZip.getInputStream(e).use { inp ->
                                while (true) {
                                    val n = inp.read(buf)
                                    if (n <= 0) break
                                    if (cancelFlag.get()) throw IOException("Dibatalkan")
                                    zos.write(buf, 0, n)
                                }
                            }
                        }
                        zos.closeEntry()
                    }
                    ok = true
                }
            }
            if (ok) {
                saf.openOutput(zip).use { out ->
                    FileInputStream(tmp).use { inp -> inp.copyTo(out) }
                }
            }
        } finally {
            tmp.delete()
        }
    }

    private fun addFilesToZip(zip: File, prefix: String, files: List<File>, move: Boolean) {
        val tmp = File(ctx.cacheDir, "zip_add_${System.currentTimeMillis()}.zip")
        val addedNames = files.map { prefix + it.name + if (it.isDirectory) "/" else "" }
        var ok = false
        try {
            ZipFile(zip).use { srcZip ->
                ZipOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { zos ->
                    val buf = ByteArray(65536)
                    val entries = srcZip.entries()
                    while (entries.hasMoreElements()) {
                        if (cancelFlag.get()) throw IOException("Dibatalkan")
                        val e = entries.nextElement()
                        val conflict = addedNames.any { a -> if (a.endsWith("/")) e.name.startsWith(a) else e.name == a }
                        if (conflict) continue
                        zos.putNextEntry(ZipEntry(e.name).apply { time = e.time })
                        if (!e.isDirectory) {
                            srcZip.getInputStream(e).use { inp ->
                                while (true) {
                                    val n = inp.read(buf)
                                    if (n <= 0) break
                                    zos.write(buf, 0, n)
                                }
                            }
                        }
                        zos.closeEntry()
                    }
                    for (f in files) addToZip(zos, f, prefix + f.name)
                    ok = true
                }
            }
            if (ok) {
                saf.openOutput(zip).use { out ->
                    FileInputStream(tmp).use { inp -> inp.copyTo(out) }
                }
                if (move) for (f in files) removeRecursive(f)
            }
        } finally {
            tmp.delete()
        }
    }

    fun copyOrMove(paneIdx: Int, files: List<File>, move: Boolean) {
        val dstPane = panes[1 - paneIdx]
        dismissModal()
        clearSelection(paneIdx)
        if (dstPane.zip != null) {
            val zip = dstPane.zip!!
            runJob(if (move) "Memindahkan ke arsip" else "Menambah ke arsip") {
                addFilesToZip(zip, dstPane.prefix, files, move)
                dstPane.index = null
            }
            return
        }
        val target = dstPane.dir
        runJob(if (move) "Memindahkan" else "Menyalin") {
            for (src in files) {
                if (cancelFlag.get()) break
                if (move && target == src.parentFile) continue
                if (src.isDirectory && inside(target, src)) throw IOException("Tidak bisa ke dalam folder itu sendiri")
                val out = unique(File(target, src.name))
                if (move && src.renameTo(out)) continue
                copyRecursive(src, out)
                if (move) removeRecursive(src)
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
                        if (name.isEmpty() || to.exists() || !saf.rename(f, to)) toast("Gagal, nama mungkin sudah ada atau butuh izin")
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
            if (name != n && (to.exists() || !saf.rename(f, to))) fail++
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
                ZipOutputStream(BufferedOutputStream(saf.openOutput(out))).use { z ->
                    for (s in files) addToZip(z, s, s.name)
                    done = true
                }
            } finally {
                if (!done) saf.delete(out)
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
                    saf.openInput(f).use { inp ->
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
        for (x in files) marks.add(x.path)
        prefs.edit().putStringSet("marks", marks).apply()
        dismissModal()
        clearSelection(paneIdx)
        emit()
        toast("Tersimpan di bookmark")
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
                if (!removeRecursive(f)) fail++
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
            removeRecursive(entry.slot)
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
            saf.openOutput(out).use { os ->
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
            if (!done) saf.delete(out)
        }
    }

    private fun removeRecursive(f: File): Boolean {
        val fs = f.listFiles()
        if (fs != null && f.absolutePath == canonical(f)) {
            for (c in fs) removeRecursive(c)
        } else if (fs == null) {
            saf.resolveDocument(f)?.let { return it.delete() }
        }
        return saf.delete(f)
    }

    private fun copyRecursive(src: File, out: File) {
        if (src.isDirectory) {
            val fs = src.listFiles()
            if (!(saf.mkdir(out) || out.isDirectory)) throw IOException("Tidak bisa membuat ${out.name}")
            if (fs != null) {
                for (f in fs) copyRecursive(f, File(out, f.name))
            } else {
                val safItems = saf.listViaSaf(src, true) ?: throw IOException("Tidak bisa membaca ${src.name}")
                for (item in safItems) {
                    val child = item.file ?: continue
                    copyRecursive(child, File(out, child.name))
                }
            }
        } else {
            saf.openInput(src).use { inp -> writeStream(inp, out) }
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
                if (e.isDirectory) saf.mkdir(f)
                else {
                    f.parentFile?.let { if (!it.exists()) saf.mkdir(it) }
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
            saf.openInput(f).use { inp ->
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
