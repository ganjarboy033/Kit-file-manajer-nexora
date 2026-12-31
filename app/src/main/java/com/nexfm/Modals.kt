package com.nexfm

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Environment
import android.text.format.Formatter
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChromeReaderMode
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DensitySmall
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.East
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.SavedSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.West
import androidx.compose.material.icons.rounded.Wifi
import com.nexfm.mp.ApkSuiteModalContent
import com.nexfm.mp.ArscEditorModalContent
import com.nexfm.mp.CommandShellModalContent
import com.nexfm.mp.DexExplorerModalContent
import com.nexfm.mp.DiffViewerModalContent
import com.nexfm.mp.HttpServerModalContent
import com.nexfm.mp.InstalledAppsModalContent
import com.nexfm.mp.LanTransferModalContent
import com.nexfm.mp.NetworkClientModalContent
import com.nexfm.mp.OtaPayloadModalContent
import com.nexfm.mp.ShizukuDataModalContent
import com.nexfm.mp.SqliteViewerModalContent
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexfm.archive.ArchivePasswordDialog
import com.nexfm.archive.ArchivePreviewDialog
import com.nexfm.archive.ArchiveEngine
import com.nexfm.archive.CreateArchiveDialog
import com.nexfm.archive.ExtractArchiveDialog
import com.nexfm.archive.OversizeConfirmDialog
import com.nexfm.archive.SplitMode
import com.nexfm.archive.TestReportDialog
import com.nexfm.archive.nexoraArcStyle
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Videocam
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.components.pressable
import com.nexfm.ui.loaders.NxLoader
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.NxCompact
import com.nexfm.ui.theme.NxThemeStore
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun OpposingActionIcon(
    icon: ImageVector,
    toRight: Boolean,
    tint: Color,
    mirrorIcon: Boolean = false,
    iconSize: Dp = 18.dp,
) {
    val arrow = if (toRight) Icons.Rounded.East else Icons.Rounded.West
    val mainMod = if (!toRight && mirrorIcon) {
        Modifier.size(iconSize).graphicsLayer(scaleX = -1f)
    } else {
        Modifier.size(iconSize)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (!toRight) {
            Icon(arrow, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        }
        Icon(icon, contentDescription = null, tint = tint, modifier = mainMod)
        if (toRight) {
            Icon(arrow, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
fun BusyOverlay(
    state: BusyState,
    allowMinimize: Boolean = true,
    onMinimize: () -> Unit = {},
    onCancel: () -> Unit,
) {
    val t = Nx.tokens
    val dt = NxCompact.tokens.dialog
    val ctx = LocalContext.current
    val progress = when {
        state.progressOverride != null -> state.progressOverride.coerceIn(0f, 1f)
        !state.countingPhase && state.totalBytes > 0L -> (state.doneBytes.toFloat() / state.totalBytes.toFloat()).coerceIn(0f, 1f)
        !state.countingPhase && state.totalItems > 0 -> (state.doneItems.toFloat() / state.totalItems.toFloat()).coerceIn(0f, 1f)
        else -> 0f
    }
    val pct = (progress * 100f).roundToInt().coerceIn(0, 100)

    Box(
        Modifier.fillMaxSize().background(t.scrim.copy(alpha = 0.48f)),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(Modifier.fillMaxWidth().padding(dt.outerMargin), shape = RoundedCornerShape(dt.corner), strong = true) {
            Column(
                Modifier.padding(dt.pad),
                verticalArrangement = Arrangement.spacedBy(dt.spacing),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (dt.compact) 8.dp else 12.dp)) {
                    NxLoader(size = if (dt.compact) 26.dp else 34.dp)
                    Column(Modifier.weight(1f)) {
                        Text(
                            state.title,
                            color = t.palette.text,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = dt.titleSp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sub = when {
                            state.detailText.isNotEmpty() -> state.detailText
                            state.currentItem.isNotEmpty() -> state.currentItem
                            else -> ""
                        }
                        if (sub.isNotEmpty()) {
                            Text(sub, color = t.palette.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Text("$pct%", color = t.accent, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    color = t.accent,
                    trackColor = t.palette.variant.copy(alpha = 0.55f),
                )

                if (state.countingPhase) {
                    Text(
                        "Memindai: ${state.scannedFolders} folder · ${state.scannedFiles} file (${Formatter.formatShortFileSize(ctx, state.totalBytes)})",
                        color = t.palette.muted,
                        fontSize = 11.sp,
                    )
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        val byteText = if (state.totalBytes > 0L) {
                            "${Formatter.formatShortFileSize(ctx, state.doneBytes)} / ${Formatter.formatShortFileSize(ctx, state.totalBytes)}"
                        } else ""
                        val itemText = if (state.totalItems > 0) "${state.doneItems}/${state.totalItems} item" else ""
                        Text(listOf(byteText, itemText).filter { it.isNotEmpty() }.joinToString(" · "), color = t.palette.text, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        val speedStr = if (state.speedBps > 0L) "${Formatter.formatShortFileSize(ctx, state.speedBps)}/d" else ""
                        val etaStr = if (state.etaSeconds >= 0L) "Sisa ${state.etaSeconds}d" else ""
                        Text(listOf(speedStr, etaStr).filter { it.isNotEmpty() }.joinToString(" · "), color = t.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (allowMinimize) {
                        TextButton(
                            onClick = onMinimize,
                            modifier = Modifier.testTag("busy_minimize_btn"),
                        ) {
                            Text("Sembunyikan", color = t.accent, fontWeight = FontWeight.Bold)
                        }
                    }
                    TextButton(onClick = onCancel) {
                        Text("Batal", color = t.error, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ModalHost(ui: OpsUi, ops: Ops, store: NxThemeStore, onFinishApp: () -> Unit) {
    val modal = ui.modal
    if (modal is ActiveModal.None) return
    if (modal is ActiveModal.OpenWithChoice) {
        OpenWithDialog(
            file = modal.file,
            paneIdx = ui.activePane,
            ops = ops,
            store = store,
            onDismiss = { ops.dismissModal() },
        )
        return
    }
    val arcStyle = nexoraArcStyle(Nx.tokens, store)
    when (modal) {
        is ActiveModal.CreateArchive -> {
            CreateArchiveDialog(
                s = arcStyle,
                sources = modal.sources,
                initialOutDir = modal.outDir,
                settings = ops.archiveSettings,
                thisPaneDir = modal.thisPaneDir,
                enableExtraDestPicker = store.extraDestPicker,
                onClose = { ops.dismissModal() },
                onStart = { opts -> ops.startCreateArchive(opts) },
            )
            return
        }
        is ActiveModal.ExtractArchive -> {
            ExtractArchiveDialog(
                s = arcStyle,
                archiveFile = modal.file,
                initialOutDir = modal.initialOutDir,
                defaultIntoSubfolder = ops.archiveSettings.defaultExtractSubfolder,
                thisPaneDir = modal.thisPaneDir,
                enableExtraDestPicker = store.extraDestPicker,
                onDismiss = { ops.dismissModal() },
                onStart = { parentDir, folderName, intoSub, pw ->
                    ops.startExtractArchive(modal.paneIdx, modal.file, parentDir, folderName, intoSub, pw)
                },
            )
            return
        }
        is ActiveModal.ConflictPrompt -> {
            val t = Nx.tokens
            val dt = NxCompact.tokens.dialog
            Dialog(
                onDismissRequest = { ops.dismissModal() },
                properties = DialogProperties(usePlatformDefaultWidth = true),
            ) {
                GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(dt.corner), strong = true) {
                    Column(
                        Modifier.padding(dt.pad),
                        verticalArrangement = Arrangement.spacedBy(dt.spacing),
                    ) {
                        Text(
                            "Nama File Sudah Ada",
                            color = t.palette.text,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                        )
                        Text(
                            "${modal.conflictNames.size} item bentrok di ${modal.destDir.name.ifEmpty { modal.destDir.path }}:",
                            color = t.palette.muted,
                            fontSize = 12.5.sp,
                        )
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(t.palette.variant.copy(alpha = 0.35f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            modal.conflictNames.take(4).forEach { n ->
                                Text("• $n", color = t.palette.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (modal.conflictNames.size > 4) {
                                Text("…dan ${modal.conflictNames.size - 4} item lainnya", color = t.palette.muted, fontSize = 11.sp)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                TextButton(
                                    onClick = { ops.dismissModal(); modal.onChoice(com.nexfm.engine.Conflict.SKIP) },
                                    modifier = Modifier.testTag("conflict_skip_btn"),
                                ) { Text("Lewati", color = t.palette.text, fontWeight = FontWeight.SemiBold) }
                                TextButton(
                                    onClick = { ops.dismissModal(); modal.onChoice(com.nexfm.engine.Conflict.OVERWRITE) },
                                    modifier = Modifier.testTag("conflict_overwrite_btn"),
                                ) { Text("Timpa", color = t.error, fontWeight = FontWeight.Bold) }
                                TextButton(
                                    onClick = { ops.dismissModal(); modal.onChoice(com.nexfm.engine.Conflict.KEEP_BOTH) },
                                    modifier = Modifier.testTag("conflict_keep_both_btn"),
                                ) { Text("Simpan keduanya", color = t.accent, fontWeight = FontWeight.Bold) }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { ops.dismissModal() }) {
                                    Text("Batal", color = t.palette.muted)
                                }
                            }
                        }
                    }
                }
            }
            return
        }
        is ActiveModal.PickDestForTransfer -> {
            val t = Nx.tokens
            com.nexfm.dest.DestinationPicker(
                thisPane = modal.thisPaneDir,
                otherPane = modal.otherPaneDir,
                container = t.palette.surface.copy(alpha = store.dialogBgOpacity.coerceIn(0.8f, 1f)),
                text = t.palette.text,
                accent = t.accent,
                onDismiss = { ops.dismissModal() },
                onPick = { chosen ->
                    ops.dismissModal()
                    ops.copyOrMoveTo(modal.paneIdx, modal.files, modal.move, chosen)
                },
            )
            return
        }
        is ActiveModal.StorageRecovery -> {
            StorageRecoveryDialog(
                modal = modal,
                ui = ui,
                ops = ops,
                store = store,
            )
            return
        }
        is ActiveModal.ArchiveOversizeConfirm -> {
            OversizeConfirmDialog(
                s = arcStyle,
                oversize = modal.oversize,
                limitBytes = modal.options.volumeBytes,
                onKeepIndependent = { ops.startCreateArchive(modal.options, skipOversizeCheck = true) },
                onSwitchToRaw = { ops.startCreateArchive(modal.options.copy(splitMode = SplitMode.RAW), skipOversizeCheck = true) },
                onCancel = {
                    modal.options.wipePassword()
                    ops.dismissModal()
                },
            )
            return
        }
        is ActiveModal.ArchiveTestReport -> {
            TestReportDialog(
                s = arcStyle,
                report = modal.report,
                onCopied = { ops.toast("Laporan tes disalin") },
                onClose = { ops.dismissModal() },
            )
            return
        }
        is ActiveModal.ArchivePasswordPrompt -> {
            ArchivePasswordDialog(
                s = arcStyle,
                archiveName = modal.archive.name,
                errorHint = modal.errorHint,
                onDismiss = { ops.dismissModal() },
                onSubmit = { pw, remember -> ops.unlockArchive(modal.paneIdx, modal.archive, pw, remember) },
            )
            return
        }
        is ActiveModal.ArchivePreview -> {
            ArchivePreviewDialog(
                s = arcStyle,
                title = modal.title,
                bytes = modal.bytes,
                isImage = modal.isImage,
                onClose = { ops.dismissModal() },
            )
            return
        }
        else -> Unit
    }
    if (modal is ActiveModal.DeleteDialog) {
        SafeDeleteDialog(
            files = modal.files,
            inBin = modal.inBin,
            store = store,
            ops = ops,
            onDismiss = { ops.dismissModal() },
        )
        return
    }
    if (modal is ActiveModal.About) {
        AboutGzDialog(
            onDismiss = { ops.dismissModal() },
            onOpenIconSwitcher = { ops.openIconSwitcher() },
        )
        return
    }
    if (modal is ActiveModal.IconSwitcher) {
        IconSwitcherDialog(
            onDismiss = { ops.dismissModal() },
            onIconChanged = { ops.toast("Ikon aplikasi diganti ke ${it.title}") },
        )
        return
    }
    if (modal is ActiveModal.AxmlViewer) {
        AxmlViewerDialog(
            file = modal.file,
            onDismiss = { ops.dismissModal() },
            onExported = { ops.refresh() },
        )
        return
    }
    if (modal is ActiveModal.VideoStabilizer) {
        VideoStabilizerDialog(
            inputFile = modal.file,
            onDismiss = { ops.dismissModal() },
            onFinished = {
                ops.dismissModal()
                ops.toast("Video disimpan: ${it.name}")
                ops.refresh()
            },
        )
        return
    }
    val t = Nx.tokens
    val ctx = LocalContext.current

    val isFullSearch = (modal as? ActiveModal.SearchResults)?.isFullscreen == true
    val isHighOpacityDialog = modal is ActiveModal.SearchPrompt || modal is ActiveModal.SearchResults || modal is ActiveModal.ErrorDialog
    val dt = NxCompact.tokens.dialog
    val mt = NxCompact.tokens.menu
    val st = NxCompact.tokens.settings
    val compactUi = dt.compact || mt.compact

    val backGuard = rememberDoubleBackGuard()
    Dialog(
        onDismissRequest = {
            when {
                modal is ActiveModal.SearchResults && modal.scanning -> {
                    backGuard.onBackPress(ctx, { ops.toast(it) }) { ops.cancelSearch() }
                }
                modal is ActiveModal.FolderSizes && modal.calculating -> {
                    backGuard.onBackPress(ctx, { ops.toast(it) }) { ops.cancelFolderSizes() }
                }
                modal is ActiveModal.Properties && modal.counting -> {
                    backGuard.onBackPress(ctx, { ops.toast(it) }) { ops.cancelProperties() }
                }
                else -> ops.dismissModal()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = !isFullSearch),
    ) {
        val baseSurfaceMod = if (isFullSearch) {
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(if (dt.compact) 4.dp else 8.dp)
        } else {
            Modifier.fillMaxWidth().heightIn(max = if (dt.compact) 540.dp else 580.dp)
        }
        val opaqueBg = if (isHighOpacityDialog) {
            Modifier.background(
                t.palette.surface.copy(alpha = store.dialogBgOpacity.coerceIn(0.75f, 1f)),
            )
        } else {
            Modifier
        }
        GlassSurface(baseSurfaceMod, shape = RoundedCornerShape(dt.corner), strong = true) {
            Column(
                Modifier.then(opaqueBg).padding(dt.pad),
                verticalArrangement = Arrangement.spacedBy(dt.spacing),
            ) {
                when (modal) {
                    ActiveModal.None,
                    is ActiveModal.CreateArchive,
                    is ActiveModal.ExtractArchive,
                    is ActiveModal.ConflictPrompt,
                    is ActiveModal.PickDestForTransfer,
                    is ActiveModal.StorageRecovery,
                    is ActiveModal.ArchiveOversizeConfirm,
                    is ActiveModal.ArchiveTestReport,
                    is ActiveModal.ArchivePasswordPrompt,
                    is ActiveModal.ArchivePreview,
                    is ActiveModal.DeleteDialog,
                    ActiveModal.About,
                    ActiveModal.IconSwitcher,
                    is ActiveModal.AxmlViewer,
                    is ActiveModal.VideoStabilizer,
                    -> Unit

                    is ActiveModal.ActionSheet -> {
                        val pane = ui.panes[modal.paneIdx]
                        val items = modal.items
                        val first = items.first()
                        val one = items.size == 1
                        val dstIdx = ops.oppositeIdx(modal.paneIdx)
                        val toRight = dstIdx > modal.paneIdx
                        val targetLabel = ui.panes[dstIdx].title
                        val dirSubtitle = when (pane.kind) {
                            PaneKind.TRASH -> if (one && first.trashOrigin != null) "Asal: ${first.trashOrigin}" else "Tempat Sampah → $targetLabel"
                            PaneKind.SEARCH -> "Hasil Cari → $targetLabel"
                            PaneKind.FOLDER -> if (toRight) "${pane.title} → $targetLabel" else "$targetLabel ← ${pane.title}"
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                if (one) first.name else "${items.size} item dipilih",
                                color = t.palette.text,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                (if (pane.zip != null) "Arsip ZIP · " else "") + dirSubtitle,
                                color = t.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (pane.items.isNotEmpty()) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (pane.sel.size < pane.items.size) {
                                        GlassSurface(
                                            Modifier.weight(1f).heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            onClick = { ops.selectAllForSheet(modal.paneIdx) },
                                        ) {
                                            Row(
                                                Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(Icons.Rounded.SelectAll, contentDescription = null, tint = t.accent, modifier = Modifier.size(16.dp))
                                                Text("Pilih semua (${pane.items.size})", color = t.palette.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                    if (pane.sel.isNotEmpty()) {
                                        GlassSurface(
                                            Modifier.weight(1f).heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            onClick = {
                                                ops.clearSelection(modal.paneIdx)
                                                ops.dismissModal()
                                            },
                                        ) {
                                            Row(
                                                Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = null, tint = t.palette.muted, modifier = Modifier.size(16.dp))
                                                Text("Batal pilih", color = t.palette.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (pane.kind == PaneKind.TRASH) {
                            val files = items.mapNotNull { it.file }
                            val trashActions: List<Pair<Triple<ImageVector, Boolean, String>, () -> Unit>> = buildList {
                                if (items.any { it.trashSlot != null }) {
                                    add(Triple(Icons.Rounded.RestoreFromTrash, false, "Pulihkan ke asal") to { ops.restoreTrashItems(modal.paneIdx, items) })
                                }
                                add(Triple(Icons.Rounded.DeleteForever, false, "Hapus permanen") to { ops.promptDeleteTrash(modal.paneIdx, items) })
                                if (files.isNotEmpty()) {
                                    add(Triple(Icons.Rounded.ContentCopy, true, "Salin ke $targetLabel") to { ops.copyOrMove(modal.paneIdx, files, false) })
                                    if (items.any { it.trashSlot != null }) {
                                        add(Triple(Icons.AutoMirrored.Rounded.DriveFileMove, true, "Pindah ke $targetLabel") to { ops.moveOutOfTrash(modal.paneIdx, items) })
                                    }
                                }
                                if (one && !first.dir && first.file != null) {
                                    add(Triple(Icons.AutoMirrored.Rounded.OpenInNew, false, "Buka / Pratinjau") to {
                                        ops.dismissModal()
                                        ops.clearSelection(modal.paneIdx)
                                        ops.openFile(first.file)
                                    })
                                    add(Triple(Icons.Rounded.ChromeReaderMode, false, "Baca Semua") to {
                                        ops.clearSelection(modal.paneIdx)
                                        ops.openUniversalReader(first.file)
                                    })
                                }
                                if (files.isNotEmpty()) {
                                    add(Triple(Icons.Rounded.Info, false, "Properti & Detail") to { ops.computeTrashProperties(modal.paneIdx, items) })
                                }
                                add(Triple(Icons.Rounded.DeleteSweep, false, "Kosongkan Sampah") to {
                                    ops.dismissModal()
                                    ops.emptyTrash(modal.paneIdx)
                                })
                            }
                            LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(mt.listSpacing)) {
                                items(trashActions.chunked(2)) { pair ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(mt.listSpacing)) {
                                        pair.forEach { (meta, act) ->
                                            val (ic, directional, lbl) = meta
                                            GlassSurface(Modifier.weight(1f), shape = RoundedCornerShape(mt.rowCorner), onClick = act) {
                                                Row(
                                                    Modifier.padding(horizontal = mt.rowPadH, vertical = mt.rowPadV),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(mt.rowSpacing),
                                                ) {
                                                    if (directional) {
                                                        OpposingActionIcon(ic, toRight = toRight, tint = t.accent, mirrorIcon = ic == Icons.AutoMirrored.Rounded.DriveFileMove, iconSize = mt.iconSize)
                                                    } else {
                                                        Icon(ic, contentDescription = null, tint = if (ic == Icons.Rounded.DeleteForever) t.error else t.accent, modifier = Modifier.size(mt.iconSize))
                                                    }
                                                    Text(lbl, color = t.palette.text, fontSize = mt.textSp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else if (pane.zip != null) {
                            val zipActions: List<Triple<ImageVector, String, () -> Unit>> = buildList {
                                add(Triple(Icons.Rounded.Unarchive, "Ekstrak ke $targetLabel") { ops.extractFromZip(modal.paneIdx, items) })
                                add(Triple(Icons.Rounded.ContentCopy, "Salin ke $targetLabel") { ops.extractFromZip(modal.paneIdx, items) })
                                if (one) {
                                    add(Triple(Icons.Rounded.DriveFileRenameOutline, "Ganti nama") { ops.promptRenameZipEntry(modal.paneIdx, first) })
                                }
                                add(Triple(Icons.Rounded.DeleteOutline, "Hapus dari arsip") { ops.promptDeleteFromZip(modal.paneIdx, items) })
                                if (one && !first.dir) {
                                    add(Triple(Icons.Rounded.Info, "Pratinjau cepat") { ops.previewArchiveEntry(modal.paneIdx, first) })
                                    add(Triple(Icons.Rounded.Info, "Buka internal") { ops.openZipEntryExternal(modal.paneIdx, first, internalViewer = true) })
                                    add(Triple(Icons.AutoMirrored.Rounded.OpenInNew, "Buka dengan…") { ops.openZipEntryExternal(modal.paneIdx, first, internalViewer = false) })
                                }
                                pane.zip?.let { zFile ->
                                    add(Triple(Icons.Rounded.FolderZip, "Tes arsip") { ops.testArchiveFile(zFile) })
                                }
                                add(Triple(Icons.Rounded.Info, "Ukuran & Properti") { ops.computeZipProperties(modal.paneIdx, items) })
                            }
                            LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(mt.listSpacing)) {
                                items(zipActions.chunked(2)) { pair ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(mt.listSpacing)) {
                                        pair.forEach { (ic, lbl, act) ->
                                            val directional = ic == Icons.Rounded.Unarchive || ic == Icons.Rounded.ContentCopy
                                            GlassSurface(Modifier.weight(1f), shape = RoundedCornerShape(mt.rowCorner), onClick = act) {
                                                Row(
                                                    Modifier.padding(horizontal = mt.rowPadH, vertical = mt.rowPadV),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(mt.rowSpacing),
                                                ) {
                                                    if (directional) {
                                                        OpposingActionIcon(ic, toRight = toRight, tint = t.accent, iconSize = mt.iconSize)
                                                    } else {
                                                        Icon(ic, contentDescription = null, tint = t.accent, modifier = Modifier.size(mt.iconSize))
                                                    }
                                                    Text(lbl, color = t.palette.text, fontSize = mt.textSp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            val files = items.mapNotNull { it.file }
                            val oppHasZip = ui.panes[dstIdx].zip != null
                            val copyLbl = if (oppHasZip) "Tambah ke ZIP" else "Salin ke $targetLabel"
                            val moveLbl = if (oppHasZip) "Pindah ke ZIP" else "Pindah ke $targetLabel"

                            val transferActions = buildList {
                                add(Triple(Icons.Rounded.ContentCopy, false, copyLbl) to { ops.copyOrMove(modal.paneIdx, files, false) })
                                add(Triple(Icons.AutoMirrored.Rounded.DriveFileMove, true, moveLbl) to { ops.copyOrMove(modal.paneIdx, files, true) })
                                if (store.extraDestPicker) {
                                    add(Triple(Icons.Rounded.ContentCopy, false, "Ke panel ini") to {
                                        ops.copyOrMoveTo(modal.paneIdx, files, move = false, target = pane.dir, forcedConflict = com.nexfm.engine.Conflict.KEEP_BOTH)
                                    })
                                    add(Triple(Icons.Rounded.Folder, false, "Salin ke…") to {
                                        ops.promptPickDest(modal.paneIdx, files, move = false)
                                    })
                                    add(Triple(Icons.AutoMirrored.Rounded.DriveFileMove, true, "Pindah ke…") to {
                                        ops.promptPickDest(modal.paneIdx, files, move = true)
                                    })
                                }
                                add(Triple(Icons.Rounded.Link, false, "Tautan ke $targetLabel") to { ops.createSymlinks(modal.paneIdx, files) })
                                add(Triple(Icons.Rounded.Archive, false, "Buat arsip (v2)…") to { ops.promptCreateArchive(modal.paneIdx, files) })
                            }
                            val isSingleArchive = one && !first.dir && Ops.isAnyArchive(first.name)
                            val standardActions = buildList {
                                add(Triple(Icons.Rounded.Archive, "Kompres cepat ZIP") { ops.compressFiles(modal.paneIdx, files) })
                                add(Triple(Icons.Rounded.DriveFileRenameOutline, "Ganti nama") { ops.promptRename(modal.paneIdx, files) })
                                add(Triple(Icons.Rounded.DeleteOutline, "Hapus") { ops.promptDelete(modal.paneIdx, files) })
                                add(Triple(Icons.Rounded.Info, "Properti") { ops.computeProperties(modal.paneIdx, files) })
                                add(Triple(Icons.Rounded.Share, "Bagikan") { ops.shareFiles(modal.paneIdx, files) })
                                if (isSingleArchive && first.file != null) {
                                    add(Triple(Icons.Rounded.Tab, "Buka di tab baru") { ops.openArchiveInNewTab(first.file) })
                                    add(Triple(Icons.Rounded.FolderZip, "Tes arsip") { ops.testArchiveFile(first.file) })
                                }
                                add(Triple(Icons.Rounded.Unarchive, "Ekstrak ke…") {
                                    if (one && !first.dir && Ops.isZip(first.name)) ops.promptExtractTo(modal.paneIdx, first.file!!)
                                    else if (isSingleArchive && first.file != null) ops.extractArchiveHere(modal.paneIdx, first.file)
                                    else ops.toast("Pilih satu file arsip yang didukung")
                                })
                                add(Triple(Icons.Rounded.BookmarkAdd, "Bookmark") { ops.addBookmarks(modal.paneIdx, files) })
                                add(Triple(Icons.Rounded.ChromeReaderMode, "Baca Semua") {
                                    if (one && !first.dir && first.file != null) {
                                        ops.clearSelection(modal.paneIdx)
                                        ops.openUniversalReader(first.file)
                                    } else ops.toast("Pilih satu file untuk dibaca")
                                })
                                if (one && !first.dir && first.file != null) {
                                    val fl = first.file.name.lowercase(Locale.ROOT)
                                    if (fl.endsWith(".xml") || fl.endsWith(".axml")) {
                                        add(Triple(Icons.Rounded.Info, "Buka AXML Viewer") {
                                            ops.clearSelection(modal.paneIdx)
                                            ops.openAxmlViewer(first.file)
                                        })
                                    }
                                    if (fl.matches(Regex(".*\\.(mp4|mkv|webm|3gp|mov|avi)$"))) {
                                        add(Triple(Icons.Rounded.Videocam, "Stabilisasi Video") {
                                            ops.clearSelection(modal.paneIdx)
                                            ops.openVideoStabilizer(first.file)
                                        })
                                    }
                                }
                                add(Triple(Icons.AutoMirrored.Rounded.OpenInNew, "Buka dengan…") {
                                    if (one && !first.dir && first.file != null) {
                                        ops.clearSelection(modal.paneIdx)
                                        ops.showOpenWithDialog(first.file)
                                    } else ops.toast("Hanya untuk satu file")
                                })
                            }
                            LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(mt.listSpacing)) {
                                items(transferActions.chunked(2)) { pair ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(mt.listSpacing)) {
                                        pair.forEach { (meta, act) ->
                                            val (ic, mirror, lbl) = meta
                                            GlassSurface(Modifier.weight(1f), shape = RoundedCornerShape(mt.rowCorner), onClick = act) {
                                                Row(
                                                    Modifier.padding(horizontal = mt.rowPadH, vertical = mt.rowPadV),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(mt.rowSpacing),
                                                ) {
                                                    OpposingActionIcon(ic, toRight = toRight, tint = t.accent, mirrorIcon = mirror, iconSize = mt.iconSize)
                                                    Text(lbl, color = t.palette.text, fontSize = mt.textSp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                                items(standardActions.chunked(2)) { pair ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(mt.listSpacing)) {
                                        pair.forEach { (ic, lbl, act) ->
                                            GlassSurface(Modifier.weight(1f), shape = RoundedCornerShape(mt.rowCorner), onClick = act) {
                                                Row(
                                                    Modifier.padding(horizontal = mt.rowPadH, vertical = mt.rowPadV),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(mt.rowSpacing),
                                                ) {
                                                    Icon(ic, contentDescription = null, tint = t.accent, modifier = Modifier.size(mt.iconSize))
                                                    Text(lbl, color = t.palette.text, fontSize = mt.textSp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    is ActiveModal.ApkChoice -> {
                        ModalTitle(modal.file.name)
                        ModalRow(Icons.Rounded.Android, "Studio APK (Info, Proteksi & Signer)") { ops.openApkSuite(modal.file, 0) }
                        ModalRow(Icons.Rounded.FileCopy, "Clone APK & Edit Manifest") { ops.openApkSuite(modal.file, 3) }
                        ModalRow(Icons.Rounded.DataObject, "Jelajah DEX & Smali") { ops.openDexExplorer(modal.file) }
                        ModalRow(Icons.Rounded.Key, "Tanda Tangani APK (v1/v2/v3)") { ops.openApkSuite(modal.file, 1) }
                        ModalRow(Icons.Rounded.Unarchive, "Lihat isi arsip") { ops.dismissModal(); ops.openZip(modal.paneIdx, modal.file) }
                        ModalRow(Icons.AutoMirrored.Rounded.OpenInNew, "Pasang APK") { ops.dismissModal(); ops.viewExternal(modal.file) }
                    }

                    is ActiveModal.ScriptChoice -> {
                        ModalTitle(modal.file.name)
                        ModalRow(Icons.Rounded.DriveFileRenameOutline, "Edit skrip") { ops.dismissModal(); ops.onOpenEditor?.invoke(modal.file) }
                        ModalRow(Icons.Rounded.Terminal, "Jalankan di Command Shell") { ops.openCommandShell(modal.file) }
                    }

                    is ActiveModal.OpenWithChoice -> Unit

                    is ActiveModal.UniversalReader -> {
                        UniversalReaderContent(file = modal.file, initialTab = modal.initialTab, ops = ops)
                    }

                    is ActiveModal.CreateMenu -> {
                        var isFolder by remember { mutableStateOf<Boolean?>(null) }
                        var newName by remember { mutableStateOf("") }
                        if (isFolder == null) {
                            ModalTitle("Buat Baru")
                            ModalRow(Icons.Rounded.CreateNewFolder, "Folder baru") { isFolder = true }
                            ModalRow(Icons.Rounded.NoteAdd, "File baru") { isFolder = false }
                            ModalRow(Icons.Rounded.Tab, "Tab Baru") {
                                ops.dismissModal()
                                ops.addNewTab(PaneKind.FOLDER)
                            }
                        } else {
                            ModalTitle(if (isFolder == true) "Folder Baru" else "File Baru")
                            OutlinedTextField(newName, { newName = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { ops.dismissModal() }) { Text("Batal", color = t.palette.muted) }
                                TextButton(onClick = {
                                    ops.dismissModal()
                                    ops.createFolderOrFile(modal.dir, isFolder == true, newName.trim())
                                }) { Text("Buat", color = t.accent, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }

                    is ActiveModal.InputPrompt -> {
                        var value by remember { mutableStateOf(modal.initial) }
                        ModalTitle(modal.title)
                        OutlinedTextField(
                            value = value,
                            onValueChange = { value = it },
                            singleLine = true,
                            placeholder = { if (modal.hint.isNotEmpty()) Text(modal.hint) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) { Text("Batal", color = t.palette.muted) }
                            TextButton(onClick = {
                                val s = value.trim()
                                if (!modal.allowPath && (s.contains("/") || s == ".." || s == ".")) {
                                    ops.toast("Nama tidak valid")
                                } else {
                                    ops.dismissModal()
                                    modal.onOk(s)
                                }
                            }) { Text("OK", color = t.accent, fontWeight = FontWeight.Bold) }
                        }
                    }

                    is ActiveModal.MultiRename -> {
                        MultiRenameDialogContent(files = modal.files, ui = ui, ops = ops)
                    }

                    is ActiveModal.Properties -> {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val allCopyText = buildString {
                            append(modal.title).append("\nPath: ").append(modal.path)
                            append("\nTotal: ").append(Formatter.formatShortFileSize(ctx, modal.totalBytes)).append(" (${modal.totalBytes} B)")
                            append("\nFile: ").append(modal.fileCount).append(", Folder: ").append(modal.folderCount)
                            modal.summary.forEach { (k, v) -> append("\n$k: $v") }
                            modal.hashes.forEach { (k, v) -> append("\n$k: $v") }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                ModalTitle(modal.title)
                                Text(modal.path, color = t.palette.muted, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = {
                                cm.setPrimaryClip(ClipData.newPlainText(modal.title, allCopyText))
                                ops.toast("Semua detail disalin")
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin semua", tint = t.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (modal.counting) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                color = t.accent,
                                trackColor = t.palette.variant.copy(0.45f),
                            )
                        }
                        LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            if (modal.counting) "Menghitung ukuran & isi…" else "Ringkasan Ukuran & Isi",
                                            color = t.accent,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                        )
                                        Text(
                                            "${Formatter.formatShortFileSize(ctx, modal.totalBytes)} (${modal.totalBytes} B)",
                                            color = t.palette.text,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 15.sp,
                                        )
                                        Text(
                                            "${modal.fileCount} berkas · ${modal.folderCount} folder",
                                            color = t.palette.muted,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                            }
                            items(modal.summary) { (k, v) ->
                                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(k, color = t.palette.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.32f))
                                    SelectionContainer(Modifier.weight(0.68f)) {
                                        Text(v, color = t.palette.text, fontSize = 11.sp)
                                    }
                                }
                            }
                            if (modal.hashes.isNotEmpty()) {
                                item {
                                    Text("Checksum", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                                }
                                items(modal.hashes) { (algo, digest) ->
                                    GlassSurface(
                                        Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp),
                                        onClick = {
                                            cm.setPrimaryClip(ClipData.newPlainText(algo, digest))
                                            ops.toast("$algo disalin")
                                        },
                                    ) {
                                        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(algo, color = t.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                Text(digest, color = t.palette.text, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                            }
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin $algo", tint = t.palette.muted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) { Text("Tutup", color = t.accent, fontWeight = FontWeight.Bold) }
                        }
                    }

                    ActiveModal.SortMenu -> {
                        ModalTitle("Urutkan Berkas")
                        listOf("Nama", "Ukuran", "Tanggal", "Tipe").forEachIndexed { idx, lbl ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = ui.sort == idx, onClick = { ops.setSort(idx) })
                                Text(lbl, color = t.palette.text, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }

                    ActiveModal.MainMenu -> {
                        val activePane = ui.panes[ui.activePane]
                        val selCount = activePane.sel.size
                        ModalTitle("Menu GZ Manager")
                        LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(mt.listSpacing)) {
                            if (selCount > 0) {
                                item {
                                    ModalRow(Icons.Rounded.DoneAll, "Aksi $selCount item terpilih") {
                                        ops.openActionSheetForPane(ui.activePane)
                                    }
                                }
                                item {
                                    ModalRow(Icons.Rounded.Close, "Batal pilih ($selCount)") {
                                        ops.dismissModal()
                                        ops.clearSelection(ui.activePane)
                                    }
                                }
                            }
                            if (activePane.kind == PaneKind.TRASH) {
                                item {
                                    ModalRow(Icons.Rounded.DeleteSweep, "Kosongkan Tempat Sampah") {
                                        ops.dismissModal()
                                        ops.emptyTrash(ui.activePane)
                                    }
                                }
                            }
                            item {
                                ModalRow(Icons.Rounded.Tab, "Buka Tab Baru") {
                                    ops.dismissModal()
                                    ops.addNewTab(PaneKind.FOLDER)
                                }
                            }
                            if (activePane.closable && ui.panes.size > 2) {
                                item {
                                    ModalRow(Icons.Rounded.Close, "Tutup Tab (${activePane.title})") {
                                        ops.dismissModal()
                                        ops.closeTab(ui.activePane)
                                    }
                                }
                            }
                            item {
                                ModalRow(
                                    Icons.Rounded.SelectAll,
                                    if (selCount == activePane.items.size && activePane.items.isNotEmpty()) "Batal pilih semua" else "Pilih semua di panel ini",
                                ) {
                                    ops.dismissModal()
                                    ops.selectAll(ui.activePane)
                                }
                            }
                            item {
                                ModalRow(
                                    if (ui.fullScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                    if (ui.fullScreen) "Keluar Mode Full Screen" else "Mode Full Screen",
                                ) { ops.toggleFullScreen() }
                            }
                            item {
                                ModalRow(
                                    Icons.Rounded.DensitySmall,
                                    if (ui.densityConfig.superCompactMode) "Mode Super Compact (Aktif)" else "Mode Super Compact",
                                ) {
                                    ops.dismissModal()
                                    ops.toggleSuperCompact()
                                }
                            }
                            item {
                                val autoHideOn = ui.densityConfig.autoHideBars && store.autoHideBars
                                ModalRow(
                                    Icons.Rounded.UnfoldMore,
                                    if (autoHideOn) "Auto-Hide Bar saat Scroll (Aktif)" else "Auto-Hide Bar saat Scroll (Mati)",
                                ) {
                                    val next = !autoHideOn
                                    store.setV3Setting("autohide", next)
                                    ops.setAutoHideBars(next)
                                }
                            }
                            item {
                                ModalRow(
                                    Icons.Rounded.Tune,
                                    "Pengaturan GZ Manager",
                                ) { ops.openFeatureSettings() }
                            }
                            item {
                                ModalRow(
                                    Icons.Rounded.Palette,
                                    "Ganti Ikon Aplikasi (6 Gaya)",
                                ) { ops.openIconSwitcher() }
                            }
                            item {
                                ModalRow(
                                    Icons.Rounded.Info,
                                    "Tentang GZ Manager • Jize Edition",
                                ) { ops.openAbout() }
                            }
                            if (ui.featureSettings.debugLoggingEnabled) {
                                item {
                                    ModalRow(
                                        Icons.Rounded.BugReport,
                                        "Debug Panel & Log ZIP",
                                    ) { ops.openDebugPanel() }
                                }
                            }
                            item {
                                ModalRow(
                                    Icons.Rounded.FormatSize,
                                    "Ukuran Font & Kepadatan (${"%.1f".format(ui.densityConfig.rowTextSp)} sp)",
                                ) { ops.openFontSettings() }
                            }
                            item {
                                ModalRow(
                                    Icons.Rounded.FilterList,
                                    if (ui.globalFilter.isNotEmpty()) "Saring file (Aktif: ${ui.globalFilter})" else "Saring file (.ekstensi / >MB)",
                                ) { ops.promptGlobalFilter() }
                            }
                            ui.lastSearch?.let { last ->
                                item {
                                    ModalRow(
                                        Icons.Rounded.SavedSearch,
                                        "Hasil Pencarian (${last.hits.size})" + if (last.scanning) " · Memindai…" else "",
                                    ) { ops.reopenLastSearch() }
                                }
                            }
                            item { ModalRow(Icons.Rounded.Refresh, "Segarkan panel") { ops.dismissModal(); ops.refresh() } }
                            item { ModalRow(Icons.Rounded.CleaningServices, "Alat (Sampah, Terbaru, Analisis)") { ops.showToolsMenu() } }
                            item { ModalRow(Icons.Rounded.Bookmarks, "Bookmark & Penyimpanan") { ops.openPlaces() } }
                            item { ModalRow(Icons.Rounded.BookmarkAdd, "Bookmark folder ini") { ops.bookmarkHere() } }
                            val activeLabel = when {
                                activePane.id == "left" -> "Panel KIRI"
                                activePane.id == "right" -> "Panel KANAN"
                                activePane.kind == PaneKind.TRASH -> "Tempat Sampah"
                                else -> activePane.title
                            }
                            val defaultRoot = Environment.getExternalStorageDirectory().path
                            val isTrashActive = activePane.kind == PaneKind.TRASH
                            val hasCustomHome = !isTrashActive && activePane.homePath.isNotEmpty() && activePane.homePath != defaultRoot
                            item { ModalRow(Icons.Rounded.Home, "Ke homepage ($activeLabel)") { ops.goHome(ui.activePane) } }
                            if (isTrashActive) {
                                item { ModalRow(Icons.Rounded.Lock, "Homepage ($activeLabel) terkunci") { ops.setHomeHere(ui.activePane) } }
                            } else {
                                item { ModalRow(Icons.Rounded.Home, "Setel sebagai homepage ($activeLabel)") { ops.setHomeHere(ui.activePane) } }
                                if (hasCustomHome) {
                                    item { ModalRow(Icons.Rounded.RestartAlt, "Reset homepage default ($activeLabel)") { ops.resetHomeToDefault(ui.activePane) } }
                                }
                            }
                            item {
                                ModalRow(
                                    if (ui.hidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    if (ui.hidden) "Sembunyikan berkas tersembunyi" else "Tampilkan berkas tersembunyi",
                                ) { ops.toggleHidden() }
                            }
                            item { ModalRow(Icons.Rounded.PowerSettingsNew, "Keluar aplikasi") { ops.dismissModal(); onFinishApp() } }
                        }
                    }

                    ActiveModal.FontSettings -> {
                        val dc = ui.densityConfig
                        val curScale = store.textScale ?: 1f
                        ModalTitle("Ukuran Font & Kepadatan")
                        Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(st.rowSpacing)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Font daftar file: ${"%.1f".format(dc.rowTextSp)} sp",
                                    color = t.palette.text,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { ops.setRowTextSp(dc.rowTextSp - 0.5f) }) { Text("-0.5", color = t.accent) }
                                TextButton(onClick = { ops.setRowTextSp(dc.rowTextSp + 0.5f) }) { Text("+0.5", color = t.accent) }
                            }
                            Slider(
                                value = dc.rowTextSp,
                                onValueChange = { ops.setRowTextSp(it) },
                                valueRange = 8.5f..22f,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf(10f, 11.5f, 13f, 15.5f, 18f)) { sp ->
                                    FilterChip(
                                        selected = abs(dc.rowTextSp - sp) < 0.3f,
                                        onClick = { ops.setRowTextSp(sp) },
                                        label = { Text("${sp}sp", fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = t.accent.copy(0.22f),
                                            selectedLabelColor = t.accent,
                                        ),
                                    )
                                }
                            }

                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Skala font UI & dialog: ${(curScale * 100).roundToInt()}%",
                                    color = t.palette.text,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { store.setCustomTextScale(null) }) {
                                    Text("Reset", color = t.accent, fontSize = 11.sp)
                                }
                            }
                            Slider(
                                value = curScale,
                                onValueChange = { store.setCustomTextScale(it) },
                                valueRange = 0.80f..1.45f,
                            )

                            Text("Padding baris: ${dc.rowPaddingDp} dp", color = t.palette.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Slider(
                                value = dc.rowPaddingDp.toFloat(),
                                onValueChange = { ops.setRowPaddingDp(it.roundToInt()) },
                                valueRange = 1f..14f,
                            )

                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Mode Padat (MT Style)", color = t.palette.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Switch(checked = dc.compactMode, onCheckedChange = { ops.setCompactPreset(it) })
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Mode Super Compact", color = t.palette.text, fontSize = 12.sp)
                                    Text("Bar atas, bawah & baris file super rapat", color = t.palette.muted, fontSize = 10.sp)
                                }
                                Switch(checked = dc.superCompactMode, onCheckedChange = { ops.setSuperCompact(it) })
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Auto-hide bar saat scroll", color = t.palette.text, fontSize = 12.sp)
                                    Text("Sembunyikan header & tab bar saat scroll ke bawah", color = t.palette.muted, fontSize = 10.sp)
                                }
                                Switch(
                                    checked = dc.autoHideBars && store.autoHideBars,
                                    onCheckedChange = {
                                        store.setV3Setting("autohide", it)
                                        ops.setAutoHideBars(it)
                                    },
                                )
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Tampilkan jumlah item folder", color = t.palette.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Switch(checked = dc.showFolderCounts, onCheckedChange = { ops.setShowFolderCounts(it) })
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) { Text("Selesai", color = t.accent, fontWeight = FontWeight.Bold) }
                        }
                    }

                    ActiveModal.FeatureSettingsModal -> {
                        val fs = ui.featureSettings
                        ModalTitle("Pengaturan GZ Manager")
                        Column(
                            Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(st.rowSpacing),
                        ) {
                            Text("PANEL & DIREKTORI", color = t.accent, fontSize = st.subSp, fontWeight = FontWeight.Bold)
                            FeatureSwitchRow(
                                title = "Tampilkan Info Direktori",
                                subtitle = "Sub-header jumlah folder, file & penyimpanan (StatFs)",
                                checked = fs.showDirInfo,
                                onCheckedChange = { ops.setShowDirInfo(it) },
                            )

                            Text("PENCARIAN", color = t.accent, fontSize = st.subSp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = st.sectionHeadTopPad))
                            FeatureSwitchRow(
                                title = "Simpan Riwayat Pencarian",
                                subtitle = "Simpan kata kunci di dropdown pencarian",
                                checked = fs.saveSearchHistory,
                                onCheckedChange = { ops.setSaveSearchHistory(it) },
                            )
                            FeatureSwitchRow(
                                title = "Dukungan Wildcard (* dan ?)",
                                subtitle = "Konversi * dan ? menjadi Regex tanpa peka huruf besar",
                                checked = fs.wildcardSearch,
                                onCheckedChange = { ops.setWildcardSearch(it) },
                            )

                            Text("DEBUG & LOGGING", color = t.accent, fontSize = st.subSp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = st.sectionHeadTopPad))
                            FeatureSwitchRow(
                                title = "Aktifkan Debug Panel & File Logging",
                                subtitle = "Catat aktivitas & error ke file log lokal",
                                checked = fs.debugLoggingEnabled,
                                onCheckedChange = { ops.setDebugLoggingEnabled(it) },
                            )
                            if (fs.debugLoggingEnabled) {
                                ModalRow(Icons.Rounded.BugReport, "Buka Debug Panel (Export ZIP)") {
                                    ops.openDebugPanel()
                                }
                            }

                            Text("COMPACT MODE (NON-DIREKTORI)", color = t.accent, fontSize = st.subSp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = st.sectionHeadTopPad))
                            FeatureSwitchRow(
                                title = "Master Compact Mode",
                                subtitle = "Aktifkan/nonaktifkan semua area UI sistem sekaligus",
                                checked = fs.compactUiMaster,
                                onCheckedChange = { ops.setCompactUiMaster(it) },
                            )
                            FeatureSwitchRow(
                                title = "Compact Navigation Drawer",
                                subtitle = "Rapatkan lebar, padding, ikon & item drawer samping",
                                checked = fs.compactDrawer,
                                onCheckedChange = { ops.setCompactDrawer(it) },
                                indented = true,
                            )
                            FeatureSwitchRow(
                                title = "Compact Menus & Popups",
                                subtitle = "Rapatkan opsi menu, popup aksi & dropdown",
                                checked = fs.compactMenusPopups,
                                onCheckedChange = { ops.setCompactMenusPopups(it) },
                                indented = true,
                            )
                            FeatureSwitchRow(
                                title = "Compact Dialogs & Bottom Sheets",
                                subtitle = "Kurangi margin, padding & jarak dialog/sheet",
                                checked = fs.compactDialogsSheets,
                                onCheckedChange = { ops.setCompactDialogsSheets(it) },
                                indented = true,
                            )
                            FeatureSwitchRow(
                                title = "Compact Top Bar & Tabs",
                                subtitle = "Rampingkan header atas & strip tab panel",
                                checked = fs.compactTopBarTabs,
                                onCheckedChange = { ops.setCompactTopBarTabs(it) },
                                indented = true,
                            )
                            FeatureSwitchRow(
                                title = "Compact Bottom Batch Tools",
                                subtitle = "Rampingkan bar alat bawah, seleksi & mini audio",
                                checked = fs.compactBottomBatchTools,
                                onCheckedChange = { ops.setCompactBottomBatchTools(it) },
                                indented = true,
                            )
                            FeatureSwitchRow(
                                title = "Compact Settings List",
                                subtitle = "Rapatkan kategori, kartu & baris toggle pengaturan",
                                checked = fs.compactSettingsList,
                                onCheckedChange = { ops.setCompactSettingsList(it) },
                                indented = true,
                            )

                            Text("NAVIGASI, SCROLL FULLSCREEN & FITUR OTOMATIS", color = t.accent, fontSize = st.subSp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = st.sectionHeadTopPad))
                            FeatureSwitchRow(
                                title = "Auto-Hide Bar saat Scroll",
                                subtitle = "Gulir ke bawah sembunyikan bar, gulir ke atas memunculkannya kembali",
                                checked = ui.densityConfig.autoHideBars && store.autoHideBars,
                                onCheckedChange = {
                                    store.setV3Setting("autohide", it)
                                    ops.setAutoHideBars(it)
                                },
                            )
                            if (ui.densityConfig.autoHideBars && store.autoHideBars) {
                                Text("Target bar yang disembunyikan", color = t.palette.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("both" to "Atas & Bawah", "top" to "Atas saja", "bottom" to "Bawah saja").forEach { (id, lbl) ->
                                        val sel = store.autoHideTarget == id
                                        Box(
                                            Modifier
                                                .weight(1f)
                                                .height(34.dp)
                                                .clip(CircleShape)
                                                .background(if (sel) t.accent else t.palette.variant.copy(alpha = 0.5f))
                                                .pressable { store.setV3Setting("autohide_target", id) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(lbl, color = if (sel) t.onAccent else t.palette.text, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                                        }
                                    }
                                }
                                Text("Sensitivitas scroll: ${store.autoHideSensitivityPx} px", color = t.palette.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Slider(
                                    value = store.autoHideSensitivityPx.toFloat(),
                                    onValueChange = { store.setV3Setting("autohide_sens", it.roundToInt()) },
                                    valueRange = 16f..96f,
                                )
                            }
                            FeatureSwitchRow(
                                title = "Ikon Full Single-Panel di Tab",
                                subtitle = "Perluas panel aktif jadi 100% lebar layar lalu kembalikan ke Dual-Pane",
                                checked = store.showFullSinglePaneButton,
                                onCheckedChange = { store.setV3Setting("singlepane_btn", it) },
                            )
                            FeatureSwitchRow(
                                title = "Sorotan Kedip RGB Otomatis",
                                subtitle = "Animasi kedip RGB saat menemukan berkas/pencarian",
                                checked = fs.autoRgbHighlight,
                                onCheckedChange = { ops.setAutoRgbHighlight(it) },
                            )
                            FeatureSwitchRow(
                                title = "Buka Hasil Analisis di Tab Baru",
                                subtitle = "Buka hasil ukuran folder & sampah di tab penuh",
                                checked = store.openResultsInTab,
                                onCheckedChange = { store.setV3Setting("results_tab", it) },
                            )
                            FeatureSwitchRow(
                                title = "Hitung Isi Folder Otomatis",
                                subtitle = "Tampilkan jumlah berkas & folder di samping nama direktori",
                                checked = ui.densityConfig.showFolderCounts,
                                onCheckedChange = { ops.setShowFolderCounts(it) },
                            )

                            Text("MESIN ARSIP & PROSES BACKGROUND", color = t.accent, fontSize = st.subSp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = st.sectionHeadTopPad))
                            FeatureSwitchRow(
                                title = "Bolehkan Perkecil (Minimize) Proses",
                                subtitle = "Sembunyikan dialog proses besar ke ikon lingkaran top bar",
                                checked = store.allowMinimizeTasks,
                                onCheckedChange = { store.setV3Setting("allow_min_task", it) },
                            )
                            FeatureSwitchRow(
                                title = "Mesin Arsip Paralel (Fast Engine)",
                                subtitle = "Gunakan multi-threading & buffer besar untuk kompresi/ekstraksi",
                                checked = store.fastEngineParallel,
                                onCheckedChange = { store.setV3Setting("fast_engine", it) },
                            )
                            FeatureSwitchRow(
                                title = "Preview Cepat Teks & Gambar Arsip",
                                subtitle = "Buka berkas di dalam arsip secara lazy tanpa ekstrak penuh",
                                checked = store.archivePreviewEnabled,
                                onCheckedChange = { store.setV3Setting("arc_preview", it) },
                            )

                            Text("FITUR GZ MANAGER • JIZE EDITION", color = t.accent, fontSize = st.subSp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = st.sectionHeadTopPad))
                            FeatureSwitchRow(
                                title = "Tooltip Tekan-Lama (Long-Press)",
                                subtitle = "Tahan tombol toolbar selama 0,85 detik untuk melihat fungsi lengkapnya",
                                checked = store.tooltipsEnabled,
                                onCheckedChange = { store.setV3Setting("tooltips", it) },
                            )
                            FeatureSwitchRow(
                                title = "Samakan dengan Wallpaper",
                                subtitle = "Jadikan wallpaper aktif atau skin sebagai latar belakang utama",
                                checked = store.syncWithWallpaper,
                                onCheckedChange = { store.setV3Setting("sync_wallpaper", it) },
                            )
                            ModalRow(
                                icon = Icons.Rounded.Palette,
                                label = "Ganti Ikon Launcher (6 Gaya)",
                                onClick = { ops.openIconSwitcher() },
                            )
                            ModalRow(
                                icon = Icons.Rounded.Info,
                                label = "Tentang & Ikon 3D Interaktif",
                                onClick = { ops.openAbout() },
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) {
                                Text("Selesai", color = t.accent, fontWeight = FontWeight.Bold, fontSize = dt.bodySp)
                            }
                        }
                    }

                    is ActiveModal.ErrorDialog -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = t.error, modifier = Modifier.size(22.dp))
                            Text(modal.title, color = t.error, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        }
                        SelectionContainer {
                            Text(modal.message, color = t.palette.text, fontSize = 12.sp)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            if (ui.featureSettings.debugLoggingEnabled) {
                                TextButton(onClick = { ops.openDebugPanel() }) {
                                    Text("Buka Log", color = t.accent)
                                }
                            }
                            TextButton(onClick = { ops.dismissModal() }) {
                                Text("Tutup", color = t.palette.text, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    ActiveModal.ToolsMenu -> {
                        ModalTitle("Alat File & Sistem")
                        LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { ModalRow(Icons.Rounded.Cloud, "Klien Jaringan (FTP / SFTP / SMB / WebDAV / S3)") { ops.openNetworkClient() } }
                            item { ModalRow(Icons.Rounded.Wifi, "Transfer Wi-Fi LAN P2P") { ops.openLanTransfer() } }
                            item { ModalRow(Icons.Rounded.Http, "Server File HTTP (Wi-Fi)") { ops.openHttpServer() } }
                            item { ModalRow(Icons.Rounded.Apps, "Ekstrak Aplikasi Terpasang") { ops.openInstalledApps() } }
                            item { ModalRow(Icons.Rounded.Terminal, "Command Shell Terminal") { ops.openCommandShell(null) } }
                            item { ModalRow(Icons.Rounded.AdminPanelSettings, "Akses /Android/data (Shizuku)") { ops.openShizukuBrowser() } }
                            item { ModalRow(Icons.Rounded.Compare, "Bandingkan File (Teks / ZIP / APK / DEX)") { ops.openDiffFromSelection() } }
                            item { ModalRow(Icons.Rounded.Storage, "Editor Database SQLite") { ops.openSqliteFromSelection() } }
                            item { ModalRow(Icons.Rounded.DeleteOutline, "Tempat sampah (Tab)") { ops.openTrash() } }
                            item { ModalRow(Icons.Rounded.History, "File terbaru") { ops.openRecent() } }
                            item { ModalRow(Icons.Rounded.PieChart, "Ukuran isi folder ini") { ops.analyzeSizes() } }
                            item { ModalRow(Icons.Rounded.CleaningServices, "Cari duplikat & sampah") { ops.scanJunk() } }
                        }
                    }

                    is ActiveModal.RecentDialog -> {
                        ModalTitle("File Terbaru")
                        LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(modal.paths) { path ->
                                ModalRow(Icons.AutoMirrored.Rounded.InsertDriveFile, File(path).name + "\n" + path) {
                                    ops.dismissModal()
                                    ops.openFile(File(path))
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { ops.clearRecent() }) { Text("Bersihkan Riwayat", color = t.accent) }
                            TextButton(onClick = { ops.dismissModal() }) { Text("Tutup", color = t.palette.muted) }
                        }
                    }

                    is ActiveModal.SearchPrompt -> {
                        var query by remember { mutableStateOf(modal.initialFilter) }
                        var scope by remember { mutableStateOf(SearchScope.FOLDER) }
                        var includeSubdirs by remember { mutableStateOf(true) }
                        var showAdvanced by remember { mutableStateOf(false) }
                        var includeHidden by remember { mutableStateOf(modal.defaultHidden) }
                        var searchContent by remember { mutableStateOf(false) }
                        var searchZip by remember { mutableStateOf(false) }
                        var historyMenuOpen by remember { mutableStateOf(false) }

                        val targetRoot = when (scope) {
                            SearchScope.FOLDER -> modal.dir
                            SearchScope.STORAGE -> modal.storageRoot
                            SearchScope.ROOT -> File("/")
                        }

                        ModalTitle(if (modal.isZip) "Cari di Arsip ZIP" else "Cari File")
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                placeholder = {
                                    Text(
                                        if (ui.featureSettings.wildcardSearch) "Kata kunci, *.apk, atau img_?.png"
                                        else "Nama berkas, folder, atau .ekstensi",
                                        fontSize = 12.sp,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Box {
                                IconButton(onClick = { historyMenuOpen = true }) {
                                    Icon(
                                        Icons.Rounded.ArrowDropDown,
                                        contentDescription = "Riwayat pencarian",
                                        tint = t.accent,
                                    )
                                }
                                DropdownMenu(
                                    expanded = historyMenuOpen,
                                    onDismissRequest = { historyMenuOpen = false },
                                ) {
                                    if (ui.searchHistory.isEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("Belum ada riwayat", color = t.palette.muted, fontSize = mt.dropdownTextSp) },
                                            contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                                            onClick = { historyMenuOpen = false },
                                        )
                                    } else {
                                        ui.searchHistory.forEach { item ->
                                            DropdownMenuItem(
                                                text = {
                                                    Row(
                                                        Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                    ) {
                                                        Text(
                                                            item,
                                                            color = t.palette.text,
                                                            fontSize = mt.dropdownTextSp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        IconButton(
                                                            onClick = { ops.removeSearchHistoryItem(item) },
                                                        ) {
                                                            Icon(
                                                                Icons.Rounded.Close,
                                                                contentDescription = "Hapus riwayat",
                                                                tint = t.palette.muted,
                                                                modifier = Modifier.size(mt.dropdownIconSize),
                                                            )
                                                        }
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                                                onClick = {
                                                    query = item
                                                    historyMenuOpen = false
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (ui.featureSettings.wildcardSearch) {
                            Text(
                                "Wildcard aktif: * (banyak karakter), ? (1 karakter)",
                                color = t.accent,
                                fontSize = 10.sp,
                            )
                        }
                        if (!modal.isZip) {
                            Text("Lingkup pencarian:", color = t.palette.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(SearchScope.entries) { sc ->
                                    FilterChip(
                                        selected = scope == sc,
                                        onClick = { scope = sc },
                                        label = { Text(sc.label, fontSize = 11.sp, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = t.accent.copy(alpha = 0.22f),
                                            selectedLabelColor = t.accent,
                                        ),
                                    )
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { includeSubdirs = !includeSubdirs },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = includeSubdirs, onCheckedChange = { includeSubdirs = it })
                                Text("Cari subdirektori", color = t.palette.text, fontSize = 12.sp)
                            }
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { showAdvanced = !showAdvanced },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = showAdvanced, onCheckedChange = { showAdvanced = it })
                                Text("Pencarian lanjutan", color = t.palette.text, fontSize = 12.sp)
                            }
                            if (showAdvanced) {
                                Column(Modifier.padding(start = 16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = includeHidden, onCheckedChange = { includeHidden = it })
                                        Text("Sertakan file tersembunyi (.)", color = t.palette.text, fontSize = 11.5.sp)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = searchContent, onCheckedChange = { searchContent = it })
                                        Text("Cari isi teks (maks. 1 MB)", color = t.palette.text, fontSize = 11.5.sp)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = searchZip, onCheckedChange = { searchZip = it })
                                        Text("Cari isi arsip ZIP/APK", color = t.palette.text, fontSize = 11.5.sp)
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) { Text("Batal", color = t.palette.muted) }
                            TextButton(
                                enabled = query.isNotBlank(),
                                onClick = {
                                    ops.runSearch(
                                        root = targetRoot,
                                        query = query,
                                        searchContent = searchContent,
                                        includeHidden = includeHidden,
                                        searchZip = searchZip,
                                        isZipPane = modal.isZip,
                                        includeSubdirs = includeSubdirs,
                                    )
                                },
                            ) {
                                Text("Cari", color = if (query.isNotBlank()) t.accent else t.palette.muted, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is ActiveModal.SearchResults -> {
                        var localFilter by remember { mutableStateOf("") }
                        val shownHits = remember(modal.hits, localFilter) {
                            val f = localFilter.trim().lowercase()
                            if (f.isEmpty()) modal.hits
                            else modal.hits.filter {
                                it.name.lowercase().contains(f) || (it.file?.path?.lowercase()?.contains(f) == true)
                            }
                        }
                        val pct = (modal.progress.coerceIn(0f, 1f) * 100f).roundToInt()
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Hasil penelusuran (${modal.hits.size})",
                                    color = t.palette.text,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                )
                                Text(
                                    if (modal.scanning) "Memindai $pct% · ${modal.scannedDirs} folder"
                                    else "Selesai · ${modal.scannedDirs} folder · ketuk untuk lokasi",
                                    color = t.palette.muted,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (modal.scanning) {
                                NxLoader(size = 20.dp)
                            }
                            IconButton(onClick = { ops.toggleSearchFullscreen() }) {
                                Icon(
                                    if (modal.isFullscreen) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                                    contentDescription = if (modal.isFullscreen) "Mode dialog" else "Layar penuh",
                                    tint = t.accent,
                                )
                            }
                        }
                        if (modal.scanning) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LinearProgressIndicator(
                                    progress = { modal.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier.weight(1f).height(4.dp).clip(CircleShape),
                                    color = t.accent,
                                    trackColor = t.palette.variant.copy(alpha = 0.45f),
                                )
                                TextButton(onClick = { ops.stopSearch() }) {
                                    Text("Batal", color = t.error, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = localFilter,
                            onValueChange = { localFilter = it },
                            singleLine = true,
                            placeholder = { Text("Saring hasil (${shownHits.size})…", fontSize = 12.sp) },
                            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = t.palette.muted, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val listMod = if (modal.isFullscreen) Modifier.weight(1f) else Modifier.heightIn(max = 290.dp)
                        LazyColumn(listMod, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(shownHits, key = { it.key }) { item ->
                                val relPath = remember(modal.root, item) {
                                    Ops.relativePathFromRoot(modal.root, item)
                                }
                                GlassSurface(
                                    Modifier.fillMaxWidth().combinedClickable(
                                        onClick = { ops.revealSearchHit(item) },
                                        onLongClick = { ops.openSearchHitDirect(item) },
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Row(
                                        Modifier.padding(start = 10.dp, end = 4.dp, top = if (compactUi) 5.dp else 7.dp, bottom = if (compactUi) 5.dp else 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            when {
                                                item.entry.isNotEmpty() -> Icons.Rounded.FolderZip
                                                item.dir -> Icons.Rounded.Folder
                                                else -> Icons.AutoMirrored.Rounded.InsertDriveFile
                                            },
                                            contentDescription = null,
                                            tint = t.accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(item.name, color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(relPath, color = t.palette.muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (!item.dir && item.entry.isEmpty()) {
                                            IconButton(onClick = { ops.openSearchHitDirect(item) }) {
                                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Buka langsung", tint = t.palette.muted, modifier = Modifier.size(17.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        // 4 tombol aksi: [Kiri] Expand, Tab Baru | [Kanan] JERNIH, TUTUP
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { ops.expandSearchToActivePane() },
                                    enabled = modal.hits.isNotEmpty(),
                                ) {
                                    Icon(
                                        Icons.Rounded.OpenInFull,
                                        contentDescription = "Expand ke panel aktif",
                                        tint = if (modal.hits.isNotEmpty()) t.accent else t.palette.muted.copy(0.4f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { ops.openSearchInNewTab() },
                                    enabled = modal.hits.isNotEmpty(),
                                ) {
                                    Icon(
                                        Icons.Rounded.Tab,
                                        contentDescription = "Buka di tab baru",
                                        tint = if (modal.hits.isNotEmpty()) t.accent else t.palette.muted.copy(0.4f),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { ops.clearSearchResults() }) {
                                    Text("JERNIH", color = t.error, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                TextButton(onClick = { ops.dismissModal() }) {
                                    Text("TUTUP", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    is ActiveModal.FolderSizes -> {
                        val total = modal.totalBytes.coerceAtLeast(1L)
                        val idLocale = remember { Locale("id", "ID") }
                        ModalTitle("Ukuran: ${modal.dir.name.ifEmpty { "/" }}")
                        Text(
                            "Total: ${Formatter.formatShortFileSize(ctx, modal.totalBytes)} · ${modal.entries.size} item",
                            color = t.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        LazyColumn(Modifier.heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(modal.entries, key = { it.file.path }) { e ->
                                val ratio = (e.bytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                val pctText = "%.1f".format(idLocale, ratio * 100f)
                                val sizeText = Formatter.formatShortFileSize(ctx, e.bytes)
                                val typeLabel = if (e.file.isDirectory) "Folder" else "File"
                                GlassSurface(
                                    Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    onClick = {
                                        if (e.file.isDirectory) {
                                            ops.jumpTo(e.file)
                                            ops.analyzeSizes(e.file)
                                        }
                                    },
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                if (e.file.isDirectory) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.InsertDriveFile,
                                                contentDescription = null,
                                                tint = t.accent,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Column(Modifier.weight(1f)) {
                                                Text(e.file.name, color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    "$sizeText ($pctText%) • $typeLabel",
                                                    color = t.palette.muted,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        LinearProgressIndicator(
                                            progress = { ratio.coerceAtLeast(0.01f) },
                                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                            color = t.accent,
                                            trackColor = t.palette.variant.copy(alpha = 0.35f),
                                        )
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            if (store.openResultsInTab && modal.entries.isNotEmpty()) {
                                TextButton(
                                    onClick = {
                                        val list = modal.entries.map { e ->
                                            FileItem(
                                                name = e.file.name,
                                                file = e.file,
                                                dir = e.file.isDirectory,
                                                size = e.bytes,
                                                time = e.file.lastModified(),
                                            )
                                        }
                                        ops.openFilesInResultsTab("Ukuran: ${modal.dir.name}", list, modal.dir)
                                    },
                                    modifier = Modifier.testTag("sizes_open_tab_btn"),
                                ) { Text("Buka di Tab Hasil", color = t.accent, fontWeight = FontWeight.Bold) }
                            } else {
                                Spacer(Modifier.size(1.dp))
                            }
                            TextButton(onClick = { ops.dismissModal() }) { Text("Tutup", color = t.accent, fontWeight = FontWeight.Bold) }
                        }
                    }

                    is ActiveModal.JunkResults -> {
                        val checked = remember(modal.entries) { mutableStateListOf(*BooleanArray(modal.entries.size).toTypedArray()) }
                        ModalTitle("${modal.entries.size} temuan sampah/duplikat")
                        LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            itemsIndexed(modal.entries) { idx, e ->
                                val rel = e.file.path.removePrefix(modal.root.path + "/")
                                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = checked[idx], onCheckedChange = { checked[idx] = it })
                                    Column(Modifier.weight(1f)) {
                                        Text(rel, color = t.palette.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            e.reason + if (e.file.isFile) " · ${Formatter.formatShortFileSize(ctx, e.file.length())}" else "",
                                            color = t.palette.muted, fontSize = 11.sp,
                                        )
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { ops.moveToTrash(modal.entries.map { it.file }) }) {
                                Text("Bersihkan", color = t.accent, fontWeight = FontWeight.Bold)
                            }
                            if (store.openResultsInTab && modal.entries.isNotEmpty()) {
                                TextButton(
                                    onClick = {
                                        val list = modal.entries.map { e ->
                                            FileItem(
                                                name = e.file.name,
                                                file = e.file,
                                                dir = e.file.isDirectory,
                                                size = if (e.file.isFile) e.file.length() else 0L,
                                                time = e.file.lastModified(),
                                            )
                                        }
                                        ops.openFilesInResultsTab("Sampah (${modal.entries.size})", list, modal.root)
                                    },
                                    modifier = Modifier.testTag("junk_open_tab_btn"),
                                ) { Text("Tab Hasil", color = t.accent, fontWeight = FontWeight.Bold) }
                            }
                            TextButton(onClick = {
                                val pick = modal.entries.filterIndexed { i, _ -> checked[i] }.map { it.file }
                                if (pick.isNotEmpty()) ops.promptDelete(ui.activePane, pick)
                            }) { Text("Hapus Dipilih", color = t.error) }
                        }
                    }

                    is ActiveModal.PlacesDialog -> {
                        val activePane = ui.panes[ui.activePane]
                        val activeLabel = when {
                            activePane.id == "left" -> "Panel KIRI"
                            activePane.id == "right" -> "Panel KANAN"
                            activePane.kind == PaneKind.TRASH -> "Tempat Sampah"
                            else -> activePane.title
                        }
                        val defaultRoot = Environment.getExternalStorageDirectory().path
                        val isTrashActive = activePane.kind == PaneKind.TRASH
                        val hasCustomHome = !isTrashActive && activePane.homePath.isNotEmpty() && activePane.homePath != defaultRoot
                        ModalTitle("Penyimpanan & Bookmark")
                        LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                GlassSurface(
                                    Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    strong = true,
                                    onClick = { ops.goHome(ui.activePane) },
                                ) {
                                    Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(if (isTrashActive) Icons.Rounded.Lock else Icons.Rounded.Home, contentDescription = null, tint = t.accent, modifier = Modifier.size(18.dp))
                                        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                            Text("Homepage $activeLabel", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            Text(
                                                if (isTrashActive) "Terkunci di daftar utama Tempat Sampah" else activePane.homePath,
                                                color = t.palette.muted,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (hasCustomHome) {
                                            IconButton(onClick = { ops.resetHomeToDefault(ui.activePane) }) {
                                                Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset homepage ke default", tint = t.accent, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                            items(modal.volumes) { v ->
                                ModalRow(Icons.Rounded.Storage, if (v == "/") "Akar Sistem (/)" else v) { ops.jumpTo(File(v)) }
                            }
                            items(modal.bookmarks) { b ->
                                GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), onClick = { ops.jumpTo(File(b)) }) {
                                    Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Bookmarks, contentDescription = null, tint = t.accent, modifier = Modifier.size(18.dp))
                                        Text(b, color = t.palette.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                                        IconButton(onClick = { ops.removeBookmark(b) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Hapus bookmark", tint = t.palette.muted, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is ActiveModal.ConfirmDialog -> {
                        ModalTitle(modal.title)
                        Text(modal.message, color = t.palette.muted, fontSize = 13.sp)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { ops.dismissModal() }) { Text("Batal", color = t.palette.muted) }
                            TextButton(onClick = { ops.dismissModal(); modal.onConfirm() }) {
                                Text(modal.confirmLabel, color = t.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    is ActiveModal.ApkSuite -> ApkSuiteModalContent(modal.file, modal.initialTab, ops)
                    is ActiveModal.DexExplorer -> DexExplorerModalContent(modal.file, ops)
                    is ActiveModal.ArscEditor -> ArscEditorModalContent(modal.file, ops)
                    is ActiveModal.DiffViewer -> DiffViewerModalContent(modal.leftFile, modal.rightFile, ops)
                    ActiveModal.NetworkClient -> NetworkClientModalContent(ops)
                    ActiveModal.HttpServer -> HttpServerModalContent(ops)
                    is ActiveModal.CommandShell -> CommandShellModalContent(modal.scriptFile, ops)
                    is ActiveModal.SqliteViewer -> SqliteViewerModalContent(modal.file, ops)
                    ActiveModal.ShizukuBrowser -> ShizukuDataModalContent(ops)
                    ActiveModal.InstalledApps -> InstalledAppsModalContent(ops)
                    is ActiveModal.OtaPayload -> OtaPayloadModalContent(modal.file, ops)
                    ActiveModal.LanTransfer -> LanTransferModalContent(ops)
                }
            }
        }
    }
}

@Composable
private fun ModalTitle(text: String) {
    val dt = NxCompact.tokens.dialog
    Text(
        text,
        color = Nx.tokens.palette.text,
        fontWeight = FontWeight.ExtraBold,
        fontSize = dt.titleSp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ModalRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val t = Nx.tokens
    val mt = NxCompact.tokens.menu
    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(mt.rowCorner), onClick = onClick) {
        Row(
            Modifier.padding(
                horizontal = mt.rowPadH,
                vertical = mt.rowPadV,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(mt.rowSpacing),
        ) {
            Icon(icon, contentDescription = null, tint = t.accent, modifier = Modifier.size(mt.iconSize))
            Text(label, color = t.palette.text, fontSize = mt.textSp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FeatureSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    indented: Boolean = false,
) {
    val t = Nx.tokens
    val st = NxCompact.tokens.settings
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = if (indented) st.indentStart else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 6.dp)) {
            Text(title, color = t.palette.text, fontSize = st.titleSp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = t.palette.muted, fontSize = st.subSp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.scale(st.switchScale),
        )
    }
}

@Composable
private fun MultiRenameDialogContent(
    files: List<File>,
    ui: OpsUi,
    ops: Ops,
) {
    val t = Nx.tokens
    var patternVal by remember { mutableStateOf(TextFieldValue("{P}{S}", TextRange(6))) }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var useRegex by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }
    var showTagMenu by remember { mutableStateOf(false) }
    var previews by remember { mutableStateOf<List<MultiRenamePreviewItem>>(emptyList()) }
    var previewErr by remember { mutableStateOf<String?>(null) }

    if (!showPreview) {
        ModalTitle("Multi-rename (${files.size} item)")
        Column(
            Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MrPatternHistoryField(
                label = "Pola Nama",
                value = patternVal,
                onValueChange = { patternVal = it },
                history = ui.mrPatternHistory,
                onDeleteHistory = { ops.removeMrHistory(Ops.MR_HIST_PATTERN, it) },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MrStringHistoryField(
                    label = "Teks untuk ditemukan",
                    value = findText,
                    onValueChange = { findText = it },
                    history = ui.mrFindHistory,
                    onDeleteHistory = { ops.removeMrHistory(Ops.MR_HIST_FIND, it) },
                    modifier = Modifier.weight(1f),
                )
                MrStringHistoryField(
                    label = "Ubah dengan",
                    value = replaceText,
                    onValueChange = { replaceText = it },
                    history = ui.mrReplaceHistory,
                    onDeleteHistory = { ops.removeMrHistory(Ops.MR_HIST_REPLACE, it) },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Temukan dan ganti menggunakan regex",
                    color = t.palette.text,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = useRegex, onCheckedChange = { useRegex = it })
            }
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                Text(
                    "{P}: Nama tanpa ekstensi • {S}: Ekstensi (.ext) • {1}: Nomor urut (1, 2..) • {z8}: Nol di depan (08, 09..)",
                    color = t.palette.muted,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box {
                GlassSurface(
                    Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    onClick = { showTagMenu = true },
                ) {
                    Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text("{ }", color = t.accent, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                }
                val mtDrop = NxCompact.tokens.menu
                DropdownMenu(expanded = showTagMenu, onDismissRequest = { showTagMenu = false }) {
                    val tags = listOf(
                        "{P}" to "{P} — Nama file/folder",
                        "{S}" to "{S} — Ekstensi (.ext)",
                        "{1}" to "{1} — Nomor urut (1, 2, 3..)",
                        "{z1}" to "{z1} — Nomor nol di depan (01, 02..)",
                    )
                    tags.forEach { (tok, lbl) ->
                        DropdownMenuItem(
                            text = { Text(lbl, fontSize = mtDrop.dropdownTextSp) },
                            contentPadding = PaddingValues(horizontal = mtDrop.dropdownPadH, vertical = mtDrop.dropdownPadV),
                            onClick = {
                                showTagMenu = false
                                val cur = patternVal.text
                                val start = patternVal.selection.min.coerceIn(0, cur.length)
                                val end = patternVal.selection.max.coerceIn(0, cur.length)
                                val updated = cur.substring(0, start) + tok + cur.substring(end)
                                val caret = start + tok.length
                                patternVal = TextFieldValue(updated, TextRange(caret))
                            },
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { ops.dismissModal() }) {
                    Text("BATAL", color = t.palette.muted, fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = {
                        val (res, err) = Ops.buildMultiRenamePreview(files, patternVal.text, findText, replaceText, useRegex)
                        if (err != null) {
                            ops.toast(err)
                        } else {
                            previews = res
                            previewErr = if (res.any { it.error != null }) "Beberapa item bentrok atau tidak valid" else null
                            showPreview = true
                        }
                    },
                ) {
                    Text("PRATINJAU", color = t.accent, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    } else {
        ModalTitle("Pratinjau Multi-rename (${previews.size} item)")
        if (previewErr != null) {
            Text(previewErr!!, color = t.error, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(previews) { _, item ->
                val changed = item.oldName != item.newName
                GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.oldName, color = t.palette.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "→ ${item.newName}",
                            color = when {
                                item.error != null -> t.error
                                changed -> t.accent
                                else -> t.palette.text
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (item.error != null) {
                            Text(item.error, color = t.error, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { showPreview = false }) { Text("KEMBALI", color = t.palette.muted) }
            TextButton(
                enabled = previewErr == null,
                onClick = {
                    ops.applyMultiRenamePattern(files, patternVal.text, findText, replaceText, useRegex)
                },
            ) {
                Text("OK / Terapkan", color = if (previewErr == null) t.accent else t.palette.muted, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun MrPatternHistoryField(
    label: String,
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    history: List<String>,
    onDeleteHistory: (String) -> Unit,
) {
    val t = Nx.tokens
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label, fontSize = 11.sp) },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Riwayat $label", tint = t.accent)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        val mt = NxCompact.tokens.menu
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (history.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("Belum ada riwayat", color = t.palette.muted, fontSize = mt.dropdownTextSp) },
                    contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                    onClick = { expanded = false },
                )
            } else {
                history.forEach { entry ->
                    DropdownMenuItem(
                        text = {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(entry, fontSize = mt.dropdownTextSp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onDeleteHistory(entry) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Hapus riwayat", tint = t.palette.muted, modifier = Modifier.size(mt.dropdownIconSize))
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                        onClick = {
                            expanded = false
                            onValueChange(TextFieldValue(entry, TextRange(entry.length)))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MrStringHistoryField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    history: List<String>,
    onDeleteHistory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = Nx.tokens
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Riwayat $label", tint = t.accent)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        val mt = NxCompact.tokens.menu
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (history.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("Belum ada riwayat", color = t.palette.muted, fontSize = mt.dropdownTextSp) },
                    contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                    onClick = { expanded = false },
                )
            } else {
                history.forEach { entry ->
                    DropdownMenuItem(
                        text = {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(entry, fontSize = mt.dropdownTextSp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onDeleteHistory(entry) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Hapus riwayat", tint = t.palette.muted, modifier = Modifier.size(mt.dropdownIconSize))
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = mt.dropdownPadH, vertical = mt.dropdownPadV),
                        onClick = {
                            expanded = false
                            onValueChange(entry)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageRecoveryDialog(
    modal: ActiveModal.StorageRecovery,
    ui: OpsUi,
    ops: Ops,
    store: NxThemeStore,
) {
    val t = Nx.tokens
    val dt = NxCompact.tokens.dialog
    var showDestPicker by remember { mutableStateOf(false) }

    if (showDestPicker) {
        com.nexfm.dest.DestinationPicker(
            thisPane = modal.thisPaneDir,
            otherPane = modal.otherPaneDir,
            container = t.palette.surface.copy(alpha = store.dialogBgOpacity.coerceIn(0.82f, 1f)),
            text = t.palette.text,
            accent = t.accent,
            onDismiss = { showDestPicker = false },
            onPick = { chosen ->
                showDestPicker = false
                ops.dismissModal()
                modal.onPickOtherDest(chosen)
            },
        )
        return
    }

    Dialog(
        onDismissRequest = { ops.dismissModal() },
        properties = DialogProperties(usePlatformDefaultWidth = true),
    ) {
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(dt.corner), strong = true) {
            Column(
                Modifier
                    .background(t.palette.surface.copy(alpha = store.dialogBgOpacity.coerceIn(0.82f, 1f)))
                    .padding(dt.pad)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Izin penyimpanan diperlukan",
                        tint = t.error,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Akses Tulis Dibatasi (${modal.operation})",
                            color = t.palette.text,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.5.sp,
                        )
                        Text(
                            text = modal.targetDir.absolutePath,
                            color = t.palette.muted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Text(
                    text = modal.detailMessage,
                    color = t.palette.text,
                    fontSize = 12.5.sp,
                )

                val statusLabel = if (ui.hasPermission) {
                    "Status Izin Semua File: Aktif (coba SAF atau pilih folder lain)"
                } else {
                    "Status Izin Semua File: Belum aktif"
                }
                Text(
                    text = statusLabel,
                    color = if (ui.hasPermission) t.accent else t.error,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!ui.hasPermission) {
                        PrimaryButton(
                            text = "Buka Izin Semua File",
                            onClick = { ops.requestStoragePermission() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("storage_recovery_grant_all_btn"),
                        )
                    }
                    OutlinedButton(
                        onClick = { ops.requestSafAccess(modal.targetDir.absolutePath) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("storage_recovery_saf_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = "Berikan akses folder SAF",
                            tint = t.accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(8.dp))
                        Text("Berikan Akses Folder (SAF)", color = t.accent, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { showDestPicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("storage_recovery_pick_dest_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = "Pilih folder tujuan lain",
                            tint = t.palette.text,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(8.dp))
                        Text("Pilih Folder Tujuan Lain", color = t.palette.text, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { ops.dismissModal() },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("storage_recovery_cancel_btn"),
                    ) {
                        Text("Batal", color = t.palette.muted)
                    }
                    TextButton(
                        onClick = {
                            ops.dismissModal()
                            modal.onRetrySameDir()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("storage_recovery_retry_btn"),
                    ) {
                        Text("Coba Lagi", color = t.accent, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}


