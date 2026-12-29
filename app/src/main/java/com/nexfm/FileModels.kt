package com.nexfm

import java.io.File

data class FileItem(
    val name: String,
    val entry: String = "",
    val file: File? = null,
    val dir: Boolean = false,
    val size: Long = 0L,
    val time: Long = 0L,
    val compressedSize: Long = -1L,
) {
    val key: String
        get() = if (entry.isNotEmpty() && file != null) "${file.path}::$entry" else file?.path ?: entry
}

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
    val index: Int,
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
    val canBack: Boolean,
    val canFwd: Boolean,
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

data class HighlightTarget(
    val paneIdx: Int,
    val itemKey: String,
    val token: Long,
)

data class UiDensityConfig(
    val compactMode: Boolean = false,
    val rowTextSp: Float = 12.5f,
    val rowPaddingDp: Int = 7,
)

data class TrashEntry(val slot: File, val data: File, val origin: String)
data class SizeEntry(val file: File, val bytes: Long)
data class JunkEntry(val file: File, val reason: String)

sealed interface ActiveModal {
    data object None : ActiveModal
    data class ActionSheet(val paneIdx: Int, val items: List<FileItem>) : ActiveModal
    data class ApkChoice(val paneIdx: Int, val file: File) : ActiveModal
    data class ScriptChoice(val file: File) : ActiveModal
    data class OpenWithChoice(val file: File) : ActiveModal
    data class CreateMenu(val dir: File) : ActiveModal
    data class InputPrompt(
        val title: String,
        val initial: String,
        val hint: String = "",
        val allowPath: Boolean = false,
        val onOk: (String) -> Unit,
    ) : ActiveModal
    data class MultiRename(val files: List<File>) : ActiveModal
    data class Properties(val title: String, val body: String) : ActiveModal
    data object SortMenu : ActiveModal
    data object MainMenu : ActiveModal
    data object ToolsMenu : ActiveModal
    data class TrashDialog(val entries: List<TrashEntry>) : ActiveModal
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
        val isFullscreen: Boolean = false,
    ) : ActiveModal
    data class FolderSizes(val dir: File, val entries: List<SizeEntry>) : ActiveModal
    data class JunkResults(val root: File, val entries: List<JunkEntry>) : ActiveModal
    data class PlacesDialog(val volumes: List<String>, val bookmarks: List<String>) : ActiveModal
    data class DeleteDialog(val files: List<File>, val inBin: Boolean) : ActiveModal
    data class ConfirmDialog(
        val title: String,
        val message: String,
        val confirmLabel: String = "Ya",
        val onConfirm: () -> Unit,
    ) : ActiveModal
}

data class OpsUi(
    val panes: List<PaneUi>,
    val activePane: Int = 0,
    val hidden: Boolean = false,
    val sort: Int = 0,
    val globalFilter: String = "",
    val busyLabel: String? = null,
    val modal: ActiveModal = ActiveModal.None,
    val toast: String? = null,
    val hasPermission: Boolean = true,
    val volumes: List<StorageVolumeInfo> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val bookmarks: List<String> = emptyList(),
    val lastSearch: ActiveModal.SearchResults? = null,
    val highlightTarget: HighlightTarget? = null,
    val densityConfig: UiDensityConfig = UiDensityConfig(),
)
