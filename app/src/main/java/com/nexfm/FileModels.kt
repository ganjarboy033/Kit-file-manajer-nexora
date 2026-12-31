package com.nexfm

import com.nexfm.archive.CreateOptions
import com.nexfm.archive.TestReport
import java.io.File

data class FileItem(
    val name: String,
    val entry: String = "",
    val file: File? = null,
    val dir: Boolean = false,
    val size: Long = 0L,
    val time: Long = 0L,
    val compressedSize: Long = -1L,
    val childCount: Int = -1,
    val trashSlot: File? = null,
    val trashOrigin: String? = null,
) {
    val key: String
        get() = when {
            trashSlot != null -> trashSlot.path
            entry.isNotEmpty() && file != null -> "${file.path}::$entry"
            else -> file?.path ?: entry
        }
}

enum class PaneKind { FOLDER, TRASH, SEARCH }

data class ZipNode(
    val name: String,
    val size: Long,
    val compressedSize: Long,
    val time: Long,
    val isDir: Boolean,
    val method: Int,
)

data class Loc(
    val dir: File,
    val zip: File? = null,
    val prefix: String = "",
)

data class PaneUi(
    val id: String,
    val index: Int,
    val title: String,
    val kind: PaneKind = PaneKind.FOLDER,
    val closable: Boolean = false,
    val dir: File,
    val zip: File?,
    val prefix: String,
    val filter: String,
    val items: List<FileItem>,
    val sel: Set<String>,
    val anchor: String?,
    val folders: Int,
    val files: Int,
    val usedText: String,
    val freeText: String,
    val totalText: String,
    val usedExactText: String = usedText,
    val totalExactText: String = totalText,
    val canBack: Boolean,
    val canFwd: Boolean,
    val loading: Boolean = false,
    val homePath: String = "",
    val isSearchTab: Boolean = false,
    val searchResults: List<FileItem> = emptyList(),
    val searchQuery: String = "",
    val searchRoot: File? = null,
    val isExpandedSearch: Boolean = false,
)

enum class SearchScope(val label: String) {
    FOLDER("Folder ini"),
    STORAGE("Penyimpanan"),
    ROOT("Akar sistem (/)"),
}

enum class HistoryKind { FOLDER, ARCHIVE, SEARCH }

data class HistoryEntry(
    val kind: HistoryKind,
    val title: String,
    val path: String,
    val query: String = "",
    val timestamp: Long = System.currentTimeMillis(),
)

data class BookmarkGroup(
    val id: String,
    val name: String,
    val paths: List<String> = emptyList(),
)

data class HighlightTarget(
    val paneIdx: Int,
    val itemKey: String,
    val token: Long,
)

data class UiDensityConfig(
    val compactMode: Boolean = false,
    val superCompactMode: Boolean = false,
    val autoHideBars: Boolean = true,
    val rowTextSp: Float = 12.5f,
    val rowPaddingDp: Int = 7,
    val showFolderCounts: Boolean = false,
)

data class FeatureSettings(
    val showDirInfo: Boolean = true,
    val saveSearchHistory: Boolean = true,
    val wildcardSearch: Boolean = true,
    val debugLoggingEnabled: Boolean = true,
    val autoRgbHighlight: Boolean = true,
    val compactUiMaster: Boolean = false,
    val compactDrawer: Boolean = false,
    val compactMenusPopups: Boolean = false,
    val compactDialogsSheets: Boolean = false,
    val compactTopBarTabs: Boolean = false,
    val compactBottomBatchTools: Boolean = false,
    val compactSettingsList: Boolean = false,
)

data class BusyState(
    val title: String,
    val currentItem: String = "",
    val doneBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val doneItems: Int = 0,
    val totalItems: Int = 0,
    val speedBps: Long = 0L,
    val etaSeconds: Long = -1L,
    val countingPhase: Boolean = false,
    val scannedFolders: Int = 0,
    val scannedFiles: Int = 0,
    val progressOverride: Float? = null,
    val detailText: String = "",
)

data class MultiRenamePreviewItem(
    val file: File,
    val oldName: String,
    val newName: String,
    val error: String? = null,
)

data class TrashEntry(val slot: File, val data: File, val origin: String)
data class SizeEntry(val file: File, val bytes: Long, val files: Int = 0, val folders: Int = 0)
data class JunkEntry(val file: File, val reason: String)

sealed interface ActiveModal {
    data object None : ActiveModal
    data class ActionSheet(val paneIdx: Int, val items: List<FileItem>) : ActiveModal
    data class ApkChoice(val paneIdx: Int, val file: File) : ActiveModal
    data class ScriptChoice(val file: File) : ActiveModal
    data class OpenWithChoice(val file: File) : ActiveModal
    data class UniversalReader(val file: File, val initialTab: Int = 0) : ActiveModal
    data class CreateMenu(val dir: File) : ActiveModal
    data class InputPrompt(
        val title: String,
        val initial: String,
        val hint: String = "",
        val allowPath: Boolean = false,
        val onOk: (String) -> Unit,
    ) : ActiveModal
    data class MultiRename(val files: List<File>) : ActiveModal
    data class Properties(
        val title: String,
        val path: String,
        val summary: List<Pair<String, String>>,
        val hashes: List<Pair<String, String>> = emptyList(),
        val counting: Boolean = false,
        val totalBytes: Long = 0L,
        val fileCount: Int = 0,
        val folderCount: Int = 0,
    ) : ActiveModal
    data object SortMenu : ActiveModal
    data object MainMenu : ActiveModal
    data object ToolsMenu : ActiveModal
    data object FontSettings : ActiveModal
    data object FeatureSettingsModal : ActiveModal
    data class ErrorDialog(val title: String, val message: String) : ActiveModal
    data class RecentDialog(val paths: List<String>) : ActiveModal
    data class SearchPrompt(
        val dir: File,
        val storageRoot: File,
        val initialFilter: String = "",
        val isZip: Boolean = false,
        val defaultHidden: Boolean = false,
    ) : ActiveModal
    data class SearchResults(
        val root: File,
        val query: String,
        val hits: List<FileItem>,
        val scanning: Boolean,
        val scannedDirs: Int = 0,
        val progress: Float = if (scanning) 0f else 1f,
        val isFullscreen: Boolean = false,
    ) : ActiveModal
    data class FolderSizes(
        val dir: File,
        val entries: List<SizeEntry>,
        val totalBytes: Long = 0L,
        val calculating: Boolean = false,
        val doneEntries: Int = 0,
        val totalEntries: Int = 0,
    ) : ActiveModal
    data class JunkResults(val root: File, val entries: List<JunkEntry>) : ActiveModal
    data class PlacesDialog(val volumes: List<String>, val bookmarks: List<String>) : ActiveModal
    data class DeleteDialog(val files: List<File>, val inBin: Boolean) : ActiveModal
    data class ConfirmDialog(
        val title: String,
        val message: String,
        val confirmLabel: String = "Ya",
        val onConfirm: () -> Unit,
    ) : ActiveModal
    data class CreateArchive(val sources: List<File>, val outDir: File, val thisPaneDir: File? = null) : ActiveModal
    data class ExtractArchive(val paneIdx: Int, val file: File, val initialOutDir: File, val thisPaneDir: File? = null) : ActiveModal
    data class ConflictPrompt(
        val operation: String,
        val destDir: File,
        val conflictNames: List<String>,
        val onChoice: (com.nexfm.engine.Conflict) -> Unit,
    ) : ActiveModal
    data class PickDestForTransfer(
        val paneIdx: Int,
        val files: List<File>,
        val move: Boolean,
        val thisPaneDir: File,
        val otherPaneDir: File,
    ) : ActiveModal
    data class ArchiveOversizeConfirm(val options: CreateOptions, val oversize: List<File>) : ActiveModal
    data class ArchiveTestReport(val report: TestReport) : ActiveModal
    data class ArchivePasswordPrompt(val paneIdx: Int, val archive: File, val errorHint: String? = null) : ActiveModal
    data class ArchivePreview(val title: String, val bytes: ByteArray, val isImage: Boolean) : ActiveModal
    data object About : ActiveModal
    data object IconSwitcher : ActiveModal
    data class AxmlViewer(val file: File) : ActiveModal
    data class VideoStabilizer(val file: File) : ActiveModal
    data class StorageRecovery(
        val operation: String,
        val targetDir: File,
        val detailMessage: String,
        val thisPaneDir: File,
        val otherPaneDir: File,
        val onRetrySameDir: () -> Unit,
        val onPickOtherDest: (File) -> Unit,
    ) : ActiveModal
    data class ApkSuite(val file: File, val initialTab: Int = 0) : ActiveModal
    data class DexExplorer(val file: File) : ActiveModal
    data class ArscEditor(val file: File) : ActiveModal
    data class DiffViewer(val leftFile: File, val rightFile: File? = null) : ActiveModal
    data object NetworkClient : ActiveModal
    data object HttpServer : ActiveModal
    data class CommandShell(val scriptFile: File? = null) : ActiveModal
    data class SqliteViewer(val file: File) : ActiveModal
    data object ShizukuBrowser : ActiveModal
    data object InstalledApps : ActiveModal
    data class OtaPayload(val file: File) : ActiveModal
    data object LanTransfer : ActiveModal
}

data class OpsUi(
    val panes: List<PaneUi>,
    val activePane: Int = 0,
    val hidden: Boolean = false,
    val sort: Int = 0,
    val globalFilter: String = "",
    val busy: BusyState? = null,
    val modal: ActiveModal = ActiveModal.None,
    val toast: String? = null,
    val hasPermission: Boolean = true,
    val volumes: List<StorageVolumeInfo> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val bookmarks: List<String> = emptyList(),
    val bookmarkGroups: List<BookmarkGroup> = emptyList(),
    val historySheetHeightDp: Int = 380,
    val lastSearch: ActiveModal.SearchResults? = null,
    val highlightTarget: HighlightTarget? = null,
    val densityConfig: UiDensityConfig = UiDensityConfig(),
    val featureSettings: FeatureSettings = FeatureSettings(),
    val searchHistory: List<String> = emptyList(),
    val fullScreen: Boolean = false,
    val mrPatternHistory: List<String> = emptyList(),
    val mrFindHistory: List<String> = emptyList(),
    val mrReplaceHistory: List<String> = emptyList(),
    val busyMinimized: Boolean = false,
    val singlePaneIndex: Int? = null,
    val compareMode: Boolean = false,
    val quickFilter: String = "ALL",
)
