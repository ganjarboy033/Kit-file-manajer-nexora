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
import com.filelite.debug.AppLog
import com.filelite.debug.DebugActivity
import com.nexfm.archive.ArchiveCreator
import com.nexfm.archive.ArchiveEngine
import com.nexfm.archive.ArchiveSettings
import com.nexfm.archive.CreateOptions
import com.nexfm.archive.NexFmArchiveTaskRunner
import com.nexfm.archive.SessionPasswords
import com.nexfm.archive.SplitMode
import com.nexfm.archive.TestReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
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
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject

class Ops(app: Application) : AndroidViewModel(app) {
    companion object {
        const val TRASH = ".FileLiteTrash"
        const val MR_HIST_PATTERN = "mr_hist_pattern"
        const val MR_HIST_FIND = "mr_hist_find"
        const val MR_HIST_REPLACE = "mr_hist_replace"
        private const val KEY_TABS_STATE = "tabs_state_v1"
        private const val KEY_ACTIVE_TAB = "active_tab_v1"
        private const val KEY_BOOKMARK_GROUPS = "bookmark_groups_v1"
        private const val KEY_HISTORY_SHEET_HEIGHT = "history_sheet_height_dp"
        private const val KEY_SEARCH_HISTORY = "search_query_history_v1"
        private const val KEY_FEAT_DIR_INFO = "feat_dir_info"
        private const val KEY_FEAT_SAVE_SEARCH_HIST = "feat_save_search_history"
        private const val KEY_FEAT_WILDCARD = "feat_wildcard_search"
        private const val KEY_FEAT_DEBUG_LOG = "feat_debug_logging"
        private const val KEY_FEAT_AUTO_RGB = "feat_auto_rgb_highlight"
        private const val KEY_FEAT_COMPACT_MASTER = "feat_compact_ui_master"
        private const val KEY_FEAT_COMPACT_DRAWER = "feat_compact_drawer"
        private const val KEY_FEAT_COMPACT_MENUS_OLD = "feat_compact_menus_dialogs"
        private const val KEY_FEAT_COMPACT_BARS_OLD = "feat_compact_bars"
        private const val KEY_FEAT_COMPACT_MENUS_POPUPS = "feat_compact_menus_popups"
        private const val KEY_FEAT_COMPACT_DIALOGS_SHEETS = "feat_compact_dialogs_sheets"
        private const val KEY_FEAT_COMPACT_TOP_BAR_TABS = "feat_compact_top_bar_tabs"
        private const val KEY_FEAT_COMPACT_BOTTOM_BATCH = "feat_compact_bottom_batch_tools"
        private const val KEY_FEAT_COMPACT_SETTINGS_LIST = "feat_compact_settings_list"

        fun wildcardToRegex(pattern: String): Regex {
            val sb = StringBuilder("^")
            for (ch in pattern) {
                when (ch) {
                    '*' -> sb.append(".*")
                    '?' -> sb.append(".")
                    '\\', '.', '[', ']', '{', '}', '(', ')', '+', '^', '$', '|' -> {
                        sb.append('\\').append(ch)
                    }
                    else -> sb.append(ch)
                }
            }
            sb.append('$')
            return Regex(sb.toString(), RegexOption.IGNORE_CASE)
        }

        fun compileSearchMatcher(query: String, wildcardEnabled: Boolean): (String) -> Boolean {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return { false }
            if (wildcardEnabled && (trimmed.contains('*') || trimmed.contains('?'))) {
                val regex = wildcardToRegex(trimmed)
                return { candidate -> regex.matches(candidate) }
            }
            val lower = trimmed.lowercase()
            return { candidate -> candidate.lowercase().contains(lower) }
        }

        fun relativePathFromRoot(root: File, item: FileItem): String {
            val target = item.file ?: return item.entry.ifEmpty { "/" }
            val rootPath = root.absolutePath.trimEnd('/')
            val parentPath = target.parentFile?.absolutePath ?: ""
            val relDir = when {
                parentPath == rootPath -> "/"
                rootPath.isNotEmpty() && parentPath.startsWith("$rootPath/") -> {
                    "./" + parentPath.removePrefix("$rootPath/") + "/"
                }
                parentPath.isEmpty() -> "/"
                else -> "$parentPath/"
            }
            return if (item.entry.isNotEmpty()) "$relDir${target.name} → ${item.entry}" else relDir
        }
        private val CODE_EXT = Regex(".*\\.(txt|md|json|xml|yml|yaml|java|kt|js|ts|html|css|py|c|cpp|h|gradle|properties|ini|conf|log|csv|smali)$")
        private val SEARCH_EXT = Regex(".*\\.(txt|md|json|xml|yml|yaml|java|kt|js|ts|html|css|py|c|cpp|h|sh|gradle|properties|ini|conf|log|csv)$")
        private val IMG_EXT = Regex(".*\\.(jpg|jpeg|png|gif|webp|bmp|svg|heic|avif)$")
        private val FONT_EXT = Regex(".*\\.(ttf|otf)$")
        private val ZIP_EXTS = setOf("zip", "jar", "apk", "apks", "apkm", "xapk", "aar", "epub", "docx", "cbz")
        private val MR_ZNUM = Regex("\\{z(\\d+)\\}")
        private val MR_NUM = Regex("\\{(\\d+)\\}")

        fun isZip(name: String): Boolean {
            val s = name.lowercase()
            if (s.endsWith(".zip.mp4")) return true
            return ext(s) in ZIP_EXTS
        }

        fun isAnyArchive(name: String): Boolean = isZip(name) || ArchiveEngine.isSupportedArchive(name)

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

        fun buildMultiRenamePreview(
            files: List<File>,
            pattern: String,
            find: String,
            replace: String,
            useRegex: Boolean,
        ): Pair<List<MultiRenamePreviewItem>, String?> {
            val compiledRegex = if (useRegex && find.isNotEmpty()) {
                try {
                    Regex(find)
                } catch (e: Exception) {
                    return emptyList<MultiRenamePreviewItem>() to ("Regex tidak valid: ${e.message ?: "kesalahan pola"}")
                }
            } else {
                null
            }
            val effectivePattern = pattern.ifEmpty { "{P}{S}" }
            val previews = ArrayList<MultiRenamePreviewItem>(files.size)
            val seenTargets = HashMap<String, Int>()
            for ((idx, f) in files.withIndex()) {
                val orig = f.name
                val dot = if (f.isDirectory) -1 else orig.lastIndexOf('.')
                val stem = if (dot > 0) orig.substring(0, dot) else orig
                val suffix = if (dot > 0) orig.substring(dot) else ""

                var next = effectivePattern.replace("{P}", stem).replace("{S}", suffix)
                next = MR_ZNUM.replace(next) { m ->
                    val raw = m.groupValues[1]
                    val start = raw.toIntOrNull() ?: 1
                    val width = maxOf(2, raw.length)
                    (start + idx).coerceAtLeast(0).toString().padStart(width, '0')
                }
                next = MR_NUM.replace(next) { m ->
                    val start = m.groupValues[1].toIntOrNull() ?: 1
                    (start + idx).coerceAtLeast(0).toString()
                }
                if (find.isNotEmpty()) {
                    next = if (compiledRegex != null) {
                        compiledRegex.replace(next, replace)
                    } else {
                        next.replace(find, replace)
                    }
                }
                val err = when {
                    next.isBlank() || next == "." || next == ".." || next.contains('/') -> "Nama tidak valid"
                    else -> null
                }
                val targetKey = "${f.parentFile?.path.orEmpty()}/$next"
                seenTargets[targetKey] = (seenTargets[targetKey] ?: 0) + 1
                previews += MultiRenamePreviewItem(f, orig, next, err)
            }
            val sourcePaths = files.mapTo(HashSet()) { it.path }
            val finalPreviews = previews.map { p ->
                val targetFile = File(p.file.parentFile, p.newName)
                val targetKey = "${p.file.parentFile?.path.orEmpty()}/${p.newName}"
                val dupInBatch = (seenTargets[targetKey] ?: 0) > 1
                val existsOther = p.newName != p.oldName && targetFile.exists() && targetFile.path !in sourcePaths
                val err = when {
                    p.error != null -> p.error
                    dupInBatch -> "Nama duplikat di batch"
                    existsOther -> "Sudah ada di folder"
                    else -> null
                }
                p.copy(error = err)
            }
            return finalPreviews to null
        }
    }

    private class PaneData(
        val id: String,
        var title: String,
        val kind: PaneKind,
        var dir: File,
        var homeDir: File = dir,
        val closable: Boolean = false,
    ) {
        var zip: File? = null
        var prefix: String = ""
        var trashBrowseDir: File? = null
        var filter: String = ""
        var index: List<ZipNode>? = null
        var items: List<FileItem> = emptyList()
        var generation = 0
        var loading = false
        val sel = LinkedHashSet<String>()
        var anchor: String? = null
        var rangeWaiting = false
        var lastSwipedIndex: Int? = null
        var dragBaseSel: Set<String>? = null
        var dragStartIdx: Int = -1
        var isSearchTab: Boolean = (kind == PaneKind.SEARCH)
        var virtualSearchResults: List<FileItem>? = null
        var searchQueryText: String = ""
        var searchRootDir: File? = null
        var dragDeselectingSingle: Boolean = false
        var last = Loc(dir)
        val back = ArrayDeque<Loc>()
        val fwd = ArrayDeque<Loc>()
    }

    private val ctx: Context get() = getApplication<Application>()
    private val prefs = ctx.getSharedPreferences("set", 0)
    val archiveSettings = ArchiveSettings(ctx)
    val saf = SafBridge(ctx)

    private val panes = buildInitialPanes()
    private val cancelFlag = AtomicBoolean(false)
    private val searchCancelFlag = AtomicBoolean(false)
    private var searchJob: Job? = null
    private var propJob: Job? = null
    private var sizeAnalyzeJob: Job? = null

    private var activeIdx = prefs.getInt(KEY_ACTIVE_TAB, 0).coerceIn(0, panes.lastIndex)
    private var hidden = prefs.getBoolean("hidden", false)
    private var sort = prefs.getInt("sort", 0)
    private var fullScreen = false
    private var busyMinimized = false
    private var activeTaskQueueId: String? = null
    private var singlePaneIndex: Int? = null
    private var compareMode = false
    private var quickFilter = "ALL"
    private var globalFilter = ""
    private var pendingHighlight: HighlightTarget? = null

    private var densityConfig = UiDensityConfig(
        compactMode = prefs.getBoolean("ui_compact", false),
        superCompactMode = prefs.getBoolean("ui_super_compact", false),
        autoHideBars = prefs.getBoolean("ui_auto_hide_bars", true),
        rowTextSp = prefs.getFloat("ui_text_sp", 12.5f),
        rowPaddingDp = prefs.getInt("ui_row_pad", 7),
        showFolderCounts = prefs.getBoolean("ui_folder_counts", false),
    )

    private var featureSettings = run {
        val oldMenus = prefs.getBoolean(KEY_FEAT_COMPACT_MENUS_OLD, false)
        val oldBars = prefs.getBoolean(KEY_FEAT_COMPACT_BARS_OLD, false)
        val oldMaster = prefs.getBoolean(KEY_FEAT_COMPACT_MASTER, false)
        val drawer = prefs.getBoolean(KEY_FEAT_COMPACT_DRAWER, oldMaster)
        val menusPopups = prefs.getBoolean(KEY_FEAT_COMPACT_MENUS_POPUPS, oldMenus || oldMaster)
        val dialogsSheets = prefs.getBoolean(KEY_FEAT_COMPACT_DIALOGS_SHEETS, oldMenus || oldMaster)
        val topBarTabs = prefs.getBoolean(KEY_FEAT_COMPACT_TOP_BAR_TABS, oldBars || oldMaster)
        val bottomBatch = prefs.getBoolean(KEY_FEAT_COMPACT_BOTTOM_BATCH, oldBars || oldMaster)
        val settingsList = prefs.getBoolean(KEY_FEAT_COMPACT_SETTINGS_LIST, oldMaster)
        val master = drawer && menusPopups && dialogsSheets && topBarTabs && bottomBatch && settingsList
        FeatureSettings(
            showDirInfo = prefs.getBoolean(KEY_FEAT_DIR_INFO, true),
            saveSearchHistory = prefs.getBoolean(KEY_FEAT_SAVE_SEARCH_HIST, true),
            wildcardSearch = prefs.getBoolean(KEY_FEAT_WILDCARD, true),
            debugLoggingEnabled = prefs.getBoolean(KEY_FEAT_DEBUG_LOG, true),
            autoRgbHighlight = prefs.getBoolean(KEY_FEAT_AUTO_RGB, true),
            compactUiMaster = master,
            compactDrawer = drawer,
            compactMenusPopups = menusPopups,
            compactDialogsSheets = dialogsSheets,
            compactTopBarTabs = topBarTabs,
            compactBottomBatchTools = bottomBatch,
            compactSettingsList = settingsList,
        )
    }

    private val _ui = MutableStateFlow(
        OpsUi(
            panes = panes.mapIndexed { idx, p -> toUi(idx, p) },
            activePane = activeIdx,
            hidden = hidden,
            sort = sort,
            hasPermission = checkStoragePermission(),
            volumes = saf.listVolumes(),
            history = loadHistory(),
            bookmarks = bookmarks().toList(),
            bookmarkGroups = loadBookmarkGroups(),
            historySheetHeightDp = prefs.getInt(KEY_HISTORY_SHEET_HEIGHT, 380).coerceIn(220, 680),
            densityConfig = densityConfig,
            featureSettings = featureSettings,
            searchHistory = loadSearchHistory(),
            fullScreen = fullScreen,
            busyMinimized = busyMinimized,
            singlePaneIndex = singlePaneIndex,
            compareMode = compareMode,
            quickFilter = quickFilter,
            mrPatternHistory = loadMrHistory(MR_HIST_PATTERN),
            mrFindHistory = loadMrHistory(MR_HIST_FIND),
            mrReplaceHistory = loadMrHistory(MR_HIST_REPLACE),
        ),
    )
    val ui: StateFlow<OpsUi> = _ui.asStateFlow()

    var onOpenEditor: ((File) -> Unit)? = null
    var onOpenViewer: ((File) -> Unit)? = null
    var onOpenViewerMode: ((File, String) -> Unit)? = null
    var onOpenVideo: ((File) -> Unit)? = null
    var onLaunchIntent: ((Intent) -> Unit)? = null
    var onRequestSafTree: ((String, Intent) -> Unit)? = null
    var onRequestStoragePermission: (() -> Unit)? = null
    var onNotifyFailure: ((com.nexfm.dest.OpReport) -> Unit)? = null
    private var activeOpJob: Job? = null

    init {
        removeRecursive(File(ctx.cacheDir, "open"))
        refresh()
    }

    private fun defaultHomeDir(): File = Environment.getExternalStorageDirectory()

    private fun resolveHomeFile(path: String?): File {
        val def = defaultHomeDir()
        if (path.isNullOrBlank()) return def
        val saved = File(path)
        return if (saved.isDirectory) saved else def
    }

    private fun buildInitialPanes(): MutableList<PaneData> {
        val def = defaultHomeDir()
        val raw = prefs.getString(KEY_TABS_STATE, null)
        val out = mutableListOf<PaneData>()
        if (!raw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(raw)
                val seen = HashSet<String>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    if (!seen.add(id)) continue
                    val kind = runCatching { PaneKind.valueOf(obj.optString("kind", "FOLDER")) }
                        .getOrDefault(PaneKind.FOLDER)
                    val title = obj.optString("title").ifBlank {
                        when {
                            id == "left" -> "Kiri"
                            id == "right" -> "Kanan"
                            kind == PaneKind.TRASH -> "Sampah"
                            else -> "Tab ${out.size + 1}"
                        }
                    }
                    val closable = if (id == "left" || id == "right") false else obj.optBoolean("closable", true)
                    val homeFile = if (kind == PaneKind.TRASH) def else resolveHomeFile(obj.optString("home"))
                    out += PaneData(
                        id = id,
                        title = title,
                        kind = kind,
                        dir = homeFile,
                        homeDir = homeFile,
                        closable = closable,
                    )
                }
            }
        }
        val legacyHome = resolveHomeFile(prefs.getString("home", def.path))
        if (out.none { it.id == "left" }) {
            out.add(0, PaneData("left", "Kiri", PaneKind.FOLDER, legacyHome, homeDir = legacyHome, closable = false))
        }
        if (out.none { it.id == "right" }) {
            val insertAt = minOf(1, out.size)
            out.add(insertAt, PaneData("right", "Kanan", PaneKind.FOLDER, legacyHome, homeDir = legacyHome, closable = false))
        }
        if (raw.isNullOrBlank()) {
            saveTabsState(out, 0)
        }
        return out
    }

    private fun saveTabsState(list: List<PaneData> = panes, active: Int = activeIdx) {
        val arr = JSONArray()
        for (p in list) {
            if (p.kind == PaneKind.SEARCH || p.isSearchTab) continue
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("title", p.title)
                    put("kind", p.kind.name)
                    put("home", if (p.kind == PaneKind.TRASH) TRASH else p.homeDir.path)
                    put("closable", p.closable)
                },
            )
        }
        prefs.edit()
            .putString(KEY_TABS_STATE, arr.toString())
            .putInt(KEY_ACTIVE_TAB, active.coerceIn(0, (list.size - 1).coerceAtLeast(0)))
            .apply()
    }

    private fun tabDisplayName(p: PaneData): String = when {
        p.id == "left" -> "Panel KIRI"
        p.id == "right" -> "Panel KANAN"
        p.kind == PaneKind.TRASH -> "Tempat Sampah"
        else -> p.title
    }

    private fun nextTabTitle(): String {
        val used = panes.mapTo(HashSet()) { it.title }
        var n = panes.size + 1
        while ("Tab $n" in used) n++
        return "Tab $n"
    }

    fun checkStoragePermission(): Boolean = saf.hasAllFilesPermission()

    fun requestStoragePermission() {
        onRequestStoragePermission?.invoke()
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

    fun showStorageRecovery(
        operation: String,
        targetDir: File,
        detailMessage: String,
        thisPaneDir: File = panes.getOrNull(activeIdx)?.dir ?: targetDir,
        otherPaneDir: File = panes.getOrNull(oppositeIdx(activeIdx))?.dir ?: targetDir,
        onRetrySameDir: () -> Unit,
        onPickOtherDest: (File) -> Unit,
    ) {
        _ui.update {
            it.copy(
                modal = ActiveModal.StorageRecovery(
                    operation = operation,
                    targetDir = targetDir,
                    detailMessage = detailMessage,
                    thisPaneDir = thisPaneDir,
                    otherPaneDir = otherPaneDir,
                    onRetrySameDir = onRetrySameDir,
                    onPickOtherDest = onPickOtherDest,
                ),
            )
        }
    }

    fun clearToast() {
        _ui.update { it.copy(toast = null) }
    }

    fun toast(msg: String) {
        _ui.update { it.copy(toast = msg) }
    }

    fun dismissModal() {
        val cur = _ui.value.modal
        if (cur is ActiveModal.Properties) propJob?.cancel()
        if (cur is ActiveModal.FolderSizes) sizeAnalyzeJob?.cancel()
        _ui.update { it.copy(modal = ActiveModal.None) }
    }

    fun cancelBusy() {
        cancelFlag.set(true)
        activeOpJob?.cancel()
        sizeAnalyzeJob?.cancel()
    }

    fun cancelSearch() {
        searchCancelFlag.set(true)
        searchJob?.cancel()
        _ui.update { state ->
            val updatedModal = (state.modal as? ActiveModal.SearchResults)?.copy(scanning = false) ?: state.modal
            val updatedLast = state.lastSearch?.copy(scanning = false)
            state.copy(modal = updatedModal, lastSearch = updatedLast)
        }
    }

    fun cancelFolderSizes() {
        sizeAnalyzeJob?.cancel()
        _ui.update { state ->
            val updatedModal = (state.modal as? ActiveModal.FolderSizes)?.copy(calculating = false) ?: state.modal
            state.copy(modal = updatedModal)
        }
    }

    fun cancelProperties() {
        propJob?.cancel()
        _ui.update { state ->
            val updatedModal = (state.modal as? ActiveModal.Properties)?.copy(counting = false) ?: state.modal
            state.copy(modal = updatedModal)
        }
    }

    fun hasAnyRunningProcess(): Boolean {
        val st = _ui.value
        val modal = st.modal
        val modalRunning = (modal is ActiveModal.SearchResults && modal.scanning) ||
            (modal is ActiveModal.FolderSizes && modal.calculating) ||
            (modal is ActiveModal.Properties && modal.counting)
        return st.busy != null ||
            TaskQueueManager.activeCount > 0 ||
            modalRunning ||
            st.lastSearch?.scanning == true
    }

    fun cancelAllRunningTasks() {
        cancelBusy()
        cancelSearch()
        cancelFolderSizes()
        cancelProperties()
        TaskQueueManager.cancelAll()
    }

    fun minimizeBusy() {
        busyMinimized = true
        TaskQueueManager.isHiddenRunningOverlayVisible = true
        _ui.update { it.copy(busyMinimized = true) }
    }

    fun restoreBusy() {
        busyMinimized = false
        _ui.update { it.copy(busyMinimized = false) }
    }

    fun toggleSinglePane(paneIdx: Int) {
        singlePaneIndex = if (singlePaneIndex == paneIdx) null else paneIdx
        _ui.update { it.copy(singlePaneIndex = singlePaneIndex) }
    }

    fun toggleCompareMode() {
        compareMode = !compareMode
        _ui.update { it.copy(compareMode = compareMode) }
        toast(if (compareMode) "Compare & Sync aktif" else "Compare & Sync dimatikan")
    }

    fun setQuickFilter(filter: String) {
        quickFilter = filter
        _ui.update { it.copy(quickFilter = filter) }
    }

    fun selectPane(idx: Int) {
        if (panes.isEmpty()) return
        activeIdx = idx.coerceIn(0, panes.lastIndex)
        prefs.edit().putInt(KEY_ACTIVE_TAB, activeIdx).apply()
        emit()
    }

    fun stepActivePane(delta: Int) {
        if (panes.isEmpty()) return
        val next = (activeIdx + delta).coerceIn(0, panes.lastIndex)
        if (next != activeIdx) {
            selectPane(next)
        }
    }

    fun oppositeIdx(paneIdx: Int = activeIdx): Int {
        if (panes.size <= 1) return 0
        val leftNeighbor = paneIdx - 1
        if (leftNeighbor >= 0 && panes[leftNeighbor].kind == PaneKind.FOLDER) return leftNeighbor
        val rightNeighbor = paneIdx + 1
        if (rightNeighbor < panes.size && panes[rightNeighbor].kind == PaneKind.FOLDER) return rightNeighbor
        return panes.indices.firstOrNull { it != paneIdx && panes[it].kind == PaneKind.FOLDER }
            ?: if (paneIdx == 0) 1 else 0
    }

    fun addNewTab(kind: PaneKind = PaneKind.FOLDER, startDir: File? = null) {
        if (kind == PaneKind.TRASH) {
            openTrash()
            return
        }
        val active = panes.getOrNull(activeIdx)
        val baseDir = startDir ?: active?.takeIf { it.kind == PaneKind.FOLDER }?.dir ?: defaultHomeDir()
        val newPane = PaneData(
            id = "tab_${System.currentTimeMillis()}",
            title = nextTabTitle(),
            kind = PaneKind.FOLDER,
            dir = baseDir,
            homeDir = baseDir,
            closable = true,
        )
        panes.add(newPane)
        activeIdx = panes.lastIndex
        saveTabsState()
        emit()
        load(activeIdx)
    }

    fun closeTab(idx: Int) {
        if (idx !in panes.indices || !panes[idx].closable || panes.size <= 2) return
        panes.removeAt(idx)
        activeIdx = when {
            activeIdx > idx -> activeIdx - 1
            activeIdx >= panes.size -> panes.lastIndex
            else -> activeIdx
        }.coerceIn(0, panes.lastIndex)
        saveTabsState()
        emit()
    }

    fun refreshActivePane(idx: Int = activeIdx) {
        if (idx in panes.indices) load(idx)
        refreshVolumes()
    }

    fun refresh() {
        for (i in panes.indices) load(i)
        refreshVolumes()
    }

    // ---------- Density / MT Compact & Custom Font Customization ----------
    fun setCompactPreset(compact: Boolean) {
        densityConfig = if (compact) {
            densityConfig.copy(compactMode = true, rowTextSp = 11f, rowPaddingDp = 3)
        } else {
            densityConfig.copy(compactMode = false, superCompactMode = false, rowTextSp = 12.5f, rowPaddingDp = 7)
        }
        saveDensity()
    }

    fun setSuperCompact(enabled: Boolean) {
        densityConfig = if (enabled) {
            densityConfig.copy(superCompactMode = true, compactMode = true)
        } else {
            densityConfig.copy(superCompactMode = false)
        }
        saveDensity()
    }

    fun toggleSuperCompact() {
        setSuperCompact(!densityConfig.superCompactMode)
        toast(if (densityConfig.superCompactMode) "Mode Super Compact aktif" else "Mode Super Compact nonaktif")
    }

    fun setAutoHideBars(enabled: Boolean) {
        densityConfig = densityConfig.copy(autoHideBars = enabled)
        saveDensity()
        try {
            ctx.getSharedPreferences("nexora_theme_v2", Context.MODE_PRIVATE)
                .edit().putBoolean("autohide_bars", enabled).apply()
        } catch (_: Throwable) {}
    }

    fun setFullScreen(enabled: Boolean) {
        if (fullScreen == enabled) return
        fullScreen = enabled
        emit()
    }

    fun toggleFullScreen() {
        fullScreen = !fullScreen
        dismissModal()
        emit()
    }

    fun setRowTextSp(sp: Float) {
        densityConfig = densityConfig.copy(rowTextSp = sp.coerceIn(8.5f, 22f))
        saveDensity()
    }

    fun setRowPaddingDp(dp: Int) {
        densityConfig = densityConfig.copy(rowPaddingDp = dp.coerceIn(1, 14))
        saveDensity()
    }

    fun setShowFolderCounts(enabled: Boolean) {
        densityConfig = densityConfig.copy(showFolderCounts = enabled)
        saveDensity()
        refresh()
    }

    fun openFontSettings() {
        _ui.update { it.copy(modal = ActiveModal.FontSettings) }
    }

    fun openUniversalReader(file: File, initialTab: Int = 0) {
        _ui.update { it.copy(modal = ActiveModal.UniversalReader(file, initialTab)) }
    }

    private fun saveDensity() {
        prefs.edit()
            .putBoolean("ui_compact", densityConfig.compactMode)
            .putBoolean("ui_super_compact", densityConfig.superCompactMode)
            .putBoolean("ui_auto_hide_bars", densityConfig.autoHideBars)
            .putFloat("ui_text_sp", densityConfig.rowTextSp)
            .putInt("ui_row_pad", densityConfig.rowPaddingDp)
            .putBoolean("ui_folder_counts", densityConfig.showFolderCounts)
            .apply()
        _ui.update { it.copy(densityConfig = densityConfig) }
    }

    private fun saveFeatureSettings() {
        AppLog.setEnabled(featureSettings.debugLoggingEnabled)
        prefs.edit()
            .putBoolean(KEY_FEAT_DIR_INFO, featureSettings.showDirInfo)
            .putBoolean(KEY_FEAT_SAVE_SEARCH_HIST, featureSettings.saveSearchHistory)
            .putBoolean(KEY_FEAT_WILDCARD, featureSettings.wildcardSearch)
            .putBoolean(KEY_FEAT_DEBUG_LOG, featureSettings.debugLoggingEnabled)
            .putBoolean(KEY_FEAT_AUTO_RGB, featureSettings.autoRgbHighlight)
            .putBoolean(KEY_FEAT_COMPACT_MASTER, featureSettings.compactUiMaster)
            .putBoolean(KEY_FEAT_COMPACT_DRAWER, featureSettings.compactDrawer)
            .putBoolean(KEY_FEAT_COMPACT_MENUS_POPUPS, featureSettings.compactMenusPopups)
            .putBoolean(KEY_FEAT_COMPACT_DIALOGS_SHEETS, featureSettings.compactDialogsSheets)
            .putBoolean(KEY_FEAT_COMPACT_TOP_BAR_TABS, featureSettings.compactTopBarTabs)
            .putBoolean(KEY_FEAT_COMPACT_BOTTOM_BATCH, featureSettings.compactBottomBatchTools)
            .putBoolean(KEY_FEAT_COMPACT_SETTINGS_LIST, featureSettings.compactSettingsList)
            .apply()
        _ui.update { it.copy(featureSettings = featureSettings) }
    }

    fun openFeatureSettings() {
        _ui.update { it.copy(modal = ActiveModal.FeatureSettingsModal) }
    }

    fun openAbout() {
        _ui.update { it.copy(modal = ActiveModal.About) }
    }

    fun openIconSwitcher() {
        _ui.update { it.copy(modal = ActiveModal.IconSwitcher) }
    }

    fun openAxmlViewer(file: File) {
        _ui.update { it.copy(modal = ActiveModal.AxmlViewer(file)) }
    }

    fun openVideoStabilizer(file: File) {
        _ui.update { it.copy(modal = ActiveModal.VideoStabilizer(file)) }
    }

    fun activeDir(): File = panes.getOrNull(activeIdx)?.dir ?: defaultHomeDir()

    private fun selectedFileInPane(paneIdx: Int): File? {
        val p = panes.getOrNull(paneIdx) ?: return null
        val key = p.sel.firstOrNull() ?: return null
        return p.items.firstOrNull { it.key == key && !it.dir }?.file
    }

    fun openApkSuite(file: File, initialTab: Int = 0) {
        _ui.update { it.copy(modal = ActiveModal.ApkSuite(file, initialTab)) }
    }

    fun openDexExplorer(file: File) {
        _ui.update { it.copy(modal = ActiveModal.DexExplorer(file)) }
    }

    fun openArscEditor(file: File) {
        _ui.update { it.copy(modal = ActiveModal.ArscEditor(file)) }
    }

    fun openDiffViewer(leftFile: File, rightFile: File? = null) {
        val right = rightFile ?: selectedFileInPane(oppositeIdx(activeIdx))
        _ui.update { it.copy(modal = ActiveModal.DiffViewer(leftFile, right)) }
    }

    fun openDiffFromSelection() {
        val left = selectedFileInPane(activeIdx)
            ?: panes.getOrNull(activeIdx)?.items?.firstOrNull { !it.dir && it.file?.isFile == true }?.file
        if (left == null) {
            toast("Pilih file di panel aktif terlebih dahulu untuk dibandingkan")
            return
        }
        val right = selectedFileInPane(oppositeIdx(activeIdx))
        _ui.update { it.copy(modal = ActiveModal.DiffViewer(left, right)) }
    }

    fun openNetworkClient() {
        _ui.update { it.copy(modal = ActiveModal.NetworkClient) }
    }

    fun openHttpServer() {
        _ui.update { it.copy(modal = ActiveModal.HttpServer) }
    }

    fun openCommandShell(scriptFile: File? = null) {
        _ui.update { it.copy(modal = ActiveModal.CommandShell(scriptFile)) }
    }

    fun openSqliteViewer(file: File) {
        _ui.update { it.copy(modal = ActiveModal.SqliteViewer(file)) }
    }

    fun openSqliteFromSelection() {
        val sel = selectedFileInPane(activeIdx)
            ?: panes.getOrNull(activeIdx)?.items?.firstOrNull { f ->
                val ext = f.file?.extension?.lowercase().orEmpty()
                !f.dir && ext in setOf("db", "sqlite", "sqlite3")
            }?.file
        if (sel == null) {
            toast("Pilih berkas .db / .sqlite di panel aktif terlebih dahulu")
            return
        }
        openSqliteViewer(sel)
    }

    fun openShizukuBrowser() {
        _ui.update { it.copy(modal = ActiveModal.ShizukuBrowser) }
    }

    fun openFontStudio(file: File) {
        onOpenViewerMode?.invoke(file, "font_viewer") ?: onOpenViewer?.invoke(file)
    }

    fun openSvgStudio(file: File) {
        onOpenViewerMode?.invoke(file, "svg_tools") ?: onOpenViewer?.invoke(file)
    }

    fun openNinePatchEditor(file: File) {
        onOpenViewerMode?.invoke(file, "nine_patch") ?: onOpenViewer?.invoke(file)
    }

    fun openEpubReader(file: File) {
        onOpenViewerMode?.invoke(file, "epub_reader") ?: onOpenViewer?.invoke(file)
    }

    fun openComicReader(file: File) {
        onOpenViewerMode?.invoke(file, "comic_reader") ?: onOpenViewer?.invoke(file)
    }

    fun openLottiePlayer(file: File) {
        onOpenViewerMode?.invoke(file, "lottie_player") ?: onOpenViewer?.invoke(file)
    }

    fun openInstalledApps() {
        _ui.update { it.copy(modal = ActiveModal.InstalledApps) }
    }

    fun openOtaPayload(file: File) {
        _ui.update { it.copy(modal = ActiveModal.OtaPayload(file)) }
    }

    fun openLanTransfer() {
        _ui.update { it.copy(modal = ActiveModal.LanTransfer) }
    }

    fun openDebugPanel() {
        if (!featureSettings.debugLoggingEnabled) {
            toast("Aktifkan Debug Panel terlebih dahulu di Pengaturan")
            return
        }
        dismissModal()
        runCatching { DebugActivity.open(ctx) }.onFailure {
            AppLog.e("Debug", "Gagal membuka DebugActivity", it)
            showErrorDialog("Gagal membuka Debug Panel", it.message ?: "Error tidak diketahui")
        }
    }

    fun showErrorDialog(title: String, message: String) {
        AppLog.e("ErrorDialog", "$title: $message", null)
        _ui.update { it.copy(modal = ActiveModal.ErrorDialog(title, message)) }
    }

    fun setShowDirInfo(enabled: Boolean) {
        featureSettings = featureSettings.copy(showDirInfo = enabled)
        saveFeatureSettings()
    }

    fun setSaveSearchHistory(enabled: Boolean) {
        featureSettings = featureSettings.copy(saveSearchHistory = enabled)
        saveFeatureSettings()
    }

    fun setWildcardSearch(enabled: Boolean) {
        featureSettings = featureSettings.copy(wildcardSearch = enabled)
        saveFeatureSettings()
    }

    fun setDebugLoggingEnabled(enabled: Boolean) {
        featureSettings = featureSettings.copy(debugLoggingEnabled = enabled)
        saveFeatureSettings()
        if (enabled) AppLog.i("Settings", "Debug panel & file logging diaktifkan")
    }

    fun setAutoRgbHighlight(enabled: Boolean) {
        featureSettings = featureSettings.copy(autoRgbHighlight = enabled)
        saveFeatureSettings()
    }

    private fun updateCompact(transform: (FeatureSettings) -> FeatureSettings) {
        val next = transform(featureSettings)
        val master = next.compactDrawer &&
            next.compactMenusPopups &&
            next.compactDialogsSheets &&
            next.compactTopBarTabs &&
            next.compactBottomBatchTools &&
            next.compactSettingsList
        featureSettings = next.copy(compactUiMaster = master)
        saveFeatureSettings()
    }

    fun setCompactUiMaster(enabled: Boolean) {
        featureSettings = featureSettings.copy(
            compactUiMaster = enabled,
            compactDrawer = enabled,
            compactMenusPopups = enabled,
            compactDialogsSheets = enabled,
            compactTopBarTabs = enabled,
            compactBottomBatchTools = enabled,
            compactSettingsList = enabled,
        )
        saveFeatureSettings()
    }

    fun setCompactDrawer(enabled: Boolean) = updateCompact { it.copy(compactDrawer = enabled) }
    fun setCompactMenusPopups(enabled: Boolean) = updateCompact { it.copy(compactMenusPopups = enabled) }
    fun setCompactDialogsSheets(enabled: Boolean) = updateCompact { it.copy(compactDialogsSheets = enabled) }
    fun setCompactTopBarTabs(enabled: Boolean) = updateCompact { it.copy(compactTopBarTabs = enabled) }
    fun setCompactBottomBatchTools(enabled: Boolean) = updateCompact { it.copy(compactBottomBatchTools = enabled) }
    fun setCompactSettingsList(enabled: Boolean) = updateCompact { it.copy(compactSettingsList = enabled) }

    fun loadSearchHistory(): List<String> {
        val raw = prefs.getString(KEY_SEARCH_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i).trim()
                    if (s.isNotEmpty()) add(s)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun recordSearchQueryHistory(query: String) {
        if (!featureSettings.saveSearchHistory) return
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val list = loadSearchHistory().toMutableList()
        list.removeAll { it.equals(trimmed, ignoreCase = true) }
        list.add(0, trimmed)
        val capped = list.take(20)
        val arr = JSONArray()
        capped.forEach { arr.put(it) }
        prefs.edit().putString(KEY_SEARCH_HISTORY, arr.toString()).apply()
        _ui.update { it.copy(searchHistory = capped) }
    }

    fun removeSearchHistoryItem(query: String) {
        val list = loadSearchHistory().toMutableList()
        if (list.removeAll { it == query }) {
            val arr = JSONArray()
            list.forEach { arr.put(it) }
            prefs.edit().putString(KEY_SEARCH_HISTORY, arr.toString()).apply()
            _ui.update { it.copy(searchHistory = list) }
        }
    }

    private fun toUi(idx: Int, p: PaneData): PaneUi {
        val folders = p.items.count { it.dir }
        val (used, total, free) = saf.statsFor(p.dir)
        val displayDir = p.trashBrowseDir ?: p.dir
        return PaneUi(
            id = p.id,
            index = idx,
            title = p.title,
            kind = p.kind,
            closable = p.closable,
            dir = displayDir,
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
            usedExactText = Formatter.formatFileSize(ctx, used),
            totalExactText = Formatter.formatFileSize(ctx, total),
            canBack = p.back.isNotEmpty() || p.trashBrowseDir != null || p.virtualSearchResults != null,
            canFwd = p.fwd.isNotEmpty(),
            loading = p.loading,
            homePath = if (p.kind == PaneKind.TRASH) TRASH else p.homeDir.path,
            isSearchTab = p.isSearchTab,
            searchResults = p.virtualSearchResults.orEmpty(),
            searchQuery = p.searchQueryText,
            searchRoot = p.searchRootDir,
            isExpandedSearch = !p.isSearchTab && p.virtualSearchResults != null,
        )
    }

    private fun emit() {
        _ui.update {
            it.copy(
                panes = panes.mapIndexed { idx, p -> toUi(idx, p) },
                activePane = activeIdx.coerceIn(0, panes.lastIndex),
                hidden = hidden,
                sort = sort,
                globalFilter = globalFilter,
                hasPermission = checkStoragePermission(),
                bookmarks = bookmarks().toList(),
                bookmarkGroups = loadBookmarkGroups(),
                historySheetHeightDp = prefs.getInt(KEY_HISTORY_SHEET_HEIGHT, 380).coerceIn(220, 680),
                densityConfig = densityConfig,
                featureSettings = featureSettings,
                searchHistory = loadSearchHistory(),
                fullScreen = fullScreen,
                mrPatternHistory = loadMrHistory(MR_HIST_PATTERN),
                mrFindHistory = loadMrHistory(MR_HIST_FIND),
                mrReplaceHistory = loadMrHistory(MR_HIST_REPLACE),
            )
        }
    }

    private fun load(idx: Int) {
        if (idx !in panes.indices) return
        val p = panes[idx]
        if (p.virtualSearchResults != null) {
            val baseList = p.virtualSearchResults.orEmpty()
                .filter { it.entry.isNotEmpty() || (it.file?.exists() != false) }
            p.virtualSearchResults = baseList
            p.items = baseList
            p.loading = false
            val keys = baseList.mapTo(HashSet()) { it.key }
            p.sel.retainAll(keys)
            emit()
            return
        }
        val gen = ++p.generation
        val kind = p.kind
        val dir = p.dir
        val trashSub = p.trashBrowseDir
        val zip = p.zip
        val prefix = p.prefix
        val filter = p.filter.lowercase()
        val cached = p.index
        val showHidden = hidden
        val curFilter = globalFilter
        val curSort = sort
        val showCounts = densityConfig.showFolderCounts

        p.loading = true
        emit()

        viewModelScope.launch(Dispatchers.IO) {
            val out = mutableListOf<FileItem>()
            var index = cached
            var err: String? = null
            try {
                if (kind == PaneKind.TRASH) {
                    if (trashSub != null) {
                        out.addAll(FastEngine.listDirectoryFast(trashSub, showHidden = true, includeChildCount = showCounts, saf = saf))
                    } else {
                        for (v in volumes()) {
                            val slots = File(v, TRASH).listFiles() ?: continue
                            for (slot in slots) {
                                val d = File(slot, "d").listFiles()
                                if (d.isNullOrEmpty()) continue
                                val data = d[0]
                                val origin = runCatching {
                                    BufferedReader(InputStreamReader(FileInputStream(File(slot, "asal")), Charsets.UTF_8)).use { it.readLine() }
                                }.getOrNull() ?: continue
                                val isDir = data.isDirectory
                                val size = if (isDir) 0L else data.length()
                                val count = if (isDir && showCounts) data.list()?.size ?: -1 else -1
                                out += FileItem(
                                    name = data.name,
                                    entry = slot.path,
                                    file = data,
                                    dir = isDir,
                                    size = size,
                                    time = data.lastModified(),
                                    childCount = count,
                                    trashSlot = slot,
                                    trashOrigin = origin,
                                )
                            }
                        }
                    }
                } else if (zip == null) {
                    out.addAll(FastEngine.listDirectoryFast(dir, showHidden, showCounts, saf))
                } else {
                    // Lazy Open: baca header/index arsip tanpa mengekstrak seluruh isi atau menggabung split volume ke cache
                    if (index == null) {
                        val useLegacyZip = isZip(zip.name) && !ArchiveEngine.isRawSplitPart(zip.name)
                        if (useLegacyZip) {
                            val list = ArrayList<ZipNode>()
                            try {
                                ZipFile(zip).use { z ->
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
                                }
                                index = list
                            } catch (legacyErr: Exception) {
                                if (archiveSettings.enabled) {
                                    val pw = SessionPasswords.get(zip)
                                    try {
                                        index = ArchiveEngine.listEntries(zip, pw).map { ae ->
                                            ZipNode(ae.path, ae.size, -1L, 0L, ae.isDir, 0)
                                        }
                                    } finally {
                                        pw?.fill('\u0000')
                                    }
                                } else {
                                    throw legacyErr
                                }
                            }
                        } else {
                            val pw = SessionPasswords.get(zip)
                            try {
                                index = ArchiveEngine.listEntries(zip, pw).map { ae ->
                                    ZipNode(ae.path, ae.size, -1L, 0L, ae.isDir, 0)
                                }
                            } finally {
                                pw?.fill('\u0000')
                            }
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
                if (idx !in panes.indices || gen != p.generation) return@withContext
                p.loading = false
                p.index = index
                p.items = out
                val keys = out.mapTo(HashSet()) { it.key }
                p.sel.retainAll(keys)
                if (p.sel.isEmpty()) {
                    p.lastSwipedIndex = null
                } else if (p.lastSwipedIndex != null && p.lastSwipedIndex !in out.indices) {
                    p.lastSwipedIndex = null
                }
                if (p.anchor !in keys) {
                    p.anchor = null
                    p.rangeWaiting = false
                }
                val hl = pendingHighlight
                if (hl != null && hl.paneIdx == idx) {
                    pendingHighlight = null
                    _ui.update { it.copy(highlightTarget = hl) }
                }
                if (err != null && zip != null && ArchiveEngine.isPasswordRequiredError(Exception(err))) {
                    _ui.update { st ->
                        st.copy(modal = ActiveModal.ArchivePasswordPrompt(idx, zip, err))
                    }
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
        p.virtualSearchResults = null
        if (p.kind != PaneKind.TRASH && p.kind != PaneKind.SEARCH) {
            val cur = Loc(p.dir, p.zip, p.prefix)
            if (p.last != cur) {
                p.back.push(p.last)
                p.fwd.clear()
                p.last = cur
            }
            if (record) {
                if (p.zip != null && p.prefix.isEmpty()) {
                    recordHistory(HistoryEntry(HistoryKind.ARCHIVE, p.zip!!.name, p.zip!!.path))
                } else if (p.zip == null) {
                    recordHistory(HistoryEntry(HistoryKind.FOLDER, p.dir.name.ifEmpty { "/" }, p.dir.path))
                }
            }
        }
        p.filter = ""
        p.sel.clear()
        p.anchor = null
        p.rangeWaiting = false
        p.lastSwipedIndex = null
        activeIdx = idx
        emit()
        load(idx)
    }

    fun clearSelection(idx: Int = activeIdx) {
        if (idx !in panes.indices) return
        val p = panes[idx]
        p.sel.clear()
        p.anchor = null
        p.rangeWaiting = false
        p.lastSwipedIndex = null
        emit()
    }

    fun beginDragSelect(idx: Int, startIdx: Int) {
        if (idx !in panes.indices) return
        val p = panes[idx]
        if (startIdx !in p.items.indices) return
        activeIdx = idx
        val startKey = p.items[startIdx].key
        val waitingFrom = p.items.indexOfFirst { it.key == p.anchor }
        if (p.rangeWaiting && waitingFrom >= 0) {
            val lo = minOf(waitingFrom, startIdx)
            val hi = maxOf(waitingFrom, startIdx)
            for (i in lo..hi) p.sel.add(p.items[i].key)
            p.anchor = p.items[startIdx].key
            p.lastSwipedIndex = startIdx
            p.rangeWaiting = false
            p.dragBaseSel = p.sel.toSet()
            p.dragStartIdx = startIdx
            p.dragDeselectingSingle = false
            emit()
            return
        }

        // Range selection lintas-scroll ala MT Manager:
        // jika lastSwipedIndex sudah ada dan valid, pilih semua item dari min..max tanpa menghapus seleksi lama
        val prevSwiped = p.lastSwipedIndex?.takeIf { it in p.items.indices }
        p.rangeWaiting = false
        if (prevSwiped != null && prevSwiped != startIdx) {
            val lo = minOf(prevSwiped, startIdx)
            val hi = maxOf(prevSwiped, startIdx)
            for (i in lo..hi) {
                p.sel.add(p.items[i].key)
            }
            p.lastSwipedIndex = startIdx
            p.anchor = startKey
            p.dragDeselectingSingle = false
            p.dragBaseSel = p.sel.toSet()
            p.dragStartIdx = startIdx
            emit()
            return
        }

        p.dragDeselectingSingle = startKey in p.sel
        p.dragBaseSel = p.sel.toSet()
        p.dragStartIdx = startIdx
        if (p.dragDeselectingSingle) {
            p.sel.remove(startKey)
            p.anchor = null
            if (p.sel.isEmpty()) p.lastSwipedIndex = null
        } else {
            p.sel.add(startKey)
            p.anchor = startKey
            p.lastSwipedIndex = startIdx
        }
        emit()
    }

    fun updateDragSelect(idx: Int, endIdx: Int) {
        if (idx !in panes.indices) return
        val p = panes[idx]
        val base = p.dragBaseSel ?: return
        val startIdx = p.dragStartIdx
        if (startIdx !in p.items.indices || endIdx !in p.items.indices) return
        if (endIdx != startIdx) {
            p.dragDeselectingSingle = false
        }
        val lo = minOf(startIdx, endIdx)
        val hi = maxOf(startIdx, endIdx)
        p.sel.clear()
        if (p.dragDeselectingSingle && lo == hi) {
            p.sel.addAll(base - p.items[startIdx].key)
            p.anchor = null
            if (p.sel.isEmpty()) p.lastSwipedIndex = null
        } else {
            p.sel.addAll(base)
            for (i in lo..hi) {
                p.sel.add(p.items[i].key)
            }
            p.anchor = p.items[endIdx].key
            p.lastSwipedIndex = endIdx
        }
        emit()
    }

    fun endDragSelect(idx: Int) {
        if (idx !in panes.indices) return
        val p = panes[idx]
        p.dragBaseSel = null
        p.dragStartIdx = -1
        p.dragDeselectingSingle = false
        if (p.sel.isEmpty()) p.lastSwipedIndex = null
    }

    fun swipeSelect(idx: Int, pos: Int) {
        if (idx !in panes.indices) return
        val p = panes[idx]
        if (pos < 0 || pos >= p.items.size) return
        activeIdx = idx
        val k = p.items[pos].key
        val from = p.items.indexOfFirst { it.key == p.anchor }
        val prevSwiped = p.lastSwipedIndex?.takeIf { it in p.items.indices }
        when {
            from >= 0 && from != pos && p.rangeWaiting -> {
                for (i in minOf(from, pos)..maxOf(from, pos)) p.sel.add(p.items[i].key)
                p.anchor = k
                p.lastSwipedIndex = pos
                p.rangeWaiting = false
            }
            prevSwiped != null && prevSwiped != pos -> {
                for (i in minOf(prevSwiped, pos)..maxOf(prevSwiped, pos)) p.sel.add(p.items[i].key)
                p.anchor = k
                p.lastSwipedIndex = pos
                p.rangeWaiting = false
            }
            !p.sel.remove(k) -> {
                p.sel.add(k)
                p.anchor = k
                p.lastSwipedIndex = pos
                p.rangeWaiting = false
            }
            else -> {
                p.anchor = null
                p.rangeWaiting = false
                if (p.sel.isEmpty()) p.lastSwipedIndex = null
            }
        }
        emit()
    }

    fun invertSelection(idx: Int = activeIdx) {
        if (idx !in panes.indices) return
        val p = panes[idx]
        activeIdx = idx
        val next = LinkedHashSet<String>()
        for (it in p.items) {
            if (it.key !in p.sel) next.add(it.key)
        }
        p.sel.clear()
        p.sel.addAll(next)
        p.anchor = null
        p.rangeWaiting = false
        if (p.sel.isEmpty()) p.lastSwipedIndex = null
        emit()
    }

    fun rangeSelect(idx: Int = activeIdx) {
        if (idx !in panes.indices) return
        val p = panes[idx]
        if (p.items.isEmpty()) return
        activeIdx = idx
        val indices = p.items.mapIndexedNotNull { i, item -> if (item.key in p.sel) i else null }
        when {
            indices.size >= 2 -> {
                val from = indices.first()
                val to = indices.last()
                for (i in from..to) p.sel.add(p.items[i].key)
                p.anchor = null
                p.rangeWaiting = false
                emit()
            }
            indices.size == 1 -> {
                p.anchor = p.items[indices[0]].key
                p.rangeWaiting = true
                toast("Ketuk item akhir untuk memilih rentang")
                emit()
            }
            else -> {
                toast("Pilih minimal 1 item terlebih dahulu")
            }
        }
    }

    fun onItemTap(idx: Int, item: FileItem) {
        activeIdx = idx
        val p = panes[idx]
        if (p.sel.isNotEmpty()) {
            val k = item.key
            val from = p.items.indexOfFirst { it.key == p.anchor }
            val to = p.items.indexOfFirst { it.key == k }
            if (p.rangeWaiting && from >= 0 && to >= 0) {
                for (i in minOf(from, to)..maxOf(from, to)) p.sel.add(p.items[i].key)
                p.anchor = null
                p.rangeWaiting = false
                emit()
                return
            }
            if (k in p.sel) {
                p.sel.remove(k)
                if (p.anchor == k) p.anchor = null
                p.rangeWaiting = false
                if (p.sel.isEmpty()) p.lastSwipedIndex = null
                emit()
            } else {
                p.sel.add(k)
                p.anchor = k
                p.rangeWaiting = false
                emit()
            }
            return
        }
        openItem(idx, item)
    }

    fun onItemLongPress(idx: Int, item: FileItem) {
        activeIdx = idx
        val p = panes[idx]
        p.rangeWaiting = false
        val list = if (item.key in p.sel) p.items.filter { it.key in p.sel } else listOf(item)
        _ui.update { it.copy(modal = ActiveModal.ActionSheet(idx, list)) }
    }

    fun handleBack(): Boolean {
        val p = panes[activeIdx]
        if (_ui.value.modal !is ActiveModal.None) {
            dismissModal()
            return true
        }
        if (fullScreen) {
            setFullScreen(false)
            return true
        }
        if (p.sel.isNotEmpty()) {
            clearSelection(activeIdx)
            return true
        }
        if (p.isSearchTab) {
            if (p.closable && panes.size > 2) {
                closeTab(activeIdx)
                return true
            }
            return false
        }
        if (p.virtualSearchResults != null) {
            up(activeIdx)
            return true
        }
        if (p.kind == PaneKind.TRASH) {
            if (p.trashBrowseDir != null) {
                up(activeIdx)
                return true
            }
            if (p.closable && panes.size > 2) {
                closeTab(activeIdx)
                return true
            }
            return false
        }
        if (p.zip == null && p.dir == Environment.getExternalStorageDirectory()) {
            return false
        }
        up()
        return true
    }

    fun history(forward: Boolean) {
        val p = panes[activeIdx]
        if (p.isSearchTab) {
            if (!forward && p.closable && panes.size > 2) closeTab(activeIdx)
            return
        }
        if (p.virtualSearchResults != null && !forward) {
            up(activeIdx)
            return
        }
        if (p.kind == PaneKind.TRASH) {
            if (!forward && p.trashBrowseDir != null) up(activeIdx)
            return
        }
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
        p.rangeWaiting = false
        p.lastSwipedIndex = null
        emit()
        load(activeIdx)
    }

    fun up(idx: Int = activeIdx) {
        if (idx !in panes.indices) return
        val p = panes[idx]
        if (p.isSearchTab) {
            if (p.closable && panes.size > 2) closeTab(idx)
            return
        }
        if (p.virtualSearchResults != null) {
            p.virtualSearchResults = null
            p.searchQueryText = ""
            p.searchRootDir = null
            p.sel.clear()
            p.anchor = null
            p.rangeWaiting = false
            p.lastSwipedIndex = null
            emit()
            load(idx)
            return
        }
        if (p.kind == PaneKind.TRASH) {
            val sub = p.trashBrowseDir ?: return
            val parent = sub.parentFile
            p.trashBrowseDir = if (parent != null && parent.name != "d" && !(parent.path + "/").endsWith("/$TRASH")) parent else null
            p.sel.clear()
            p.anchor = null
            p.rangeWaiting = false
            p.lastSwipedIndex = null
            emit()
            load(idx)
            return
        }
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
        if (idx !in panes.indices) return
        val p = panes[idx]
        activeIdx = idx
        p.rangeWaiting = false
        if (p.sel.size == p.items.size && p.items.isNotEmpty()) {
            p.sel.clear()
            p.anchor = null
            p.lastSwipedIndex = null
        } else {
            p.sel.clear()
            p.items.forEach { p.sel.add(it.key) }
            p.anchor = null
        }
        emit()
    }

    fun openActionSheetForPane(idx: Int = activeIdx) {
        if (idx !in panes.indices) return
        val p = panes[idx]
        val list = p.items.filter { it.key in p.sel }
        if (list.isEmpty()) return
        activeIdx = idx
        _ui.update { it.copy(modal = ActiveModal.ActionSheet(idx, list)) }
    }

    fun selectAllForSheet(idx: Int = activeIdx) {
        if (idx !in panes.indices) return
        val p = panes[idx]
        if (p.items.isEmpty()) return
        activeIdx = idx
        p.sel.clear()
        p.items.forEach { p.sel.add(it.key) }
        p.anchor = null
        p.rangeWaiting = false
        emit()
        _ui.update { it.copy(modal = ActiveModal.ActionSheet(idx, p.items.toList())) }
    }

    fun quickTransferSelected(idx: Int = activeIdx, move: Boolean) {
        val p = panes[idx]
        val list = p.items.filter { it.key in p.sel }
        if (list.isEmpty()) return
        if (p.kind == PaneKind.TRASH) {
            if (move) moveOutOfTrash(idx, list)
            else {
                val files = list.mapNotNull { it.file }
                if (files.isNotEmpty()) copyOrMove(idx, files, false)
            }
            return
        }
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
        if (p.kind == PaneKind.TRASH) {
            val list = p.items.filter { it.key in p.sel }
            if (list.isNotEmpty()) promptDeleteTrash(idx, list)
            return
        }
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
        val dstIdx = oppositeIdx(srcIdx)
        if (srcIdx == dstIdx) return
        val src = panes[srcIdx]
        val dst = panes[dstIdx]
        if (src.kind == PaneKind.TRASH) {
            toast("Beralih ke folder dulu untuk menyamakan panel")
            return
        }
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
        if (p.kind == PaneKind.TRASH) {
            val file = it.file ?: return
            when {
                it.dir -> {
                    p.trashBrowseDir = file
                    p.sel.clear()
                    p.anchor = null
                    p.rangeWaiting = false
                    p.lastSwipedIndex = null
                    emit()
                    load(idx)
                }
                else -> openFile(file)
            }
            return
        }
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
                it.name.lowercase().endsWith(".epub") ||
                    it.name.lowercase().endsWith(".cbz") ||
                    it.name.lowercase().endsWith(".cbr") -> openFile(file)
                isZip(it.name) || (archiveSettings.enabled && ArchiveEngine.isSupportedArchive(it.name)) -> browseZip(idx, file)
                else -> openFile(file)
            }
        } else if (it.dir) {
            p.prefix = it.entry
            go(idx, record = false)
        } else {
            // Klik satu kali pada file di dalam arsip: ekstrak hanya file tersebut secara lazy (atau pratinjau cepat)
            val zip = p.zip ?: return
            val lower = it.name.lowercase()
            if (archiveSettings.enabled && (lower.matches(IMG_EXT) || (lower.matches(CODE_EXT) && !lower.endsWith(".xml") && !lower.endsWith(".axml")))) {
                previewArchiveEntry(idx, it)
                return
            }
            val out = File(ctx.cacheDir, "open/${System.currentTimeMillis()}/${it.name}")
            runJob("Membuka ${it.name}") {
                out.parentFile?.mkdirs()
                val pw = SessionPasswords.get(zip)
                try {
                    if (isZip(zip.name) && !ArchiveEngine.isRawSplitPart(zip.name) && pw == null) {
                        ZipFile(zip).use { z ->
                            val ze = z.getEntry(it.entry) ?: throw IOException("Entry tidak ditemukan")
                            z.getInputStream(ze).use { inp -> writeStream(inp, out) }
                        }
                    } else {
                        ArchiveEngine.extractEntryTo(zip, it.entry, out, pw)
                    }
                } finally {
                    pw?.fill('\u0000')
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

    private fun isBinaryXmlFile(f: File): Boolean = runCatching {
        if (!f.isFile || f.length() < 4L) return false
        f.inputStream().use { inp ->
            val head = ByteArray(4)
            if (inp.read(head) < 4) false else AxmlDecoder.isBinaryXml(head)
        }
    }.getOrDefault(false)

    private fun launchInternalOrExternal(f: File) {
        val n = f.name.lowercase()
        val ext = f.extension.lowercase()
        if (ext.isNotEmpty()) {
            val savedDefault = OpenWithPrefs.getDefaultForExt(ctx, ext)
            if (savedDefault != null && savedDefault.startsWith("ext:")) {
                val target = savedDefault.removePrefix("ext:")
                val slash = target.indexOf('/')
                if (slash > 0) {
                    val pkg = target.substring(0, slash)
                    val cls = target.substring(slash + 1)
                    val i = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(Prov.uri(f), Prov.mime(f.name))
                        .setClassName(pkg, cls)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching { onLaunchIntent?.invoke(i) }.onFailure { viewExternal(f) }
                    return
                }
            }
            when (savedDefault) {
                "editor" -> { onOpenEditor?.invoke(f); return }
                "image", "pdf" -> { onOpenViewer?.invoke(f); return }
                "font_viewer" -> { openFontStudio(f); return }
                "svg_tools" -> { openSvgStudio(f); return }
                "nine_patch" -> { openNinePatchEditor(f); return }
                "epub_reader" -> { openEpubReader(f); return }
                "comic_reader" -> { openComicReader(f); return }
                "lottie_player" -> { openLottiePlayer(f); return }
                "ota_payload" -> { openOtaPayload(f); return }
                "apk_viewer", "apk_tools" -> { openApkSuite(f, 0); return }
                "signature_importer" -> { openApkSuite(f, 1); return }
                "script_runner" -> { openCommandShell(f); return }
                "audio" -> { Audio.play(ctx, f); return }
                "video" -> { onOpenVideo?.invoke(f); return }
                "axml" -> { openAxmlViewer(f); return }
                "video_stabilizer" -> { openVideoStabilizer(f); return }
                "dex_tools" -> { openDexExplorer(f); return }
                "arsc_tools" -> { openArscEditor(f); return }
                "sqlite_tools" -> { openSqliteViewer(f); return }
                "hex", "class_tools" -> { openUniversalReader(f, 1); return }
                "compare_result" -> { openDiffViewer(f); return }
                "archive", "plugin_viewer", "jar_tools" -> {
                    if (isAnyArchive(f.name) || isZip(f.name)) {
                        openZip(activeIdx, f)
                    } else {
                        openUniversalReader(f, 0)
                    }
                    return
                }
                "system" -> { viewExternal(f); return }
            }
        }
        when {
            (n.endsWith(".xml") || n.endsWith(".axml")) && isBinaryXmlFile(f) -> openAxmlViewer(f)
            n.endsWith(".apks") || n.endsWith(".xapk") || n.endsWith(".apkm") -> openApkSuite(f, 2)
            n == "payload.bin" -> openOtaPayload(f)
            n.endsWith(".epub") -> openEpubReader(f)
            n.endsWith(".cbz") || n.endsWith(".cbr") -> openComicReader(f)
            n.endsWith(".tgs") -> openLottiePlayer(f)
            n.endsWith(".svg") || n.endsWith(".svgz") -> openSvgStudio(f)
            n.endsWith(".dex") -> openDexExplorer(f)
            n.endsWith(".arsc") -> openArscEditor(f)
            n.endsWith(".db") || n.endsWith(".sqlite") || n.endsWith(".sqlite3") -> openSqliteViewer(f)
            n.matches(Regex(Vid.EXT)) -> onOpenVideo?.invoke(f)
            n.matches(Audio.EXT) -> Audio.play(ctx, f)
            n.endsWith(".sh") -> _ui.update { it.copy(modal = ActiveModal.ScriptChoice(f)) }
            n.matches(IMG_EXT) || n.matches(FONT_EXT) || n.endsWith(".apk") || n.endsWith(".pdf") -> onOpenViewer?.invoke(f)
            n.matches(CODE_EXT) -> onOpenEditor?.invoke(f)
            else -> _ui.update { it.copy(modal = ActiveModal.OpenWithChoice(f)) }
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

    fun setHomeHere(paneIdx: Int = activeIdx) {
        val p = panes.getOrNull(paneIdx) ?: return
        dismissModal()
        if (p.kind == PaneKind.TRASH) {
            toast("Homepage tab Tempat Sampah dikunci di direktori Tempat Sampah")
            return
        }
        p.homeDir = p.dir
        saveTabsState()
        emit()
        toast("Homepage ${tabDisplayName(p)} disetel ke ${p.dir.name.ifEmpty { p.dir.path }}")
    }

    fun goHome(paneIdx: Int = activeIdx) {
        val p = panes.getOrNull(paneIdx) ?: return
        dismissModal()
        if (p.kind == PaneKind.TRASH) {
            p.trashBrowseDir = null
            p.sel.clear()
            p.anchor = null
            p.rangeWaiting = false
            p.lastSwipedIndex = null
            load(paneIdx)
            toast("Tempat Sampah dikembalikan ke daftar utama")
            return
        }
        val target = if (p.homeDir.isDirectory) p.homeDir else defaultHomeDir()
        p.homeDir = target
        p.dir = target
        p.zip = null
        p.index = null
        p.prefix = ""
        p.sel.clear()
        p.anchor = null
        p.rangeWaiting = false
        p.lastSwipedIndex = null
        saveTabsState()
        go(paneIdx)
        toast("${tabDisplayName(p)} ke homepage: ${target.name.ifEmpty { target.path }}")
    }

    fun resetHomeToDefault(paneIdx: Int = activeIdx, navigate: Boolean = false) {
        val p = panes.getOrNull(paneIdx) ?: return
        if (p.kind == PaneKind.TRASH) {
            goHome(paneIdx)
            return
        }
        val def = defaultHomeDir()
        p.homeDir = def
        saveTabsState()
        if (navigate) {
            goHome(paneIdx)
        } else {
            dismissModal()
            emit()
            toast("Homepage ${tabDisplayName(p)} dikembalikan ke default")
        }
    }

    fun bookmarkHere(groupId: String? = null) {
        val p = panes[activeIdx]
        val path = p.dir.path
        if (groupId == null) {
            val marks = bookmarks()
            marks.add(path)
            prefs.edit().putStringSet("marks", marks).apply()
            dismissModal()
            emit()
            toast("Tersimpan di bookmark")
        } else {
            val groups = loadBookmarkGroups().toMutableList()
            val idx = groups.indexOfFirst { it.id == groupId }
            if (idx >= 0) {
                val g = groups[idx]
                val updated = TreeSet(g.paths).apply { add(path) }.toList()
                groups[idx] = g.copy(paths = updated)
                saveBookmarkGroups(groups)
                emit()
                toast("Tersimpan di grup \"${g.name}\"")
            } else {
                bookmarkHere(null)
            }
        }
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
        val targetIdx = if (panes.getOrNull(paneIdx)?.kind == PaneKind.TRASH) oppositeIdx(paneIdx) else paneIdx
        val p = panes[targetIdx]
        p.dir = dir
        p.zip = null
        p.index = null
        p.prefix = ""
        dismissModal()
        go(targetIdx)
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

    fun loadBookmarkGroups(): List<BookmarkGroup> {
        val raw = prefs.getString(KEY_BOOKMARK_GROUPS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    if (id.isEmpty() || name.isEmpty()) continue
                    val pArr = obj.optJSONArray("paths")
                    val paths = buildList {
                        if (pArr != null) {
                            for (j in 0 until pArr.length()) {
                                val p = pArr.optString(j)
                                if (p.isNotBlank()) add(p)
                            }
                        }
                    }
                    add(BookmarkGroup(id = id, name = name, paths = paths))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveBookmarkGroups(groups: List<BookmarkGroup>) {
        val arr = JSONArray()
        for (g in groups) {
            val obj = JSONObject()
            obj.put("id", g.id)
            obj.put("name", g.name)
            val pArr = JSONArray()
            g.paths.forEach { pArr.put(it) }
            obj.put("paths", pArr)
            arr.put(obj)
        }
        prefs.edit().putString(KEY_BOOKMARK_GROUPS, arr.toString()).apply()
    }

    fun addBookmarkGroup(rawName: String): String? {
        val name = rawName.trim()
        if (name.isEmpty()) {
            toast("Nama grup tidak boleh kosong")
            return null
        }
        val groups = loadBookmarkGroups().toMutableList()
        if (groups.any { it.name.equals(name, ignoreCase = true) }) {
            toast("Grup \"$name\" sudah ada")
            return null
        }
        val id = "grp_${System.currentTimeMillis()}"
        groups.add(BookmarkGroup(id = id, name = name, paths = emptyList()))
        saveBookmarkGroups(groups)
        emit()
        toast("Grup \"$name\" ditambahkan")
        return id
    }

    fun deleteBookmarkGroup(groupId: String) {
        val groups = loadBookmarkGroups().toMutableList()
        val removed = groups.firstOrNull { it.id == groupId } ?: return
        groups.removeAll { it.id == groupId }
        saveBookmarkGroups(groups)
        emit()
        toast("Grup \"${removed.name}\" dihapus")
    }

    fun removeBookmarkFromGroup(groupId: String, path: String) {
        val groups = loadBookmarkGroups().toMutableList()
        val idx = groups.indexOfFirst { it.id == groupId }
        if (idx < 0) return
        val g = groups[idx]
        val updated = g.paths.filterNot { it == path }
        if (updated.size != g.paths.size) {
            groups[idx] = g.copy(paths = updated)
            saveBookmarkGroups(groups)
            emit()
            toast("Bookmark dihapus dari \"${g.name}\"")
        }
    }

    fun copyBookmarkToGroup(path: String, targetGroupId: String?) {
        if (targetGroupId == null) {
            val marks = bookmarks()
            marks.add(path)
            prefs.edit().putStringSet("marks", marks).apply()
            emit()
            toast("Disalin ke tab Bookmark")
            return
        }
        val groups = loadBookmarkGroups().toMutableList()
        val idx = groups.indexOfFirst { it.id == targetGroupId }
        if (idx < 0) return
        val g = groups[idx]
        val updated = TreeSet(g.paths).apply { add(path) }.toList()
        groups[idx] = g.copy(paths = updated)
        saveBookmarkGroups(groups)
        emit()
        toast("Disalin ke grup \"${g.name}\"")
    }

    fun setHistorySheetHeightDp(dp: Int) {
        val clamped = dp.coerceIn(220, 680)
        prefs.edit().putInt(KEY_HISTORY_SHEET_HEIGHT, clamped).apply()
        _ui.update { it.copy(historySheetHeightDp = clamped) }
    }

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

    fun clearSearchResults() {
        searchCancelFlag.set(true)
        searchJob?.cancel()
        _ui.update { it.copy(lastSearch = null, modal = ActiveModal.None) }
    }

    fun expandSearchToActivePane() {
        val sr = (_ui.value.modal as? ActiveModal.SearchResults) ?: _ui.value.lastSearch ?: return
        val targetIdx = if (panes.getOrNull(activeIdx)?.kind == PaneKind.TRASH) oppositeIdx(activeIdx) else activeIdx
        val p = panes[targetIdx]
        p.virtualSearchResults = sr.hits
        p.searchQueryText = sr.query
        p.searchRootDir = sr.root
        p.items = sr.hits
        p.sel.clear()
        p.anchor = null
        p.rangeWaiting = false
        p.lastSwipedIndex = null
        activeIdx = targetIdx
        dismissModal()
        emit()
        toast("${sr.hits.size} hasil dikirim ke panel ${p.title}")
    }

    fun openSearchInNewTab() {
        val sr = (_ui.value.modal as? ActiveModal.SearchResults) ?: _ui.value.lastSearch ?: return
        val label = sr.query.take(12).ifEmpty { "Cari" }
        val newPane = PaneData(
            id = "search_${System.currentTimeMillis()}",
            title = "Cari: $label",
            kind = PaneKind.SEARCH,
            dir = sr.root,
            homeDir = sr.root,
            closable = true,
        ).apply {
            isSearchTab = true
            virtualSearchResults = sr.hits
            searchQueryText = sr.query
            searchRootDir = sr.root
            items = sr.hits
        }
        panes.add(newPane)
        activeIdx = panes.lastIndex
        dismissModal()
        emit()
        toast("Tab hasil pencarian dibuka")
    }

    /** Buka hasil Analisis Ukuran / Sampah / Saringan ke dalam tab penuh dengan fitur setara Hasil Pencarian. */
    fun openFilesInResultsTab(title: String, itemsList: List<FileItem>, rootDir: File) {
        val label = title.take(18).ifEmpty { "Hasil" }
        val newPane = PaneData(
            id = "res_${System.currentTimeMillis()}",
            title = label,
            kind = PaneKind.SEARCH,
            dir = rootDir,
            homeDir = rootDir,
            closable = true,
        ).apply {
            isSearchTab = true
            virtualSearchResults = itemsList
            searchQueryText = title
            searchRootDir = rootDir
            items = itemsList
        }
        panes.add(newPane)
        activeIdx = panes.lastIndex
        dismissModal()
        emit()
        toast("Tab hasil \"$label\" dibuka (${itemsList.size} item)")
    }

    fun runSearch(
        root: File,
        query: String,
        searchContent: Boolean,
        includeHidden: Boolean,
        searchZip: Boolean,
        isZipPane: Boolean,
        includeSubdirs: Boolean = true,
    ) {
        val rawQ = query.trim()
        val q = rawQ.lowercase()
        val useWildcard = featureSettings.wildcardSearch
        val matcher = compileSearchMatcher(rawQ, useWildcard)

        if (isZipPane) {
            dismissModal()
            val p = panes[activeIdx]
            val zip = p.zip ?: return
            if (q.isEmpty()) {
                p.filter = ""
                load(activeIdx)
                return
            }
            recordSearchQueryHistory(rawQ)
            recordHistory(HistoryEntry(HistoryKind.SEARCH, "//SEARCH//$rawQ", zip.path, rawQ))
            val matches = p.index.orEmpty()
                .filter { matcher(it.name) }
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
            val sr = ActiveModal.SearchResults(zip, rawQ, matches, scanning = false, scannedDirs = 1, progress = 1f)
            _ui.update { it.copy(modal = sr, lastSearch = sr) }
            if (matches.isEmpty()) toast("Tidak ditemukan di arsip")
            return
        }
        if (rawQ.isEmpty()) return

        recordSearchQueryHistory(rawQ)
        recordHistory(HistoryEntry(HistoryKind.SEARCH, "//SEARCH//$rawQ", root.path, rawQ))
        AppLog.i("Search", "Mulai cari '$rawQ' di ${root.path} (subdir=$includeSubdirs, wildcard=$useWildcard)")
        searchJob?.cancel()
        searchCancelFlag.set(false)

        val initial = ActiveModal.SearchResults(root, rawQ, emptyList(), scanning = true, scannedDirs = 0, progress = 0.02f)
        _ui.update { it.copy(modal = initial, lastSearch = initial) }

        searchJob = viewModelScope.launch(Dispatchers.IO) {
            val useStreamEngine = !searchZip && !(useWildcard && (rawQ.contains('*') || rawQ.contains('?')))
            if (useStreamEngine) {
                val results = ArrayList<FileItem>()
                val seenPaths = HashSet<String>()
                var scanned = 0
                var lastTick = 0L
                val rootCanon = runCatching { root.canonicalPath }.getOrDefault(root.absolutePath)
                try {
                    com.nexfm.engine.SearchEngine.search(
                        root = root,
                        query = rawQ,
                        inContent = searchContent,
                        ignoreCase = true,
                    ).collect { hit ->
                        if (searchCancelFlag.get()) throw kotlinx.coroutines.CancellationException("Dibatalkan")
                        val f = hit.file
                        val path = f.path
                        if (path.contains("/$TRASH/") || f.name == TRASH) return@collect
                        if (!includeHidden && f.name.startsWith(".")) return@collect
                        if (!includeSubdirs) {
                            val parentCanon = runCatching { f.parentFile?.canonicalPath }.getOrNull()
                            if (f.absolutePath != root.absolutePath && parentCanon != rootCanon) return@collect
                        }
                        if (f.isDirectory) scanned++
                        if (seenPaths.add(path)) {
                            results.add(
                                FileItem(
                                    name = if (hit.line > 0) "${f.name} (:${hit.line})" else f.name,
                                    file = f,
                                    dir = f.isDirectory,
                                    size = if (f.isDirectory) 0L else f.length(),
                                    time = f.lastModified(),
                                ),
                            )
                        }
                        val now = System.currentTimeMillis()
                        if (now - lastTick >= 120L) {
                            lastTick = now
                            val snap = results.toList()
                            val dirsNow = scanned.coerceAtLeast(1)
                            withContext(Dispatchers.Main) {
                                _ui.update { st ->
                                    val fs = st.lastSearch?.isFullscreen ?: false
                                    val next = ActiveModal.SearchResults(root, rawQ, snap, scanning = true, scannedDirs = dirsNow, progress = 0.5f, isFullscreen = fs)
                                    st.copy(
                                        lastSearch = next,
                                        modal = if (st.modal is ActiveModal.SearchResults) next else st.modal,
                                    )
                                }
                            }
                        }
                    }
                } catch (_: kotlinx.coroutines.CancellationException) {
                    AppLog.w("Search", "Pencarian dibatalkan: '$rawQ'")
                } catch (e: Exception) {
                    AppLog.e("Search", "Error SearchEngine '$rawQ'", e)
                }
                val finalList = results.sortedWith(compareBy<FileItem> { !it.dir }.thenBy { it.name.lowercase() })
                val finalDirs = scanned.coerceAtLeast(1)
                AppLog.i("Search", "Selesai (stream) '$rawQ': ${finalList.size} hasil, $finalDirs folder")
                withContext(Dispatchers.Main) {
                    _ui.update { st ->
                        val fs = st.lastSearch?.isFullscreen ?: false
                        val doneState = ActiveModal.SearchResults(root, rawQ, finalList, scanning = false, scannedDirs = finalDirs, progress = 1f, isFullscreen = fs)
                        st.copy(
                            lastSearch = doneState,
                            modal = if (st.modal is ActiveModal.SearchResults) doneState else st.modal,
                        )
                    }
                    if (finalList.isEmpty() && !searchCancelFlag.get()) toast("Tidak ditemukan")
                }
                return@launch
            }

            val foundQueue = ConcurrentLinkedQueue<FileItem>()
            val visited = ConcurrentHashMap.newKeySet<String>()
            val scannedDirs = AtomicInteger(0)
            val pendingDirs = AtomicInteger(1)
            val workerCount = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
            val executor = Executors.newFixedThreadPool(workerCount)
            val dirQueue = ConcurrentLinkedQueue<File>()
            dirQueue.add(root)
            var peakProgress = 0.02f

            val tickerJob = launch {
                while (isActive && !searchCancelFlag.get() && pendingDirs.get() > 0) {
                    delay(120L)
                    val snap = foundQueue.toList()
                    val dirs = scannedDirs.get()
                    val pend = pendingDirs.get().coerceAtLeast(0)
                    val est = (dirs.toFloat() / (dirs + pend).coerceAtLeast(1)).coerceIn(0.03f, 0.96f)
                    if (est > peakProgress) peakProgress = est
                    val prog = peakProgress
                    withContext(Dispatchers.Main) {
                        _ui.update { st ->
                            val fs = st.lastSearch?.isFullscreen ?: false
                            val next = ActiveModal.SearchResults(root, rawQ, snap, scanning = true, scannedDirs = dirs, progress = prog, isFullscreen = fs)
                            st.copy(
                                lastSearch = next,
                                modal = if (st.modal is ActiveModal.SearchResults) next else st.modal,
                            )
                        }
                    }
                }
            }

            try {
                fun processDir(dir: File) {
                    if (searchCancelFlag.get()) return
                    val canon = try { dir.canonicalPath } catch (_: IOException) { dir.absolutePath }
                    if (!visited.add(canon)) return
                    scannedDirs.incrementAndGet()
                    val names = dir.list() ?: return
                    for (n in names) {
                        if (searchCancelFlag.get()) break
                        if (n == TRASH || (!includeHidden && n.startsWith("."))) continue
                        val f = File(dir, n)
                        val isDir = f.isDirectory
                        val path = f.path
                        val isVirtualSys = path.startsWith("/proc") || path.startsWith("/sys") || path.startsWith("/dev")

                        val nameMatch = matcher(n)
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
                                        val entryBase = e.name.trimEnd('/').substringAfterLast('/')
                                        if (matcher(entryBase) || matcher(e.name)) {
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
                            } catch (ze: Exception) {
                                AppLog.w("Search", "Gagal membaca arsip ${f.path}", ze)
                            }
                        }

                        if (includeSubdirs && isDir && !isVirtualSys && !searchCancelFlag.get()) {
                            pendingDirs.incrementAndGet()
                            dirQueue.add(f)
                        }
                    }
                }

                val latch = java.util.concurrent.CountDownLatch(workerCount)
                repeat(workerCount) {
                    executor.execute {
                        try {
                            while (!searchCancelFlag.get()) {
                                val nextDir = dirQueue.poll()
                                if (nextDir != null) {
                                    try {
                                        processDir(nextDir)
                                    } finally {
                                        pendingDirs.decrementAndGet()
                                    }
                                } else if (pendingDirs.get() <= 0) {
                                    break
                                } else {
                                    try { Thread.sleep(10L) } catch (_: InterruptedException) { break }
                                }
                            }
                        } finally {
                            latch.countDown()
                        }
                    }
                }
                while (latch.count > 0 && !searchCancelFlag.get()) {
                    latch.await(100L, java.util.concurrent.TimeUnit.MILLISECONDS)
                }
            } finally {
                executor.shutdownNow()
                tickerJob.cancel()
            }

            val finalList = foundQueue.toList().sortedWith(compareBy<FileItem> { !it.dir }.thenBy { it.name.lowercase() })
            val finalDirs = scannedDirs.get()
            AppLog.i("Search", "Selesai cari '$rawQ': ${finalList.size} hasil, $finalDirs folder")
            withContext(Dispatchers.Main) {
                _ui.update { st ->
                    val fs = st.lastSearch?.isFullscreen ?: false
                    val doneState = ActiveModal.SearchResults(root, rawQ, finalList, scanning = false, scannedDirs = finalDirs, progress = 1f, isFullscreen = fs)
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
        val paneIdx = if (panes.getOrNull(activeIdx)?.kind == PaneKind.TRASH) oppositeIdx(activeIdx) else activeIdx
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

    // ---------- Actions on selected items & Full Archive context menu ----------
    fun extractFromZip(paneIdx: Int, items: List<FileItem>) {
        val zip = panes[paneIdx].zip ?: return
        val target = panes[oppositeIdx(paneIdx)].dir
        dismissModal()
        clearSelection(paneIdx)
        runJob("Mengekstrak") {
            val pw = SessionPasswords.get(zip)
            try {
                val useLegacy = isZip(zip.name) && !ArchiveEngine.isRawSplitPart(zip.name) && pw == null
                for (x in items) {
                    val out = unique(File(target, x.name))
                    if (useLegacy) extractZip(zip, x.entry, out)
                    else ArchiveEngine.extractEntryTo(zip, x.entry, out, pw)
                }
            } finally {
                pw?.fill('\u0000')
            }
        }
    }

    fun openZipEntryExternal(paneIdx: Int, item: FileItem, internalViewer: Boolean) {
        val zip = panes[paneIdx].zip ?: return
        dismissModal()
        clearSelection(paneIdx)
        val out = File(ctx.cacheDir, "open/${System.currentTimeMillis()}/${item.name}")
        runJob("Menyiapkan ${item.name}") {
            out.parentFile?.mkdirs()
            val pw = SessionPasswords.get(zip)
            try {
                if (isZip(zip.name) && !ArchiveEngine.isRawSplitPart(zip.name) && pw == null) {
                    ZipFile(zip).use { z ->
                        val ze = z.getEntry(item.entry) ?: throw IOException("Entry tidak ditemukan")
                        z.getInputStream(ze).use { inp -> writeStream(inp, out) }
                    }
                } else {
                    ArchiveEngine.extractEntryTo(zip, item.entry, out, pw)
                }
            } finally {
                pw?.fill('\u0000')
            }
            withContext(Dispatchers.Main) {
                if (internalViewer) openFile(out) else viewExternal(out)
            }
        }
    }

    // ---------- Archive v2 Actions ----------
    fun openArchiveInNewTab(file: File) {
        dismissModal()
        val parent = file.parentFile ?: panes[activeIdx].dir
        addNewTab(PaneKind.FOLDER, parent)
        val newIdx = panes.lastIndex
        val p = panes[newIdx]
        p.zip = file
        p.prefix = ""
        p.index = null
        go(newIdx)
    }

    fun promptCreateArchive(paneIdx: Int, files: List<File>) {
        if (files.isEmpty()) return
        val thisDir = panes.getOrNull(paneIdx)?.dir
        val outDir = panes.getOrNull(oppositeIdx(paneIdx))?.dir ?: thisDir ?: return
        clearSelection(paneIdx)
        _ui.update { it.copy(modal = ActiveModal.CreateArchive(files, outDir, thisPaneDir = thisDir)) }
    }

    fun startCreateArchive(options: CreateOptions, skipOversizeCheck: Boolean = false) {
        if (!skipOversizeCheck && archiveSettings.confirmOversize) {
            val over = ArchiveCreator.oversizeFiles(options)
            if (over.isNotEmpty()) {
                _ui.update { it.copy(modal = ActiveModal.ArchiveOversizeConfirm(options, over)) }
                return
            }
        }
        if (!saf.canWriteDirectory(options.outDir)) {
            val thisDir = panes.getOrNull(activeIdx)?.dir ?: options.outDir
            val otherDir = panes.getOrNull(oppositeIdx(activeIdx))?.dir ?: options.outDir
            showStorageRecovery(
                operation = "Buat Arsip",
                targetDir = options.outDir,
                detailMessage = "Izin tulis ke folder tujuan (${options.outDir.absolutePath}) dibatasi oleh sistem Android.",
                thisPaneDir = thisDir,
                otherPaneDir = otherDir,
                onRetrySameDir = { startCreateArchive(options, skipOversizeCheck) },
                onPickOtherDest = { chosen -> startCreateArchive(options.copy(outDir = chosen), skipOversizeCheck) },
            )
            return
        }
        val hadPassword = options.password.isNotEmpty()
        val thisDirSnapshot = panes.getOrNull(activeIdx)?.dir ?: options.outDir
        val otherDirSnapshot = panes.getOrNull(oppositeIdx(activeIdx))?.dir ?: options.outDir
        dismissModal()
        toast("Mengompres di latar belakang: ${options.name}.${options.format.ext}")
        NexFmArchiveTaskRunner.submit("Buat Arsip: ${options.name}") { onProgress ->
            val reports = try {
                ArchiveCreator.create(options, onProgress)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (saf.isPermissionError(e)) {
                    withContext(Dispatchers.Main) {
                        showStorageRecovery(
                            operation = "Buat Arsip",
                            targetDir = options.outDir,
                            detailMessage = "Gagal menulis ke ${options.outDir.absolutePath}: ${e.message ?: "EPERM (izin ditolak)"}.",
                            thisPaneDir = thisDirSnapshot,
                            otherPaneDir = otherDirSnapshot,
                            onRetrySameDir = {
                                if (!hadPassword) {
                                    startCreateArchive(options.copy(password = CharArray(0)), skipOversizeCheck)
                                } else {
                                    _ui.update { it.copy(modal = ActiveModal.CreateArchive(options.sources, options.outDir, thisDirSnapshot)) }
                                }
                            },
                            onPickOtherDest = { chosen ->
                                if (!hadPassword) {
                                    startCreateArchive(options.copy(outDir = chosen, password = CharArray(0)), skipOversizeCheck)
                                } else {
                                    _ui.update { it.copy(modal = ActiveModal.CreateArchive(options.sources, chosen, thisDirSnapshot)) }
                                }
                            },
                        )
                    }
                } else {
                    val report = com.nexfm.dest.OpReport(
                        operation = "Buat Arsip",
                        source = "${options.sources.size} item",
                        destination = options.outDir.absolutePath,
                        ok = 0,
                        failed = listOf("${options.name}.${options.format.ext}: ${e.message ?: "error"}"),
                    )
                    withContext(Dispatchers.Main) {
                        onNotifyFailure?.invoke(report)
                    }
                }
                throw e
            } finally {
                options.wipePassword()
            }
            withContext(Dispatchers.Main) {
                refresh()
                val firstReport = reports.firstOrNull()
                if (firstReport != null) {
                    val merged = if (reports.size == 1) {
                        firstReport
                    } else {
                        TestReport(
                            type = firstReport.type,
                            files = reports.sumOf { it.files },
                            volumes = reports.sumOf { it.volumes },
                            bytes = reports.sumOf { it.bytes },
                            errors = reports.flatMap { it.errors },
                        )
                    }
                    if (merged.errors.isNotEmpty()) {
                        onNotifyFailure?.invoke(
                            com.nexfm.dest.OpReport(
                                operation = "Buat Arsip",
                                source = "${options.sources.size} item",
                                destination = options.outDir.absolutePath,
                                ok = merged.files,
                                failed = merged.errors,
                            ),
                        )
                    }
                    _ui.update { it.copy(modal = ActiveModal.ArchiveTestReport(merged)) }
                } else {
                    toast("Arsip \"${options.name}\" selesai dibuat")
                }
            }
        }
    }

    fun testArchiveFile(file: File) {
        dismissModal()
        runJob("Menguji ${file.name}") {
            val pw = SessionPasswords.get(file)
            val report = try {
                ArchiveEngine.testArchive(file, pw) { pct ->
                    updateBusy(
                        BusyState(
                            title = "Menguji ${file.name}",
                            detailText = "Memeriksa integritas… $pct%",
                            progressOverride = (pct / 100f).coerceIn(0f, 1f),
                        ),
                    )
                }
            } finally {
                pw?.fill('\u0000')
            }
            withContext(Dispatchers.Main) {
                _ui.update { it.copy(modal = ActiveModal.ArchiveTestReport(report)) }
            }
        }
    }

    fun unlockArchive(paneIdx: Int, file: File, password: CharArray, remember: Boolean) {
        if (remember) {
            SessionPasswords.put(file, password)
        }
        dismissModal()
        val p = panes.getOrNull(paneIdx) ?: run {
            password.fill('\u0000')
            return
        }
        p.zip = file
        p.index = null
        load(paneIdx)
        if (!remember) {
            // Simpan sementara hanya satu kali di SessionPasswords jika belum di-remember
            SessionPasswords.put(file, password)
        }
        password.fill('\u0000')
    }

    fun previewArchiveEntry(paneIdx: Int, item: FileItem) {
        val zip = panes.getOrNull(paneIdx)?.zip ?: return
        if (item.dir) return
        val isImage = item.name.lowercase().matches(IMG_EXT)
        val maxBytes = if (isImage) 4 * 1024 * 1024 else 256 * 1024
        dismissModal()
        runJob("Pratinjau ${item.name}") {
            val pw = SessionPasswords.get(zip)
            val bytes = try {
                ArchiveEngine.readEntryBytes(zip, item.entry, pw, maxBytes)
            } finally {
                pw?.fill('\u0000')
            }
            withContext(Dispatchers.Main) {
                _ui.update { it.copy(modal = ActiveModal.ArchivePreview(item.name, bytes, isImage)) }
            }
        }
    }

    fun clearSessionPasswords() {
        val count = SessionPasswords.count()
        SessionPasswords.clearAll()
        toast(if (count > 0) "$count password sesi telah dihapus" else "Tidak ada password sesi tersimpan")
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
        val summary = listOf(
            "Arsip" to zip.name,
            "Entry" to if (items.size == 1) items[0].entry else "${items.size} dipilih",
            "Ukuran Asli" to "${Formatter.formatShortFileSize(ctx, totalSize)} ($totalSize B)",
            "Terkompresi" to "${Formatter.formatShortFileSize(ctx, totalComp)} ($totalComp B)",
            "Rasio Hemat" to "${"%.1f".format(ratio)}%",
            "Metode" to methodName,
        )
        _ui.update {
            it.copy(
                modal = ActiveModal.Properties(
                    title = "Detail Arsip",
                    path = zip.path,
                    summary = summary,
                    counting = false,
                    totalBytes = totalSize,
                    fileCount = count,
                    folderCount = items.count { x -> x.dir },
                ),
            )
        }
    }

    private fun rewriteZip(zip: File, mapper: (String) -> String?) {
        val tmp = File(ctx.cacheDir, "zip_tmp_${System.currentTimeMillis()}.zip")
        var ok = false
        try {
            ZipFile(zip).use { srcZip ->
                val all = Collections.list(srcZip.entries())
                val totalEntries = all.size.coerceAtLeast(1)
                var doneEntries = 0
                var lastTick = 0L
                ZipOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { zos ->
                    val buf = ByteArray(65536)
                    for (e in all) {
                        if (cancelFlag.get()) throw IOException("Dibatalkan")
                        val mappedName = mapper(e.name)
                        doneEntries++
                        val now = System.currentTimeMillis()
                        if (now - lastTick >= 90L || doneEntries == totalEntries) {
                            lastTick = now
                            updateBusy(
                                BusyState(
                                    title = "Memperbarui arsip",
                                    currentItem = e.name,
                                    doneItems = doneEntries,
                                    totalItems = totalEntries,
                                ),
                            )
                        }
                        if (mappedName == null) continue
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
                val existing = Collections.list(srcZip.entries())
                val totalSteps = (existing.size + files.size).coerceAtLeast(1)
                var doneSteps = 0
                var lastTick = 0L
                ZipOutputStream(BufferedOutputStream(FileOutputStream(tmp))).use { zos ->
                    val buf = ByteArray(65536)
                    for (e in existing) {
                        if (cancelFlag.get()) throw IOException("Dibatalkan")
                        doneSteps++
                        val now = System.currentTimeMillis()
                        if (now - lastTick >= 90L) {
                            lastTick = now
                            updateBusy(
                                BusyState(
                                    title = if (move) "Memindahkan ke arsip" else "Menambah ke arsip",
                                    currentItem = e.name,
                                    doneItems = doneSteps,
                                    totalItems = totalSteps,
                                ),
                            )
                        }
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
                    for (f in files) {
                        addToZip(zos, f, prefix + f.name)
                        doneSteps++
                        updateBusy(
                            BusyState(
                                title = if (move) "Memindahkan ke arsip" else "Menambah ke arsip",
                                currentItem = f.name,
                                doneItems = doneSteps,
                                totalItems = totalSteps,
                            ),
                        )
                    }
                    ok = true
                }
            }
            if (ok) {
                saf.openOutput(zip).use { out ->
                    FileInputStream(tmp).use { inp -> inp.copyTo(out) }
                }
                if (move) for (f in files) {
                    if (!removeRecursive(f)) throw IOException("Gagal menghapus sumber setelah pindah: ${f.path}")
                }
            }
        } finally {
            tmp.delete()
        }
    }

    fun promptPickDest(paneIdx: Int, files: List<File>, move: Boolean) {
        val thisDir = panes.getOrNull(paneIdx)?.dir ?: return
        val otherDir = panes.getOrNull(oppositeIdx(paneIdx))?.dir ?: thisDir
        _ui.update {
            it.copy(
                modal = ActiveModal.PickDestForTransfer(
                    paneIdx = paneIdx,
                    files = files,
                    move = move,
                    thisPaneDir = thisDir,
                    otherPaneDir = otherDir,
                ),
            )
        }
    }

    fun copyOrMove(paneIdx: Int, files: List<File>, move: Boolean) {
        val dstPane = panes[oppositeIdx(paneIdx)]
        if (dstPane.zip != null) {
            val zip = dstPane.zip!!
            dismissModal()
            clearSelection(paneIdx)
            runJob(if (move) "Memindahkan ke arsip" else "Menambah ke arsip") {
                addFilesToZip(zip, dstPane.prefix, files, move)
                dstPane.index = null
            }
            return
        }
        copyOrMoveTo(paneIdx, files, move, dstPane.dir)
    }

    fun copyOrMoveTo(
        paneIdx: Int,
        files: List<File>,
        move: Boolean,
        target: File,
        forcedConflict: com.nexfm.engine.Conflict? = null,
    ) {
        if (files.isEmpty()) return
        val sameDirCopy = !move && files.any { it.parentFile?.canonicalPath == target.canonicalPath }
        val resolvedConflict = when {
            forcedConflict != null -> forcedConflict
            sameDirCopy -> com.nexfm.engine.Conflict.KEEP_BOTH
            else -> {
                val conflicts = files.filter { f ->
                    val existing = File(target, f.name)
                    existing.exists() && (!move || existing.canonicalPath != f.canonicalPath)
                }.map { it.name }
                if (conflicts.isNotEmpty()) {
                    _ui.update {
                        it.copy(
                            modal = ActiveModal.ConflictPrompt(
                                operation = if (move) "Pindah" else "Salin",
                                destDir = target,
                                conflictNames = conflicts,
                                onChoice = { choice ->
                                    copyOrMoveTo(paneIdx, files, move, target, forcedConflict = choice)
                                },
                            ),
                        )
                    }
                    return
                }
                com.nexfm.engine.Conflict.KEEP_BOTH
            }
        }

        val thisPaneDir = panes.getOrNull(paneIdx)?.dir ?: target
        val otherPaneDir = panes.getOrNull(oppositeIdx(paneIdx))?.dir ?: target
        if (!saf.canWriteDirectory(target)) {
            showStorageRecovery(
                operation = if (move) "Pindah" else "Salin",
                targetDir = target,
                detailMessage = "Izin tulis ke folder tujuan (${target.absolutePath}) belum tersedia atau dibatasi sistem Android.",
                thisPaneDir = thisPaneDir,
                otherPaneDir = otherPaneDir,
                onRetrySameDir = { copyOrMoveTo(paneIdx, files, move, target, resolvedConflict) },
                onPickOtherDest = { chosen -> copyOrMoveTo(paneIdx, files, move, chosen, forcedConflict) },
            )
            return
        }

        dismissModal()
        clearSelection(paneIdx)
        val actionTitle = if (move) "Memindahkan" else "Menyalin"
        val opLabel = if (move) "Pindah" else "Salin"
        val srcSummary = if (files.size == 1) files.first().name else "${files.size} item"
        var opResult: com.nexfm.engine.OpResult? = null
        runJob(
            label = actionTitle,
            onPermissionError = { err ->
                showStorageRecovery(
                    operation = opLabel,
                    targetDir = target,
                    detailMessage = "Akses tulis ke ${target.absolutePath} ditolak: ${err.message ?: "EPERM"}.",
                    thisPaneDir = thisPaneDir,
                    otherPaneDir = otherPaneDir,
                    onRetrySameDir = { copyOrMoveTo(paneIdx, files, move, target, resolvedConflict) },
                    onPickOtherDest = { chosen -> copyOrMoveTo(paneIdx, files, move, chosen, forcedConflict) },
                )
                true
            },
        ) {
            val startMs = System.currentTimeMillis()
            var lastUiMs = 0L
            val onProg: (com.nexfm.engine.Progress) -> Unit = { p ->
                val now = System.currentTimeMillis()
                if (now - lastUiMs >= 80L || (p.total > 0L && p.done >= p.total)) {
                    lastUiMs = now
                    updateBusy(
                        BusyState(
                            title = actionTitle,
                            currentItem = p.name,
                            doneBytes = p.done,
                            totalBytes = p.total,
                            doneItems = 0,
                            totalItems = files.size,
                            speedBps = p.bytesPerSec,
                            etaSeconds = p.etaSec,
                        ),
                    )
                }
            }
            val res = if (move) {
                com.nexfm.engine.FileOpsEngine.move(files, target, resolvedConflict, onProg)
            } else {
                com.nexfm.engine.FileOpsEngine.copy(files, target, resolvedConflict, onProg)
            }
            opResult = res
            if (res.failed.isNotEmpty()) {
                val permFailure = res.ok == 0 && res.failed.any {
                    it.contains("EPERM", ignoreCase = true) ||
                        it.contains("EACCES", ignoreCase = true) ||
                        it.contains("Operation not permitted", ignoreCase = true) ||
                        it.contains("Permission denied", ignoreCase = true)
                }
                if (permFailure) {
                    withContext(Dispatchers.Main) {
                        showStorageRecovery(
                            operation = opLabel,
                            targetDir = target,
                            detailMessage = res.failed.first(),
                            thisPaneDir = thisPaneDir,
                            otherPaneDir = otherPaneDir,
                            onRetrySameDir = { copyOrMoveTo(paneIdx, files, move, target, resolvedConflict) },
                            onPickOtherDest = { chosen -> copyOrMoveTo(paneIdx, files, move, chosen, forcedConflict) },
                        )
                    }
                } else {
                    val report = com.nexfm.dest.OpReport(
                        operation = opLabel,
                        source = srcSummary,
                        destination = target.absolutePath,
                        ok = res.ok,
                        skipped = res.skipped,
                        failed = res.failed,
                    )
                    activeTaskQueueId?.let { tid ->
                        TaskQueueManager.finishExternal(tid, failedItems = res.failed)
                    }
                    withContext(Dispatchers.Main) {
                        onNotifyFailure?.invoke(report)
                    }
                }
            } else if (res.skipped.isNotEmpty()) {
                withContext(Dispatchers.Main) {
                    toast("$actionTitle selesai: ${res.ok} ok, ${res.skipped.size} dilewati")
                }
            }
        }
    }

    fun createSymlinks(paneIdx: Int, files: List<File>) {
        val target = panes[oppositeIdx(paneIdx)].dir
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

    private fun loadMrHistory(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            List(arr.length()) { i -> arr.getString(i) }.filter { it.isNotEmpty() }.take(15)
        }.getOrDefault(emptyList())
    }

    private fun saveMrHistoryEntry(key: String, value: String) {
        if (value.isEmpty()) return
        val list = loadMrHistory(key).toMutableList()
        list.remove(value)
        list.add(0, value)
        val arr = org.json.JSONArray()
        list.take(15).forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    fun removeMrHistory(key: String, value: String) {
        val list = loadMrHistory(key).toMutableList()
        if (list.remove(value)) {
            val arr = org.json.JSONArray()
            list.forEach { arr.put(it) }
            prefs.edit().putString(key, arr.toString()).apply()
            emit()
        }
    }

    fun applyMultiRenamePattern(
        files: List<File>,
        pattern: String,
        find: String,
        replace: String,
        useRegex: Boolean,
    ) {
        val (previews, err) = buildMultiRenamePreview(files, pattern, find, replace, useRegex)
        if (err != null) {
            toast(err)
            return
        }
        if (previews.any { it.error != null }) {
            toast("Perbaiki bentrok atau nama tidak valid terlebih dahulu")
            return
        }
        saveMrHistoryEntry(MR_HIST_PATTERN, pattern)
        saveMrHistoryEntry(MR_HIST_FIND, find)
        saveMrHistoryEntry(MR_HIST_REPLACE, replace)

        val toRename = previews.filter { it.oldName != it.newName }
        if (toRename.isEmpty()) {
            dismissModal()
            toast("Tidak ada nama yang berubah")
            return
        }

        // Two-pass via temp names to safely handle cycles / swapped names
        val temps = ArrayList<Pair<File, File>>(toRename.size)
        var fail = 0
        val stamp = System.currentTimeMillis()
        for ((idx, item) in toRename.withIndex()) {
            val tmp = File(item.file.parentFile, ".nxmr_${stamp}_$idx")
            if (saf.rename(item.file, tmp)) {
                temps += tmp to File(item.file.parentFile, item.newName)
            } else {
                fail++
            }
        }
        for ((tmp, dst) in temps) {
            if (!saf.rename(tmp, dst)) fail++
        }
        dismissModal()
        emit()
        if (fail > 0) toast("$fail item gagal diganti nama")
        else toast("${temps.size} item berhasil diganti nama")
        refresh()
    }

    fun compressFiles(paneIdx: Int, files: List<File>) {
        val target = panes[oppositeIdx(paneIdx)].dir
        compressFilesTo(paneIdx, files, target)
    }

    fun compressFilesTo(paneIdx: Int, files: List<File>, target: File) {
        val thisPaneDir = panes.getOrNull(paneIdx)?.dir ?: target
        val otherPaneDir = panes.getOrNull(oppositeIdx(paneIdx))?.dir ?: target
        if (!saf.canWriteDirectory(target)) {
            showStorageRecovery(
                operation = "Kompres ZIP",
                targetDir = target,
                detailMessage = "Folder tujuan (${target.absolutePath}) tidak dapat ditulis tanpa izin Semua File atau SAF, atau silakan pilih folder tujuan lain.",
                thisPaneDir = thisPaneDir,
                otherPaneDir = otherPaneDir,
                onRetrySameDir = { compressFilesTo(paneIdx, files, target) },
                onPickOtherDest = { chosen -> compressFilesTo(paneIdx, files, chosen) },
            )
            return
        }
        dismissModal()
        clearSelection(paneIdx)
        runJob(
            label = "Mengompres",
            onPermissionError = { err ->
                showStorageRecovery(
                    operation = "Kompres ZIP",
                    targetDir = target,
                    detailMessage = "Gagal menulis arsip ke ${target.absolutePath}: ${err.message ?: "EPERM (Operation not permitted)"}.",
                    thisPaneDir = thisPaneDir,
                    otherPaneDir = otherPaneDir,
                    onRetrySameDir = { compressFilesTo(paneIdx, files, target) },
                    onPickOtherDest = { chosen -> compressFilesTo(paneIdx, files, chosen) },
                )
                true
            },
        ) {
            for (s in files) if (s.isDirectory && inside(target, s)) throw IOException("Pilih tujuan di luar folder ini")
            val stats = FastEngine.measureParallel(files, cancelFlag) { st ->
                updateBusy(
                    BusyState(
                        title = "Menghitung isi kompresi…",
                        countingPhase = true,
                        totalBytes = st.bytes,
                        scannedFiles = st.files,
                        scannedFolders = st.folders,
                        progressOverride = 0.05f,
                    ),
                )
            }
            val out = unique(File(target, (if (files.size == 1) files[0].name else "arsip") + ".zip"))
            var done = false
            val doneBytes = AtomicLong(0L)
            val doneItems = AtomicInteger(0)
            val startMs = System.currentTimeMillis()
            var lastUiMs = 0L
            try {
                ZipOutputStream(BufferedOutputStream(saf.openOutput(out), 262144)).use { z ->
                    for (s in files) {
                        addToZipWithProgress(z, s, s.name) { name, delta, fileDone ->
                            val db = doneBytes.addAndGet(delta)
                            val di = if (fileDone) doneItems.incrementAndGet() else doneItems.get()
                            val now = System.currentTimeMillis()
                            if (fileDone || now - lastUiMs >= 90L) {
                                lastUiMs = now
                                val elapsed = maxOf(1L, now - startMs)
                                val speed = (db * 1000L) / elapsed
                                val eta = if (speed > 0L && stats.bytes > db) (stats.bytes - db) / speed else -1L
                                updateBusy(
                                    BusyState(
                                        title = "Mengompres ke ZIP",
                                        currentItem = name,
                                        doneBytes = db,
                                        totalBytes = stats.bytes,
                                        doneItems = di,
                                        totalItems = stats.files.coerceAtLeast(1),
                                        speedBps = speed,
                                        etaSeconds = eta,
                                    ),
                                )
                            }
                        }
                    }
                    done = true
                }
            } finally {
                if (!done) saf.delete(out)
            }
        }
    }

    fun promptExtractTo(paneIdx: Int, file: File) {
        val thisDir = panes.getOrNull(paneIdx)?.dir
        val target = panes.getOrNull(oppositeIdx(paneIdx))?.dir ?: thisDir ?: return
        clearSelection(paneIdx)
        _ui.update {
            it.copy(
                modal = ActiveModal.ExtractArchive(
                    paneIdx = paneIdx,
                    file = file,
                    initialOutDir = target,
                    thisPaneDir = thisDir,
                ),
            )
        }
    }

    fun startExtractArchive(
        paneIdx: Int,
        file: File,
        parentDir: File,
        folderName: String,
        intoSubfolder: Boolean,
        password: CharArray,
    ) {
        if (!saf.canWriteDirectory(parentDir)) {
            val thisDir = panes.getOrNull(paneIdx)?.dir ?: parentDir
            val otherDir = panes.getOrNull(oppositeIdx(paneIdx))?.dir ?: parentDir
            val pwCopy = password.copyOf()
            if (password.isNotEmpty()) password.fill('\u0000')
            showStorageRecovery(
                operation = "Ekstrak Arsip",
                targetDir = parentDir,
                detailMessage = "Folder tujuan ekstrak (${parentDir.absolutePath}) dibatasi sistem atau belum memiliki izin tulis.",
                thisPaneDir = thisDir,
                otherPaneDir = otherDir,
                onRetrySameDir = {
                    startExtractArchive(paneIdx, file, parentDir, folderName, intoSubfolder, pwCopy)
                },
                onPickOtherDest = { chosen ->
                    startExtractArchive(paneIdx, file, chosen, folderName, intoSubfolder, pwCopy)
                },
            )
            return
        }
        dismissModal()
        clearSelection(paneIdx)
        val outDir = if (intoSubfolder) {
            unique(File(parentDir, folderName.ifBlank { file.nameWithoutExtension.ifEmpty { "ekstrak" } }))
        } else {
            parentDir
        }
        val pwToUse = if (password.isNotEmpty()) password.copyOf() else SessionPasswords.get(file)
        if (password.isNotEmpty()) password.fill('\u0000')

        val taskTitle = "Ekstrak: ${file.name}"
        var doneCount = 0
        TaskQueueManager.enqueue(
            kind = TaskKind.EXTRACT,
            title = taskTitle,
            totalItems = 100,
            targetFile = outDir,
        ) { update, checkCancel ->
            try {
                if (!outDir.exists()) outDir.mkdirs()
                update(5, "Membaca struktur arsip…", 0.05f)
                if (checkCancel()) throw IOException("Dibatalkan")

                val useV2 = archiveSettings.enabled && (ArchiveEngine.isSupportedArchive(file.name) || ArchiveEngine.isRawSplitPart(file.name))
                if (useV2) {
                    val entries = ArchiveEngine.listEntries(file, pwToUse)
                    val filesTotal = entries.count { !it.isDir }.coerceAtLeast(1)
                    if (pwToUse != null && pwToUse.isNotEmpty()) SessionPasswords.put(file, pwToUse)
                    ArchiveEngine.walk(file, pwToUse) { entry, openStream ->
                        if (checkCancel()) throw IOException("Dibatalkan")
                        val dest = File(outDir, entry.path.trimStart('/'))
                        if (!inside(dest, outDir)) throw SecurityException("Path arsip tidak aman: ${entry.path}")
                        if (entry.isDir) {
                            dest.mkdirs()
                        } else {
                            dest.parentFile?.mkdirs()
                            openStream().use { ins ->
                                java.io.FileOutputStream(dest).use { fos ->
                                    ins.copyTo(fos, 64 * 1024)
                                }
                            }
                            doneCount++
                            val pct = ((doneCount * 100) / filesTotal).coerceIn(1, 99)
                            update(pct, entry.path.substringAfterLast('/'), pct / 100f)
                        }
                    }
                } else {
                    extractZip(file, "", outDir)
                }
                update(100, "Selesai", 1f)
                withContext(Dispatchers.Main) {
                    toast("Selesai diekstrak ke ${outDir.name}")
                    refresh()
                }
            } catch (e: Throwable) {
                if (ArchiveEngine.isPasswordRequiredError(e)) {
                    withContext(Dispatchers.Main) {
                        _ui.update {
                            it.copy(
                                modal = ActiveModal.ArchivePasswordPrompt(
                                    paneIdx = paneIdx,
                                    archive = file,
                                    errorHint = "Password diperlukan atau salah",
                                ),
                            )
                        }
                    }
                } else {
                    val cancelled = checkCancel() || e is kotlinx.coroutines.CancellationException
                    if (!cancelled) {
                        val report = com.nexfm.dest.OpReport(
                            operation = "Ekstrak",
                            source = file.absolutePath,
                            destination = outDir.absolutePath,
                            ok = doneCount,
                            failed = listOf("${file.name}: ${e.message ?: "error"}"),
                        )
                        withContext(Dispatchers.Main) {
                            onNotifyFailure?.invoke(report)
                            toast("Gagal ekstrak: ${e.message ?: "error"}")
                        }
                    }
                }
                throw e
            } finally {
                pwToUse?.fill('\u0000')
            }
        }
        toast("Ekstraksi dijalankan di latar belakang")
    }

    fun showOpenWithDialog(file: File) {
        _ui.update { it.copy(modal = ActiveModal.OpenWithChoice(file)) }
    }

    fun openParentInNewTabOrOtherPane(file: File) {
        val parent = file.parentFile ?: return
        addNewTab(PaneKind.FOLDER, parent)
    }

    fun extractArchiveHere(paneIdx: Int, file: File) {
        val parent = file.parentFile ?: panes[paneIdx].dir
        val lower = file.name.lowercase(java.util.Locale.ROOT)
        dismissModal()
        clearSelection(paneIdx)
        val baseName = when {
            lower.endsWith(".tar.gz") -> file.name.dropLast(7)
            lower.endsWith(".tar.bz2") -> file.name.dropLast(8)
            lower.endsWith(".tar.xz") -> file.name.dropLast(7)
            lower.endsWith(".tgz") -> file.name.dropLast(4)
            else -> file.nameWithoutExtension.ifEmpty { "${file.name}_extract" }
        }
        when {
            Ops.isZip(file.name) -> {
                val out = unique(File(parent, baseName))
                runJob("Mengekstrak ${file.name}") { extractZip(file, "", out) }
            }
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> {
                val out = unique(File(parent, baseName))
                runJob("Mengekstrak ${file.name}") {
                    file.inputStream().buffered().use { raw ->
                        java.util.zip.GZIPInputStream(raw).use { gz ->
                            extractTarStream(gz, out)
                        }
                    }
                }
            }
            lower.endsWith(".tar") -> {
                val out = unique(File(parent, baseName))
                runJob("Mengekstrak ${file.name}") {
                    file.inputStream().buffered().use { raw ->
                        extractTarStream(raw, out)
                    }
                }
            }
            lower.endsWith(".gz") -> {
                val targetName = file.name.dropLast(3).ifEmpty { "${file.name}_out" }
                val out = unique(File(parent, targetName))
                runJob("Mengekstrak ${file.name}") {
                    file.inputStream().buffered().use { raw ->
                        java.util.zip.GZIPInputStream(raw).use { gz ->
                            writeStream(gz, out)
                        }
                    }
                }
            }
            else -> toast("Ekstraksi bawaan belum mendukung format ${displayArchiveExtension(file.name)}")
        }
    }

    /** Ekstraksi TAR ringan (POSIX/ustar) tanpa library tambahan, dilengkapi proteksi Zip Slip. */
    private fun extractTarStream(input: java.io.InputStream, outDir: File) {
        saf.mkdir(outDir)
        val header = ByteArray(512)
        val buffer = ByteArray(8192)
        while (true) {
            if (cancelFlag.get()) throw IOException("Dibatalkan")
            val read = readFully(input, header)
            if (read <= 0 || header.all { it == 0.toByte() }) break
            val rawName = header.copyOfRange(0, 100).takeWhile { it != 0.toByte() }.toByteArray().toString(Charsets.UTF_8).trim()
            val prefix = header.copyOfRange(345, 500).takeWhile { it != 0.toByte() }.toByteArray().toString(Charsets.UTF_8).trim()
            val fullName = if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
            val sizeStr = header.copyOfRange(124, 136).takeWhile { it != 0.toByte() && it != ' '.code.toByte() }.toByteArray().toString(Charsets.US_ASCII).trim()
            val size = sizeStr.toLongOrNull(8) ?: 0L
            val typeFlag = header[156].toInt().toChar()

            val target = File(outDir, fullName)
            if (fullName.isNotEmpty() && !inside(target, outDir)) {
                throw IOException("Arsip berbahaya: path keluar folder")
            }
            if (typeFlag == '5' || fullName.endsWith("/")) {
                if (fullName.isNotEmpty()) saf.mkdir(target)
            } else if ((typeFlag == '0' || typeFlag == '\u0000') && fullName.isNotEmpty()) {
                target.parentFile?.let { if (!it.exists()) saf.mkdir(it) }
                java.io.FileOutputStream(target).use { fos ->
                    var remaining = size
                    while (remaining > 0L) {
                        if (cancelFlag.get()) throw IOException("Dibatalkan")
                        val chunk = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        if (chunk <= 0) break
                        fos.write(buffer, 0, chunk)
                        remaining -= chunk
                    }
                }
            } else {
                var remaining = size
                while (remaining > 0L) {
                    val skipped = input.skip(remaining)
                    if (skipped <= 0L) {
                        if (input.read() < 0) break else remaining--
                    } else remaining -= skipped
                }
            }
            val pad = ((512L - (size % 512L)) % 512L)
            var remPad = pad
            while (remPad > 0L) {
                val skipped = input.skip(remPad)
                if (skipped <= 0L) {
                    if (input.read() < 0) break else remPad--
                } else remPad -= skipped
            }
        }
    }

    private fun readFully(input: java.io.InputStream, buf: ByteArray): Int {
        var total = 0
        while (total < buf.size) {
            val n = input.read(buf, total, buf.size - total)
            if (n < 0) return if (total == 0) -1 else total
            total += n
        }
        return total
    }

    fun computeProperties(paneIdx: Int, files: List<File>) {
        dismissModal()
        clearSelection(paneIdx)
        propJob?.cancel()
        cancelFlag.set(false)
        val first = files[0]
        val isSingleFile = files.size == 1 && !first.isDirectory
        val sdf = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm:ss", java.util.Locale.getDefault())
        val baseSummary = buildList {
            if (isSingleFile) {
                add("Nama" to first.name)
                add("Jenis" to FastEngine.readFileMagicAndType(first))
                add("Izin" to FastEngine.formatPerms(first))
                add("Diubah" to sdf.format(java.util.Date(first.lastModified())))
            } else {
                add("Dipilih" to if (files.size == 1) first.name else "${files.size} item")
                if (files.size == 1) {
                    add("Izin" to FastEngine.formatPerms(first))
                    add("Diubah" to sdf.format(java.util.Date(first.lastModified())))
                }
                add("Induk" to (first.parent ?: "/"))
            }
        }

        _ui.update {
            it.copy(
                modal = ActiveModal.Properties(
                    title = if (isSingleFile) first.name else "Properti (${files.size} item)",
                    path = if (files.size == 1) first.path else (first.parent ?: "/"),
                    summary = baseSummary,
                    counting = true,
                    totalBytes = if (isSingleFile) maxOf(0L, first.length()) else 0L,
                    fileCount = if (isSingleFile) 1 else 0,
                    folderCount = 0,
                ),
            )
        }

        propJob = viewModelScope.launch(Dispatchers.IO) {
            if (isSingleFile) {
                val crc = CRC32()
                val md5 = MessageDigest.getInstance("MD5")
                val sha1 = MessageDigest.getInstance("SHA-1")
                val sha256 = MessageDigest.getInstance("SHA-256")
                runCatching {
                    saf.openInput(first).use { inp ->
                        val buf = ByteArray(262144)
                        while (isActive) {
                            val n = inp.read(buf)
                            if (n <= 0) break
                            crc.update(buf, 0, n)
                            md5.update(buf, 0, n)
                            sha1.update(buf, 0, n)
                            sha256.update(buf, 0, n)
                        }
                    }
                }
                fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it.toInt() and 255) }
                val hashes = listOf(
                    "CRC32" to "%08x".format(crc.value),
                    "MD5" to hex(md5.digest()),
                    "SHA-1" to hex(sha1.digest()),
                    "SHA-256" to hex(sha256.digest()),
                )
                withContext(Dispatchers.Main) {
                    _ui.update { st ->
                        val cur = st.modal as? ActiveModal.Properties ?: return@update st
                        st.copy(modal = cur.copy(hashes = hashes, counting = false))
                    }
                }
            } else {
                val finalStats = runCatching {
                    FastEngine.measureParallel(files, cancelFlag) { st ->
                        _ui.update { uiSt ->
                            val cur = uiSt.modal as? ActiveModal.Properties ?: return@update uiSt
                            uiSt.copy(
                                modal = cur.copy(
                                    totalBytes = st.bytes,
                                    fileCount = st.files,
                                    folderCount = st.folders,
                                    counting = true,
                                ),
                            )
                        }
                    }
                }.getOrNull()
                withContext(Dispatchers.Main) {
                    _ui.update { st ->
                        val cur = st.modal as? ActiveModal.Properties ?: return@update st
                        st.copy(
                            modal = cur.copy(
                                totalBytes = finalStats?.bytes ?: cur.totalBytes,
                                fileCount = finalStats?.files ?: cur.fileCount,
                                folderCount = finalStats?.folders ?: cur.folderCount,
                                counting = false,
                            ),
                        )
                    }
                }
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
            val res = com.nexfm.engine.FileOpsEngine.delete(files)
            if (res.failed.isNotEmpty()) {
                val report = com.nexfm.dest.OpReport(
                    operation = "Hapus Permanen",
                    source = if (files.size == 1) files.first().name else "${files.size} item",
                    destination = files.firstOrNull()?.parent ?: "/",
                    ok = res.ok,
                    failed = res.failed,
                )
                activeTaskQueueId?.let { tid ->
                    TaskQueueManager.finishExternal(tid, failedItems = res.failed)
                }
                withContext(Dispatchers.Main) {
                    onNotifyFailure?.invoke(report)
                }
            }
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
        val total = files.size.coerceAtLeast(1)
        for ((idx, f) in files.withIndex()) {
            if (cancelFlag.get()) break
            updateBusy(
                BusyState(
                    title = "Memindahkan ke sampah",
                    currentItem = f.name,
                    doneItems = idx,
                    totalItems = total,
                ),
            )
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
            updateBusy(
                BusyState(
                    title = "Memindahkan ke sampah",
                    currentItem = f.name,
                    doneItems = idx + 1,
                    totalItems = total,
                ),
            )
        }
        if (fail > 0) throw IOException("$fail item tidak bisa dipindah ke sampah (tidak dihapus)")
    }

    fun openTrash() {
        dismissModal()
        val existing = panes.indexOfFirst { it.kind == PaneKind.TRASH }
        if (existing >= 0) {
            panes[existing].trashBrowseDir = null
            panes[existing].sel.clear()
            panes[existing].anchor = null
            panes[existing].rangeWaiting = false
            panes[existing].lastSwipedIndex = null
            activeIdx = existing
            emit()
            load(existing)
            return
        }
        val def = defaultHomeDir()
        panes.add(
            PaneData(
                id = "trash",
                title = "Sampah",
                kind = PaneKind.TRASH,
                dir = def,
                homeDir = def,
                closable = true,
            ),
        )
        activeIdx = panes.lastIndex
        saveTabsState()
        emit()
        load(activeIdx)
    }

    fun restoreTrashItems(paneIdx: Int, items: List<FileItem>) {
        val trashItems = items.filter { it.trashSlot != null && it.file != null && it.trashOrigin != null }
        if (trashItems.isEmpty()) return
        dismissModal()
        clearSelection(paneIdx)
        runJob("Memulihkan") {
            val total = trashItems.size.coerceAtLeast(1)
            for ((idx, item) in trashItems.withIndex()) {
                if (cancelFlag.get()) throw IOException("Dibatalkan")
                updateBusy(
                    BusyState(
                        title = "Memulihkan dari sampah",
                        currentItem = item.name,
                        doneItems = idx,
                        totalItems = total,
                    ),
                )
                val origin = File(item.trashOrigin!!)
                origin.parentFile?.mkdirs()
                val dst = unique(origin)
                val src = item.file!!
                if (!src.renameTo(dst)) {
                    if (src.isDirectory) {
                        val dirs = ArrayList<File>()
                        val tasks = ArrayList<FastEngine.CopyTask>()
                        FastEngine.collectCopyPlan(
                            src, dst, saf, cancelFlag, dirs, tasks,
                            { _, _, _ -> }, AtomicLong(), AtomicInteger(), AtomicInteger(),
                        )
                        dirs.forEach { saf.mkdir(it) }
                        tasks.forEach { FastEngine.copySingleFileFast(it.src, it.dst, saf, cancelFlag) {} }
                        removeRecursive(src)
                    } else {
                        FastEngine.copySingleFileFast(src, dst, saf, cancelFlag) {}
                        removeRecursive(src)
                    }
                }
                removeRecursive(item.trashSlot!!)
                updateBusy(
                    BusyState(
                        title = "Memulihkan dari sampah",
                        currentItem = item.name,
                        doneItems = idx + 1,
                        totalItems = total,
                    ),
                )
            }
        }
    }

    fun moveOutOfTrash(paneIdx: Int, items: List<FileItem>) {
        val trashItems = items.filter { it.trashSlot != null && it.file != null }
        if (trashItems.isEmpty()) return
        val dstDir = panes[oppositeIdx(paneIdx)].dir
        dismissModal()
        clearSelection(paneIdx)
        runJob("Memindahkan keluar") {
            val total = trashItems.size.coerceAtLeast(1)
            for ((idx, item) in trashItems.withIndex()) {
                if (cancelFlag.get()) throw IOException("Dibatalkan")
                updateBusy(
                    BusyState(
                        title = "Memindahkan keluar",
                        currentItem = item.name,
                        doneItems = idx,
                        totalItems = total,
                    ),
                )
                val src = item.file!!
                val dst = unique(File(dstDir, src.name))
                if (!src.renameTo(dst)) {
                    if (src.isDirectory) {
                        val dirs = ArrayList<File>()
                        val tasks = ArrayList<FastEngine.CopyTask>()
                        FastEngine.collectCopyPlan(
                            src, dst, saf, cancelFlag, dirs, tasks,
                            { _, _, _ -> }, AtomicLong(), AtomicInteger(), AtomicInteger(),
                        )
                        dirs.forEach { saf.mkdir(it) }
                        tasks.forEach { FastEngine.copySingleFileFast(it.src, it.dst, saf, cancelFlag) {} }
                        removeRecursive(src)
                    } else {
                        FastEngine.copySingleFileFast(src, dst, saf, cancelFlag) {}
                        removeRecursive(src)
                    }
                }
                removeRecursive(item.trashSlot!!)
                updateBusy(
                    BusyState(
                        title = "Memindahkan keluar",
                        currentItem = item.name,
                        doneItems = idx + 1,
                        totalItems = total,
                    ),
                )
            }
        }
    }

    fun promptDeleteTrash(paneIdx: Int, items: List<FileItem>) {
        clearSelection(paneIdx)
        val targets = items.mapNotNull { it.trashSlot ?: it.file }
        if (targets.isEmpty()) return
        _ui.update {
            it.copy(
                modal = ActiveModal.ConfirmDialog(
                    title = "Hapus permanen?",
                    message = "Hapus permanen ${targets.size} item dari Tempat Sampah?",
                    confirmLabel = "Hapus Permanen",
                ) { erasePermanent(targets) },
            )
        }
    }

    fun emptyTrash(paneIdx: Int = activeIdx) {
        val slots = mutableListOf<File>()
        for (v in volumes()) {
            File(v, TRASH).listFiles()?.let { slots.addAll(it) }
        }
        if (slots.isEmpty()) {
            toast("Tempat sampah sudah kosong")
            return
        }
        clearSelection(paneIdx)
        _ui.update {
            it.copy(
                modal = ActiveModal.ConfirmDialog(
                    title = "Kosongkan Tempat Sampah?",
                    message = "Hapus permanen semua (${slots.size}) item di Tempat Sampah?",
                    confirmLabel = "Kosongkan",
                ) { erasePermanent(slots) },
            )
        }
    }

    fun computeTrashProperties(paneIdx: Int, items: List<FileItem>) {
        val files = items.mapNotNull { it.file }
        if (files.isEmpty()) return
        computeProperties(paneIdx, files)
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
        val p = panes.getOrNull(activeIdx)
        if (p?.zip != null) {
            toast("Keluar dari ZIP dulu")
            return
        }
        sizeAnalyzeJob?.cancel()
        cancelFlag.set(false)
        dismissModal()
        val children = dir.listFiles()?.toList()
        if (children == null) {
            toast("Tidak bisa membaca folder")
            return
        }
        if (children.isEmpty()) {
            _ui.update {
                it.copy(
                    modal = ActiveModal.FolderSizes(
                        dir = dir,
                        entries = emptyList(),
                        totalBytes = 0L,
                        calculating = false,
                        doneEntries = 0,
                        totalEntries = 0,
                    ),
                )
            }
            return
        }
        _ui.update {
            it.copy(
                busy = BusyState(
                    title = "Menghitung ukuran…",
                    currentItem = children.first().name,
                    doneItems = 0,
                    totalItems = children.size,
                    progressOverride = 0f,
                    detailText = "0 / ${children.size} item • sedang memindai: ${children.first().name}",
                ),
            )
        }
        sizeAnalyzeJob = viewModelScope.launch(Dispatchers.IO) {
            var cancelled = false
            val entries = runCatching {
                FastEngine.analyzeEntriesParallel(children, cancelFlag) { _, done, total, currentName ->
                    val frac = if (total > 0) (done.toFloat() / total).coerceIn(0f, 0.99f) else 0f
                    updateBusy(
                        BusyState(
                            title = "Menghitung ukuran…",
                            currentItem = currentName,
                            doneItems = done,
                            totalItems = total,
                            progressOverride = frac,
                            detailText = "$done / $total item • sedang memindai: $currentName",
                        ),
                    )
                }
            }.getOrElse {
                cancelled = cancelFlag.get()
                emptyList()
            }
            val sum = entries.sumOf { it.bytes }
            withContext(Dispatchers.Main) {
                _ui.update { it.copy(busy = null) }
                if (cancelled) {
                    toast("Dibatalkan")
                    return@withContext
                }
                _ui.update {
                    it.copy(
                        modal = ActiveModal.FolderSizes(
                            dir = dir,
                            entries = entries,
                            totalBytes = sum,
                            calculating = false,
                            doneEntries = entries.size,
                            totalEntries = children.size,
                        ),
                    )
                }
            }
        }
    }

    fun scanJunk(root: File = panes[activeIdx].dir) {
        if (panes[activeIdx].zip != null) {
            toast("Keluar dari ZIP dulu")
            return
        }
        dismissModal()
        runJob("Memindai sampah & duplikat") {
            val found = LinkedHashMap<File, String>()
            val bySize = HashMap<Long, MutableList<File>>()
            val topChildren = root.listFiles()?.toList().orEmpty()
            val topTotal = topChildren.size.coerceAtLeast(1)
            for ((idx, f) in topChildren.withIndex()) {
                if (cancelFlag.get()) throw IOException("Dibatalkan")
                updateBusy(
                    BusyState(
                        title = "Memindai sampah & duplikat",
                        currentItem = f.name,
                        doneItems = idx,
                        totalItems = topTotal,
                        progressOverride = ((idx.toFloat() / topTotal) * 0.72f).coerceIn(0f, 0.72f),
                        detailText = "${idx + 1} / $topTotal item • memindai: ${f.name}",
                    ),
                )
                val n = f.name.lowercase()
                if (n == TRASH.lowercase() || canonical(f).isEmpty()) continue
                if (f.isDirectory) {
                    if (f.path.endsWith("/Android")) continue
                    val c = f.list()
                    if (c != null && c.isEmpty()) found[f] = "Folder kosong"
                    else walkJunk(f, n == "cache" || n == ".cache" || n == ".thumbnails", found, bySize)
                } else if (n.endsWith(".tmp") || n.endsWith(".log")) {
                    found[f] = "File .${ext(n)}"
                } else if (f.length() > 0) {
                    bySize.getOrPut(f.length()) { mutableListOf() }.add(f)
                }
            }
            val dupCandidates = bySize.values.filter { it.size >= 2 }
            val dupTotal = dupCandidates.sumOf { it.size }.coerceAtLeast(1)
            var dupDone = 0
            for (same in dupCandidates) {
                val first = HashMap<String, File>()
                same.sort()
                for (f in same) {
                    if (cancelFlag.get()) throw IOException("Dibatalkan")
                    val frac = 0.72f + (dupDone.toFloat() / dupTotal) * 0.28f
                    updateBusy(
                        BusyState(
                            title = "Memeriksa file duplikat",
                            currentItem = f.name,
                            doneItems = dupDone,
                            totalItems = dupTotal,
                            progressOverride = frac.coerceIn(0.72f, 0.99f),
                            detailText = "Hash MD5: ${f.name}",
                        ),
                    )
                    val h = md5(f)
                    dupDone++
                    if (h != null) {
                        val prev = first.putIfAbsent(h, f)
                        if (prev != null) found[f] = "Duplikat dari ${prev.name}"
                    }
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
    private fun updateBusy(state: BusyState) {
        _ui.update { if (it.busy != null) it.copy(busy = state) else it }
        val tid = activeTaskQueueId
        if (tid != null) {
            val prog = when {
                state.progressOverride != null -> state.progressOverride.coerceIn(0f, 1f)
                !state.countingPhase && state.totalBytes > 0L -> (state.doneBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
                !state.countingPhase && state.totalItems > 0 -> (state.doneItems.toFloat() / state.totalItems.toFloat()).coerceIn(0f, 1f)
                else -> 0.05f
            }
            val speedStr = if (state.speedBps > 0L) "${Formatter.formatShortFileSize(ctx, state.speedBps)}/d" else ""
            val etaStr = if (state.etaSeconds >= 0L) "Sisa ${state.etaSeconds}d" else ""
            TaskQueueManager.updateExternal(
                taskId = tid,
                done = state.doneItems,
                total = state.totalItems,
                current = state.detailText.ifEmpty { state.currentItem },
                prog = prog,
                speed = speedStr,
                eta = etaStr,
            )
        }
    }

    private fun runJob(
        label: String,
        onPermissionError: ((Throwable) -> Boolean)? = null,
        block: suspend () -> Unit,
    ) {
        cancelFlag.set(false)
        busyMinimized = false
        val lower = label.lowercase(java.util.Locale.ROOT)
        val kind = when {
            lower.contains("salin") || lower.contains("copy") -> TaskKind.COPY
            lower.contains("pindah") || lower.contains("move") -> TaskKind.MOVE
            lower.contains("hapus") || lower.contains("sampah") -> TaskKind.DELETE
            lower.contains("ekstrak") -> TaskKind.EXTRACT
            else -> TaskKind.COMPRESS
        }
        val taskEntry = TaskQueueManager.registerExternal(
            kind = kind,
            title = label,
            canPause = false,
            onCancel = { cancelBusy() },
        )
        activeTaskQueueId = taskEntry.id
        AppLog.i("FileOp", "Mulai: $label")
        _ui.update { it.copy(busy = BusyState(title = label), busyMinimized = false) }
        activeOpJob = viewModelScope.launch(Dispatchers.IO) {
            var error: String? = null
            var caughtError: Throwable? = null
            var wasCancelled = false
            try {
                block()
                AppLog.i("FileOp", "Selesai: $label")
            } catch (_: kotlinx.coroutines.CancellationException) {
                wasCancelled = true
                error = "Dibatalkan"
                AppLog.w("FileOp", "Dibatalkan: $label")
            } catch (e: Exception) {
                wasCancelled = cancelFlag.get()
                caughtError = e
                error = if (wasCancelled) "Dibatalkan" else e.message ?: e.toString()
                if (!wasCancelled) {
                    AppLog.e("FileOp", "Gagal: $label -> $error", e)
                } else {
                    AppLog.w("FileOp", "Dibatalkan: $label")
                }
            }
            val alreadyFailed = TaskQueueManager.tasks.firstOrNull { it.id == taskEntry.id }?.failedItems.orEmpty()
            TaskQueueManager.finishExternal(
                taskId = taskEntry.id,
                cancelled = wasCancelled,
                error = error,
                failedItems = alreadyFailed,
            )
            if (activeTaskQueueId == taskEntry.id) activeTaskQueueId = null
            withContext(Dispatchers.Main) {
                busyMinimized = false
                _ui.update { it.copy(busy = null, busyMinimized = false) }
                if (error != null) {
                    if (wasCancelled) {
                        toast(error)
                    } else {
                        val handled = caughtError != null &&
                            saf.isPermissionError(caughtError) &&
                            onPermissionError?.invoke(caughtError) == true
                        if (!handled) {
                            val report = com.nexfm.dest.OpReport(
                                operation = label,
                                source = label,
                                destination = "-",
                                ok = 0,
                                failed = listOf(error),
                            )
                            onNotifyFailure?.invoke(report)
                            _ui.update { it.copy(modal = ActiveModal.ErrorDialog("$label gagal", error)) }
                        }
                    }
                }
                refresh()
            }
        }
    }

    private fun writeStream(inp: InputStream, out: File) {
        FastEngine.copyStreamFast(inp, out, saf, cancelFlag)
    }

    private fun removeRecursive(f: File): Boolean {
        if (!f.exists()) return true
        val fs = f.listFiles()
        if (fs != null) {
            for (c in fs) {
                removeRecursive(c)
            }
        } else {
            saf.resolveDocument(f)?.let {
                runCatching { it.delete() }
                return true
            }
        }
        val ok = runCatching { saf.delete(f) }.getOrDefault(false)
        if (!ok && f.exists()) {
            // Coba hapus standar Java jika SAF gagal
            runCatching { f.delete() }
        }
        return true
    }

    private fun extractZip(zip: File, base: String, out: File) {
        ZipFile(zip).use { z ->
            val single = base.isNotEmpty() && !base.endsWith("/")
            val list = Collections.list(z.entries()).filter { e ->
                if (single) e.name == base else e.name.startsWith(base)
            }
            val totalBytes = list.sumOf { maxOf(0L, it.size) }
            val totalItems = list.count { !it.isDirectory }.coerceAtLeast(1)
            val doneBytes = AtomicLong(0L)
            var doneItems = 0
            val startMs = System.currentTimeMillis()
            var lastUiMs = 0L

            for (e in list) {
                if (cancelFlag.get()) throw IOException("Dibatalkan")
                val n = e.name
                val f = if (single) out else File(out, n.substring(base.length))
                if (!single && !inside(f, out)) throw IOException("ZIP berbahaya: path keluar folder")
                if (e.isDirectory) {
                    saf.mkdir(f)
                } else {
                    f.parentFile?.let { if (!it.exists()) saf.mkdir(it) }
                    z.getInputStream(e).use { inp ->
                        FastEngine.copyStreamFast(inp, f, saf, cancelFlag) { delta ->
                            val db = doneBytes.addAndGet(delta)
                            val now = System.currentTimeMillis()
                            if (now - lastUiMs >= 100L) {
                                lastUiMs = now
                                val elapsed = maxOf(1L, now - startMs)
                                val speed = (db * 1000L) / elapsed
                                val eta = if (speed > 0L && totalBytes > db) (totalBytes - db) / speed else -1L
                                updateBusy(
                                    BusyState(
                                        title = "Mengekstrak arsip",
                                        currentItem = f.name,
                                        doneBytes = db,
                                        totalBytes = totalBytes,
                                        doneItems = doneItems,
                                        totalItems = totalItems,
                                        speedBps = speed,
                                        etaSeconds = eta,
                                    ),
                                )
                            }
                        }
                    }
                    doneItems++
                }
            }
        }
    }

    private fun addToZip(z: ZipOutputStream, f: File, name: String) {
        addToZipWithProgress(z, f, name) { _, _, _ -> }
    }

    private fun addToZipWithProgress(
        z: ZipOutputStream,
        f: File,
        name: String,
        onChunk: (name: String, deltaBytes: Long, fileDone: Boolean) -> Unit,
    ) {
        if (cancelFlag.get()) throw IOException("Dibatalkan")
        if (f.isDirectory) {
            val fs = f.listFiles() ?: throw IOException("Tidak bisa membaca $name")
            z.putNextEntry(ZipEntry("$name/"))
            for (c in fs) addToZipWithProgress(z, c, "$name/${c.name}", onChunk)
        } else {
            z.putNextEntry(ZipEntry(name))
            saf.openInput(f).use { inp ->
                val buf = ByteArray(262144)
                while (true) {
                    val n = inp.read(buf)
                    if (n <= 0) break
                    if (cancelFlag.get()) throw IOException("Dibatalkan")
                    z.write(buf, 0, n)
                    onChunk(f.name, n.toLong(), false)
                }
            }
            onChunk(f.name, 0L, true)
        }
    }
}
