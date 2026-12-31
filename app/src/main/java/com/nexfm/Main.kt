package com.nexfm

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.East
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.West
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.CompositionLocalProvider
import com.nexfm.dest.OpNotifier
import com.nexfm.ui.background.NexoraBackground
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.theme.CompactUiTokens
import com.nexfm.ui.theme.LocalCompactUi
import com.nexfm.ui.theme.NexoraTheme
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.NxCompact
import com.nexfm.ui.theme.SkinIconProvider
import com.nexfm.ui.theme.skinIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

class Main : ComponentActivity() {
    private val ops: Ops by viewModels()

    private var lastHandledSkinKey: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lastHandledSkinKey = savedInstanceState?.getString("last_skin_intent_key")
        ops.onOpenEditor = { f -> startActivity(Intent(this, Edit::class.java).putExtra("path", f.path)) }
        ops.onOpenViewer = { f -> startActivity(Intent(this, View::class.java).putExtra("path", f.path)) }
        ops.onOpenViewerMode = { f, mode ->
            startActivity(Intent(this, View::class.java).putExtra("path", f.path).putExtra("mode", mode))
        }
        ops.onOpenVideo = { f -> startActivity(Intent(this, Vid::class.java).putExtra("path", f.path)) }
        ops.onLaunchIntent = { i -> startActivity(i) }

        val store = App.theme(this)
        handleIncomingSkinIntent(intent, store)
        setContent {
            NexoraTheme(store) {
                val ui by ops.ui.collectAsStateWithLifecycle()
                val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                    ops.updatePermissionState()
                }
                var pendingSafRoot by remember { mutableStateOf<String?>(null) }
                val safLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
                    val root = pendingSafRoot
                    val uri = res.data?.data
                    if (res.resultCode == RESULT_OK && root != null && uri != null) {
                        ops.onSafTreeGranted(root, uri)
                    }
                    pendingSafRoot = null
                }

                val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
                LaunchedEffect(store.notifyOpFailure) {
                    ops.onNotifyFailure = { report ->
                        if (store.notifyOpFailure) {
                            val shown = OpNotifier.failure(this@Main, report)
                            if (!shown) TaskQueueManager.pendingFailureReport = report
                        }
                    }
                    if (store.notifyOpFailure && Build.VERSION.SDK_INT >= 33) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@Main,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        if (!granted) notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                LaunchedEffect(Unit) {
                    ops.onRequestSafTree = { rootPath, intent ->
                        pendingSafRoot = rootPath
                        safLauncher.launch(intent)
                    }
                    ops.onRequestStoragePermission = {
                        if (Build.VERSION.SDK_INT >= 30) {
                            startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:$packageName"),
                                ),
                            )
                        } else {
                            permLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        }
                    }
                }

                // Deteksi otomatis saat SD Card / USB OTG dipasang atau dicabut
                DisposableEffect(this) {
                    val receiver = object : BroadcastReceiver() {
                        override fun onReceive(context: Context?, intent: Intent?) {
                            ops.refreshVolumes()
                            ops.refresh()
                        }
                    }
                    val mediaFilter = IntentFilter().apply {
                        addAction(Intent.ACTION_MEDIA_MOUNTED)
                        addAction(Intent.ACTION_MEDIA_UNMOUNTED)
                        addAction(Intent.ACTION_MEDIA_EJECT)
                        addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
                        addDataScheme("file")
                    }
                    val usbFilter = IntentFilter().apply {
                        addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                        addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
                    }
                    ContextCompat.registerReceiver(this@Main, receiver, mediaFilter, ContextCompat.RECEIVER_EXPORTED)
                    ContextCompat.registerReceiver(this@Main, receiver, usbFilter, ContextCompat.RECEIVER_EXPORTED)
                    onDispose {
                        runCatching { unregisterReceiver(receiver) }
                    }
                }

                var showTheme by remember { mutableStateOf(false) }
                var showCreateChoice by remember { mutableStateOf(false) }
                var showDrawer by remember { mutableStateOf(false) }
                var showHistorySheet by remember { mutableStateOf(false) }
                var barsHiddenByScroll by remember { mutableStateOf(false) }

                LaunchedEffect(ui.fullScreen) {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (ui.fullScreen) {
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                        barsHiddenByScroll = false
                    } else {
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                }

                LaunchedEffect(ui.activePane, store.autoHideBars, ui.densityConfig.autoHideBars) {
                    barsHiddenByScroll = false
                }

                val backGuard = rememberDoubleBackGuard()
                BackHandler {
                    when {
                        ui.busy != null && !ui.busyMinimized -> {
                            backGuard.onBackPress(this@Main, { ops.toast(it) }) {
                                ops.cancelAllRunningTasks()
                            }
                        }
                        showHistorySheet -> showHistorySheet = false
                        showDrawer -> showDrawer = false
                        showCreateChoice -> showCreateChoice = false
                        showTheme -> showTheme = false
                        !ops.handleBack() -> {
                            if (ops.hasAnyRunningProcess()) {
                                backGuard.onBackPress(this@Main, { ops.toast(it) }) {
                                    ops.cancelAllRunningTasks()
                                }
                            } else {
                                finish()
                            }
                        }
                    }
                }

                val compactTokens = remember(ui.featureSettings) { CompactUiTokens.from(ui.featureSettings) }
                val tooltipState = remember { GzTooltipState() }
                LaunchedEffect(store.tooltipsEnabled) {
                    tooltipState.isEnabled = store.tooltipsEnabled
                    if (!store.tooltipsEnabled) tooltipState.dismiss()
                }
                CompositionLocalProvider(
                    LocalCompactUi provides compactTokens,
                    LocalGzTooltipState provides tooltipState,
                ) {
                GzTooltipHost(tooltipState) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    NexoraBackground()

                    val isLandscape = maxWidth > maxHeight
                    val isShortScreen = maxHeight < 500.dp
                    val compactLandscape = isLandscape || isShortScreen
                    val showFullScreenBtnInHeader = isLandscape || maxWidth >= 420.dp
                    val activePaneUi = ui.panes[ui.activePane]
                    val inSelection = activePaneUi.sel.isNotEmpty()
                    val superCompactTopBar = ui.densityConfig.superCompactMode || ui.fullScreen || ui.featureSettings.compactTopBarTabs
                    val superCompactBottomBar = ui.densityConfig.superCompactMode || ui.fullScreen || ui.featureSettings.compactBottomBatchTools
                    val superCompactBars = superCompactTopBar
                    val autoHideEnabled = store.autoHideBars && ui.densityConfig.autoHideBars
                    val hideTopByScroll = barsHiddenByScroll && autoHideEnabled && !inSelection && (store.autoHideTarget == "both" || store.autoHideTarget == "top")
                    val hideBottomByScroll = barsHiddenByScroll && autoHideEnabled && !inSelection && (store.autoHideTarget == "both" || store.autoHideTarget == "bottom")
                    val showTopBar = !hideTopByScroll
                    val showBottomBar = !hideBottomByScroll
                    val showFloatingExitChip = ui.fullScreen && !showTheme && (!showTopBar || !showFullScreenBtnInHeader)

                    val maxLeftPage = (ui.panes.size - 2).coerceAtLeast(0)
                    val pagerState = rememberPagerState(
                        initialPage = (ui.activePane - 1).coerceIn(0, maxLeftPage),
                        pageCount = { ui.panes.size },
                    )

                    LaunchedEffect(ui.activePane, ui.panes.size) {
                        if (pagerState.isScrollInProgress) return@LaunchedEffect
                        val targetLeft = when {
                            ui.activePane < pagerState.currentPage -> ui.activePane
                            ui.activePane > pagerState.currentPage + 1 -> ui.activePane - 1
                            else -> pagerState.currentPage
                        }.coerceIn(0, maxLeftPage)
                        if (targetLeft != pagerState.currentPage || pagerState.currentPageOffsetFraction != 0f) {
                            pagerState.animateScrollToPage(targetLeft)
                        }
                    }

                    val rootInsetsMod = if (ui.fullScreen) {
                        Modifier.displayCutoutPadding()
                    } else {
                        Modifier.safeDrawingPadding()
                    }

                    Column(
                        Modifier
                            .fillMaxSize()
                            .then(rootInsetsMod),
                    ) {
                        if (!showTheme) {
                            AnimatedVisibility(
                                visible = showTopBar,
                                enter = slideInVertically(initialOffsetY = { -it }) + expandVertically() + fadeIn(),
                                exit = slideOutVertically(targetOffsetY = { -it }) + shrinkVertically() + fadeOut(),
                            ) {
                                Column {
                                    MainTopBar(
                                        ui = ui,
                                        ops = ops,
                                        store = store,
                                        pagerState = pagerState,
                                        compactLandscape = compactLandscape,
                                        superCompactBar = superCompactBars,
                                        showFullScreenButton = showFullScreenBtnInHeader,
                                        onOpenDrawer = { showDrawer = true },
                                        onOpenTheme = { showTheme = true },
                                    )
                                    if (store.showTopBarFilters || store.showQuickCompareSync) {
                                        QuickFilterChipsBar(
                                            selectedFilter = ui.quickFilter,
                                            compareActive = ui.compareMode,
                                            showCompareButton = store.showQuickCompareSync && ui.panes.size >= 2,
                                            onSelectFilter = { ops.setQuickFilter(it) },
                                            onToggleCompare = { ops.toggleCompareMode() },
                                        )
                                    }
                                }
                            }
                            if (!ui.hasPermission && !ui.fullScreen) {
                                PermissionBanner(
                                    onGrant = {
                                        if (Build.VERSION.SDK_INT >= 30) {
                                            startActivity(
                                                Intent(
                                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                                    Uri.parse("package:$packageName"),
                                                ),
                                            )
                                        } else {
                                            permLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                        }
                                    },
                                )
                            }
                            BoxWithConstraints(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = if (ui.fullScreen) 2.dp else if (compactLandscape) 4.dp else 8.dp,
                                        vertical = if (ui.fullScreen || compactLandscape) 2.dp else 4.dp,
                                    ),
                            ) {
                                val paneGap = if (compactLandscape) 2.dp else 6.dp
                                val singleIdx = ui.singlePaneIndex?.takeIf { it in ui.panes.indices }
                                if (singleIdx != null) {
                                    val spane = ui.panes[singleIdx]
                                    val oppItems = ui.panes.getOrNull(ops.oppositeIdx(spane.index))?.items.orEmpty()
                                    PaneCard(
                                        pane = spane,
                                        active = spane.index == ui.activePane,
                                        oppositeIdx = ops.oppositeIdx(spane.index),
                                        highlight = ui.highlightTarget,
                                        densityConfig = ui.densityConfig,
                                        showDirInfo = ui.featureSettings.showDirInfo,
                                        autoRgbHighlight = ui.featureSettings.autoRgbHighlight,
                                        compactLandscape = compactLandscape,
                                        superCompactBar = superCompactBars,
                                        fullScreen = ui.fullScreen,
                                        showSinglePaneBtn = store.showFullSinglePaneButton,
                                        isSinglePane = true,
                                        scrollSensitivityPx = store.autoHideSensitivityPx,
                                        quickFilter = ui.quickFilter,
                                        compareMode = ui.compareMode,
                                        oppositeItems = oppItems,
                                        onScrollDirection = { hide ->
                                            if (autoHideEnabled && !inSelection) {
                                                barsHiddenByScroll = hide
                                            }
                                        },
                                        ops = ops,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    val paneWidth = if (ui.panes.size <= 1) maxWidth else (maxWidth - paneGap) / 2
                                    HorizontalPager(
                                        state = pagerState,
                                        pageSize = PageSize.Fixed(paneWidth),
                                        pageSpacing = paneGap,
                                        userScrollEnabled = false,
                                        beyondViewportPageCount = 2,
                                        key = { idx -> ui.panes.getOrNull(idx)?.id ?: idx },
                                        modifier = Modifier.fillMaxSize(),
                                    ) { idx ->
                                        val pane = ui.panes.getOrNull(idx) ?: return@HorizontalPager
                                        val oppItems = ui.panes.getOrNull(ops.oppositeIdx(pane.index))?.items.orEmpty()
                                        Row(Modifier.fillMaxSize()) {
                                            PaneCard(
                                                pane = pane,
                                                active = pane.index == ui.activePane,
                                                oppositeIdx = ops.oppositeIdx(pane.index),
                                                highlight = ui.highlightTarget,
                                                densityConfig = ui.densityConfig,
                                                showDirInfo = ui.featureSettings.showDirInfo,
                                                autoRgbHighlight = ui.featureSettings.autoRgbHighlight,
                                                compactLandscape = compactLandscape,
                                                superCompactBar = superCompactBars,
                                                fullScreen = ui.fullScreen,
                                                showSinglePaneBtn = store.showFullSinglePaneButton,
                                                isSinglePane = false,
                                                scrollSensitivityPx = store.autoHideSensitivityPx,
                                                quickFilter = ui.quickFilter,
                                                compareMode = ui.compareMode,
                                                oppositeItems = oppItems,
                                                onScrollDirection = { hide ->
                                                    if (autoHideEnabled && !inSelection) {
                                                        barsHiddenByScroll = hide
                                                    }
                                                },
                                                ops = ops,
                                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                            )
                                            if (compactLandscape && idx < ui.panes.lastIndex) {
                                                Box(
                                                    Modifier
                                                        .width(1.dp)
                                                        .fillMaxHeight()
                                                        .padding(vertical = 8.dp)
                                                        .background(Nx.tokens.palette.text.copy(alpha = 0.14f)),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            AnimatedVisibility(
                                visible = showBottomBar,
                                enter = slideInVertically(initialOffsetY = { it }) + expandVertically() + fadeIn(),
                                exit = slideOutVertically(targetOffsetY = { it }) + shrinkVertically() + fadeOut(),
                            ) {
                                MtBottomBar(
                                    pane = activePaneUi,
                                    ops = ops,
                                    compactLandscape = compactLandscape,
                                    superCompactBar = superCompactBottomBar,
                                    onCreate = { showCreateChoice = true },
                                    onOpenHistorySheet = { showHistorySheet = true },
                                )
                            }
                        } else {
                            ThemeScreen(
                                store = store,
                                bottomPad = PaddingValues(bottom = 16.dp),
                                densityConfig = ui.densityConfig,
                                featureSettings = ui.featureSettings,
                                onSetCompactPreset = { ops.setCompactPreset(it) },
                                onSetRowTextSp = { ops.setRowTextSp(it) },
                                onSetRowPaddingDp = { ops.setRowPaddingDp(it) },
                                onSetShowFolderCounts = { ops.setShowFolderCounts(it) },
                                onSetCompactUiMaster = { ops.setCompactUiMaster(it) },
                                onSetCompactDrawer = { ops.setCompactDrawer(it) },
                                onSetCompactMenusPopups = { ops.setCompactMenusPopups(it) },
                                onSetCompactDialogsSheets = { ops.setCompactDialogsSheets(it) },
                                onSetCompactTopBarTabs = { ops.setCompactTopBarTabs(it) },
                                onSetCompactBottomBatchTools = { ops.setCompactBottomBatchTools(it) },
                                onSetCompactSettingsList = { ops.setCompactSettingsList(it) },
                                onSetAutoHideBars = { ops.setAutoHideBars(it) },
                                onSetAutoRgbHighlight = { ops.setAutoRgbHighlight(it) },
                                onBack = { showTheme = false },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (showFloatingExitChip) {
                        GlassSurface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .displayCutoutPadding()
                                .padding(top = if (showTopBar) 52.dp else 6.dp, end = 8.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("exit_fullscreen_chip"),
                            shape = CircleShape,
                            strong = true,
                            onClick = { ops.setFullScreen(false) },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.FullscreenExit,
                                    contentDescription = "Keluar Full Screen",
                                    tint = Nx.tokens.accent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    "Keluar",
                                    color = Nx.tokens.palette.text,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    MiniAudioCard(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = if (showBottomBar) (if (superCompactBottomBar || compactLandscape) 52.dp else 74.dp) else 12.dp),
                    )

                    PdfTtsIslandBar(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 56.dp),
                    )

                    LocalStorageDrawer(
                        visible = showDrawer,
                        ui = ui,
                        ops = ops,
                        onDismiss = { showDrawer = false },
                        onFinishApp = { finish() },
                    )

                    DraggableHistoryBookmarkSheet(
                        visible = showHistorySheet,
                        ui = ui,
                        ops = ops,
                        onDismiss = { showHistorySheet = false },
                    )

                    if (showCreateChoice) {
                        val activePane = ui.panes[ui.activePane]
                        CreateDialog(
                            canCreateFiles = activePane.kind == PaneKind.FOLDER && activePane.zip == null,
                            onDismiss = { showCreateChoice = false },
                            onCreate = { isFolder, name ->
                                showCreateChoice = false
                                ops.createFolderOrFile(activePane.dir, isFolder, name)
                            },
                            onNewFolderTab = {
                                showCreateChoice = false
                                ops.addNewTab(PaneKind.FOLDER)
                            },
                            onNewTrashTab = {
                                showCreateChoice = false
                                ops.openTrash()
                            },
                        )
                    }

                    ModalHost(ui = ui, ops = ops, store = store, onFinishApp = { finish() })

                    IncomingSkinHandler.pendingPrompt?.let { pending ->
                        IncomingSkinPromptDialog(
                            item = pending,
                            onApply = {
                                IncomingSkinHandler.pendingPrompt = null
                                IncomingSkinHandler.installWithSafeZip(this@Main, lifecycleScope, pending, store)
                            },
                            onOpenAsArchive = {
                                IncomingSkinHandler.pendingPrompt = null
                                ops.openZip(ui.activePane, pending.zipFile)
                            },
                            onDismiss = {
                                IncomingSkinHandler.pendingPrompt = null
                                pending.zipFile.delete()
                            },
                        )
                    }

                    TaskQueueManager.pendingFailureReport?.let { rep ->
                        val tk = Nx.tokens
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = { TaskQueueManager.pendingFailureReport = null },
                            containerColor = tk.palette.surface,
                            title = {
                                Text(
                                    "${rep.operation} gagal (${rep.failed.size})",
                                    color = tk.error,
                                    fontWeight = FontWeight.Bold,
                                )
                            },
                            text = {
                                androidx.compose.foundation.text.selection.SelectionContainer {
                                    Text(
                                        rep.detail(),
                                        color = tk.palette.text,
                                        fontSize = 11.5.sp,
                                    )
                                }
                            },
                            confirmButton = {
                                androidx.compose.material3.TextButton(onClick = { TaskQueueManager.pendingFailureReport = null }) {
                                    Text("TUTUP", color = tk.accent, fontWeight = FontWeight.Bold)
                                }
                            },
                        )
                    }

                    if (TaskQueueManager.isSheetOpen) {
                        TaskQueueSheet(
                            store = store,
                            onDismiss = { TaskQueueManager.isSheetOpen = false },
                        )
                    }

                    ui.busy?.let { state ->
                        if (!ui.busyMinimized) {
                            BusyOverlay(
                                state = state,
                                allowMinimize = store.allowMinimizeTasks,
                                onMinimize = { ops.minimizeBusy() },
                                onCancel = { ops.cancelBusy() },
                            )
                        }
                    }

                    NexFmNotifHost(
                        message = ui.toast,
                        notifMode = store.notifMode,
                        durationSec = store.notifDurationSec,
                        onDismiss = { ops.clearToast() },
                        modifier = Modifier
                            .align(if (store.notifMode == "snackbar") Alignment.BottomCenter else Alignment.TopCenter)
                            .padding(
                                top = if (store.notifMode == "island") 56.dp else 0.dp,
                                bottom = if (store.notifMode == "snackbar") 72.dp else 0.dp,
                            ),
                    )
                }
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingSkinIntent(intent, App.theme(this))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("last_skin_intent_key", lastHandledSkinKey)
    }

    private fun handleIncomingSkinIntent(intent: Intent?, store: com.nexfm.ui.theme.NxThemeStore) {
        val key = IncomingSkinHandler.intentKey(intent) ?: return
        if (key == lastHandledSkinKey) return
        lastHandledSkinKey = key
        IncomingSkinHandler.handle(this, lifecycleScope, intent, store, ops)
    }

    override fun onResume() {
        super.onResume()
        ops.updatePermissionState()
    }
}

@Composable
private fun MainTopBar(
    ui: OpsUi,
    ops: Ops,
    store: com.nexfm.ui.theme.NxThemeStore,
    pagerState: androidx.compose.foundation.pager.PagerState,
    compactLandscape: Boolean,
    superCompactBar: Boolean,
    showFullScreenButton: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenTheme: () -> Unit,
) {
    val t = Nx.tokens
    val tooltipState = LocalGzTooltipState.current
    val scope = rememberCoroutineScope()
    val active = ui.panes[ui.activePane]
    val pathText = when {
        active.isSearchTab -> "Hasil pencarian: \"${active.searchQuery}\" (${active.items.size})"
        active.isExpandedSearch -> "Hasil: \"${active.searchQuery}\" · ${active.dir.path}"
        active.kind == PaneKind.TRASH -> if (active.canBack) active.dir.path else "Tempat Sampah (${active.items.size} item)"
        active.zip != null -> "${active.zip.name}/${active.prefix}"
        else -> active.dir.path
    }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    var dragStartPage by remember { mutableIntStateOf(0) }
    val latestUi by rememberUpdatedState(ui)
    val topTok = NxCompact.tokens.topBar
    val inlineHeader = compactLandscape || superCompactBar
    val iconSize = when {
        superCompactBar && compactLandscape -> 15.dp
        superCompactBar -> topTok.iconSize.coerceAtMost(16.dp)
        compactLandscape -> 18.dp
        else -> topTok.iconSize
    }

    GlassSurface(
        Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (superCompactBar) 2.dp else if (compactLandscape) 4.dp else topTok.barPadH,
                vertical = if (superCompactBar || compactLandscape) 0.dp else topTok.barPadV,
            )
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta ->
                    dragAccum += delta
                    if (latestUi.panes.size > 2) {
                        pagerState.dispatchRawDelta(-delta)
                    }
                },
                onDragStarted = {
                    dragAccum = 0f
                    dragStartPage = pagerState.currentPage
                },
                onDragStopped = {
                    val threshold = 48f
                    val curUi = latestUi
                    if (curUi.panes.size > 2) {
                        val maxPage = (curUi.panes.size - 2).coerceAtLeast(0)
                        val swipedLeft = dragAccum < -threshold
                        val swipedRight = dragAccum > threshold
                        val targetLeft = when {
                            swipedLeft -> (dragStartPage + 1).coerceIn(0, maxPage)
                            swipedRight -> (dragStartPage - 1).coerceIn(0, maxPage)
                            else -> dragStartPage.coerceIn(0, maxPage)
                        }
                        val nextActive = when {
                            swipedLeft -> {
                                if (targetLeft != dragStartPage) {
                                    if (curUi.activePane < targetLeft) targetLeft else curUi.activePane
                                } else {
                                    (curUi.activePane + 1).coerceAtMost(curUi.panes.lastIndex)
                                }
                            }
                            swipedRight -> {
                                if (targetLeft != dragStartPage) {
                                    if (curUi.activePane > targetLeft + 1) (targetLeft + 1).coerceAtMost(curUi.panes.lastIndex) else curUi.activePane
                                } else {
                                    (curUi.activePane - 1).coerceAtLeast(0)
                                }
                            }
                            else -> curUi.activePane
                        }
                        scope.launch {
                            pagerState.animateScrollToPage(targetLeft)
                            if (nextActive != curUi.activePane) {
                                ops.selectPane(nextActive)
                            }
                        }
                    } else if (curUi.panes.size == 2) {
                        if (dragAccum < -threshold && curUi.activePane != 1) {
                            ops.selectPane(1)
                        } else if (dragAccum > threshold && curUi.activePane != 0) {
                            ops.selectPane(0)
                        }
                    }
                    dragAccum = 0f
                },
            ),
        shape = if (superCompactBar) RoundedCornerShape(12.dp) else CircleShape,
        strong = true,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = if (superCompactBar) 0.dp else 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier
                    .testTag("drawer_button")
                    .gzTooltip(
                        title = "Drawer Penyimpanan & Menu",
                        description = "Buka daftar penyimpanan internal, SD Card, OTG, bookmark, ganti ikon, dan pengaturan GZ Manager.",
                        tooltipState = tooltipState,
                    ),
            ) {
                Icon(Icons.Rounded.Menu, contentDescription = "Drawer lokal", tint = t.palette.text, modifier = Modifier.size(iconSize))
            }
            if (inlineHeader) {
                Row(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { ops.openPlaces() }
                        .padding(horizontal = if (superCompactBar) 2.dp else 4.dp, vertical = 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (superCompactBar) 4.dp else 6.dp),
                ) {
                    Text(
                        "GZ Manager",
                        color = t.palette.text,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (superCompactBar) 10.5.sp else 12.sp,
                        maxLines = 1,
                    )
                    if (ui.panes.size > 2) {
                        Text(
                            "· ${active.title} (${ui.activePane + 1}/${ui.panes.size})",
                            color = t.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (superCompactBar) 9.sp else 10.sp,
                            maxLines = 1,
                        )
                    }
                    Text(
                        pathText,
                        color = t.palette.muted,
                        fontSize = if (superCompactBar) 9.sp else 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { ops.openPlaces() }
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            "GZ Manager",
                            color = t.palette.text,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (ui.panes.size > 2) {
                            Text(
                                "· ${active.title} (${ui.activePane + 1}/${ui.panes.size})",
                                color = t.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Text(
                                "· v2.0 - Jize Custom Skin",
                                color = t.accent.copy(alpha = 0.85f),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        pathText,
                        color = t.palette.muted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (store.showTopBarTaskLoader) {
                TopBarTaskBadge(
                    onClick = {
                        if (ui.busy != null && ui.busyMinimized) {
                            ops.restoreBusy()
                        } else {
                            TaskQueueManager.isSheetOpen = true
                        }
                    },
                )
            }
            IconButton(
                onClick = { ops.promptSearch() },
                modifier = Modifier
                    .testTag("search_button")
                    .gzTooltip(
                        title = "Cari Berkas",
                        description = "Cari berkas dan folder di direktori aktif atau seluruh subfolder.",
                        tooltipState = tooltipState,
                    ),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = "Cari", tint = t.palette.text, modifier = Modifier.size(iconSize))
            }
            IconButton(
                onClick = { ops.showSortMenu() },
                modifier = Modifier
                    .testTag("sort_button")
                    .gzTooltip(
                        title = "Urutkan Daftar",
                        description = "Urutkan isi panel berdasarkan nama, ukuran, tanggal, atau tipe berkas.",
                        tooltipState = tooltipState,
                    ),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Urutkan", tint = t.palette.text, modifier = Modifier.size(iconSize))
            }
            if (showFullScreenButton) {
                IconButton(
                    onClick = { ops.toggleFullScreen() },
                    modifier = Modifier
                        .testTag("fullscreen_button")
                        .gzTooltip(
                            title = "Mode Layar Penuh",
                            description = "Sembunyikan status bar dan navigasi sistem agar area panel lebih luas.",
                            tooltipState = tooltipState,
                        ),
                ) {
                    Icon(
                        if (ui.fullScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = if (ui.fullScreen) "Keluar Full Screen" else "Mode Full Screen",
                        tint = if (ui.fullScreen) t.accent else t.palette.text,
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
            IconButton(
                onClick = onOpenTheme,
                modifier = Modifier
                    .testTag("theme_button")
                    .gzTooltip(
                        title = "Tema & Skin Jize",
                        description = "Atur warna aksen, skin kustom g.zip, sinkronisasi wallpaper, dan ganti ikon launcher.",
                        tooltipState = tooltipState,
                    ),
            ) {
                Icon(Icons.Rounded.Palette, contentDescription = "Tema GZ Manager", tint = t.accent, modifier = Modifier.size(iconSize))
            }
            IconButton(
                onClick = { ops.showMainMenu() },
                modifier = Modifier
                    .testTag("menu_button")
                    .gzTooltip(
                        title = "Menu Utama",
                        description = "Akses pengaturan GZ Manager, ganti ikon aplikasi, filter global, dan dialog Tentang.",
                        tooltipState = tooltipState,
                    ),
            ) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = "Menu lainnya",
                    tint = if (ui.globalFilter.isNotEmpty() || ui.densityConfig.superCompactMode) t.accent else t.palette.text,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

@Composable
private fun PermissionBanner(onGrant: () -> Unit) {
    val t = Nx.tokens
    val d = NxCompact.tokens.dialog
    GlassSurface(Modifier.fillMaxWidth().padding(horizontal = if (d.compact) 6.dp else 10.dp, vertical = if (d.compact) 2.dp else 4.dp), shape = RoundedCornerShape(d.cardCorner)) {
        Row(
            Modifier.padding(horizontal = d.cardPadH, vertical = d.cardPadV),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(d.spacing),
        ) {
            Text(
                "Izin akses semua berkas diperlukan untuk mengelola penyimpanan perangkat.",
                color = t.palette.text,
                fontSize = d.bodySp,
                modifier = Modifier.weight(1f),
            )
            PrimaryButton("Izinkan", onClick = onGrant, modifier = Modifier.weight(0.55f))
        }
    }
}

@Composable
private fun PaneCard(
    pane: PaneUi,
    active: Boolean,
    oppositeIdx: Int,
    highlight: HighlightTarget?,
    densityConfig: UiDensityConfig,
    showDirInfo: Boolean,
    autoRgbHighlight: Boolean = true,
    compactLandscape: Boolean,
    superCompactBar: Boolean,
    fullScreen: Boolean,
    showSinglePaneBtn: Boolean,
    isSinglePane: Boolean,
    scrollSensitivityPx: Int,
    quickFilter: String,
    compareMode: Boolean,
    oppositeItems: List<FileItem>,
    onScrollDirection: (Boolean) -> Unit,
    ops: Ops,
    modifier: Modifier = Modifier,
) {
    val t = Nx.tokens
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val toRight = oppositeIdx > pane.index
    val sideLabel = pane.title.uppercase()
    val borderColor = if (active) t.accent.copy(alpha = 0.85f) else Color.Transparent
    val listState = rememberLazyListState()
    var activeRgbKey by remember { mutableStateOf<String?>(null) }

    var activeDragIdx by remember { mutableIntStateOf(-1) }
    val activeDragOffset = remember { Animatable(0f) }
    var isDraggingRange by remember { mutableStateOf(false) }
    var lastReportedEndIdx by remember { mutableIntStateOf(-1) }
    var pointerYForScroll by remember { mutableFloatStateOf(-1f) }
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }
    val latestPane by rememberUpdatedState(pane)
    val latestActive by rememberUpdatedState(active)
    val latestOnScrollDir by rememberUpdatedState(onScrollDirection)
    val latestSens by rememberUpdatedState(scrollSensitivityPx.coerceIn(14, 120).toFloat())
    val scrollAccum = remember { floatArrayOf(0f) }
    val scrollBarConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy != 0f) {
                    if ((scrollAccum[0] > 0f && dy < 0f) || (scrollAccum[0] < 0f && dy > 0f)) {
                        scrollAccum[0] = 0f
                    }
                    scrollAccum[0] += dy
                    val hideThresh = -latestSens
                    val showThresh = (latestSens * 0.65f).coerceAtLeast(12f)
                    if (scrollAccum[0] < hideThresh) {
                        scrollAccum[0] = 0f
                        latestOnScrollDir(true)
                    } else if (scrollAccum[0] > showThresh) {
                        scrollAccum[0] = 0f
                        latestOnScrollDir(false)
                    }
                }
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
        if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) {
            latestOnScrollDir(false)
        }
    }

    fun resolveIndexAtY(y: Float): Int {
        val visible = listState.layoutInfo.visibleItemsInfo
        if (visible.isEmpty()) return -1
        for (vi in visible) {
            if (y >= vi.offset && y <= vi.offset + vi.size) {
                return vi.index
            }
        }
        return if (y < visible.first().offset) visible.first().index else visible.last().index
    }

    LaunchedEffect(isDraggingRange, pane.index) {
        val edgePx = with(density) { 48.dp.toPx() }
        val maxSpeedPx = with(density) { 14.dp.toPx() }
        while (isDraggingRange) {
            val y = pointerYForScroll
            val h = viewportHeightPx
            if (y >= 0f && h > 0f) {
                val scrollDelta = when {
                    y < edgePx -> -maxSpeedPx * ((edgePx - y) / edgePx).coerceIn(0.2f, 1f)
                    y > h - edgePx -> maxSpeedPx * ((y - (h - edgePx)) / edgePx).coerceIn(0.2f, 1f)
                    else -> 0f
                }
                if (scrollDelta != 0f) {
                    listState.scrollBy(scrollDelta)
                    val endIdx = resolveIndexAtY(y)
                    if (endIdx >= 0 && endIdx != lastReportedEndIdx) {
                        lastReportedEndIdx = endIdx
                        ops.updateDragSelect(latestPane.index, endIdx)
                    }
                }
            }
            delay(16L)
        }
    }

    // Smooth scroll ke item yang ditemukan + sorotan kedip RGB selama 3.5 detik (bisa dinonaktifkan di setelan)
    LaunchedEffect(highlight?.token, pane.items, autoRgbHighlight) {
        if (highlight != null && highlight.paneIdx == pane.index) {
            val idx = pane.items.indexOfFirst { it.key == highlight.itemKey }
            if (idx >= 0) {
                if (autoRgbHighlight) {
                    activeRgbKey = highlight.itemKey
                }
                listState.animateScrollToItem(idx)
                if (autoRgbHighlight) {
                    delay(3600L)
                    activeRgbKey = null
                }
                ops.clearHighlight()
            }
        }
    }

    GlassSurface(
        modifier = modifier
            .border(if (active) 1.5.dp else 0.dp, borderColor, com.nexfm.ui.presets.nxShape())
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (!latestActive) {
                        ops.selectPane(latestPane.index)
                    }
                }
            },
        strong = active,
    ) {
        Column(Modifier.fillMaxSize()) {
            // Header tetap (strip ultra-ramping di mode super compact / full screen / compactBars)
            val dirTitleText = when {
                pane.isSearchTab -> "Hasil: \"${pane.searchQuery}\""
                pane.isExpandedSearch -> "Hasil Cari (${pane.dir.name.ifEmpty { "/" }})"
                pane.kind == PaneKind.TRASH -> if (pane.canBack) pane.dir.name else "Tempat Sampah"
                pane.zip != null -> pane.zip.name
                else -> pane.dir.name.ifEmpty { "/" }
            }
            val dirInfoLine = when {
                pane.sel.isNotEmpty() -> "Terpilih: ${pane.sel.size}"
                pane.isSearchTab || pane.isExpandedSearch -> "Folder: ${pane.folders}  File: ${pane.files}  Hasil: ${pane.items.size}"
                pane.kind == PaneKind.TRASH -> "Item: ${pane.items.size}  Penyimpanan: ${pane.usedExactText}/${pane.totalExactText}"
                else -> "Folder: ${pane.folders}  File: ${pane.files}  Penyimpanan: ${pane.usedExactText}/${pane.totalExactText}"
            }
            if (superCompactBar) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(if (active) t.accent.copy(alpha = 0.16f) else t.palette.variant.copy(alpha = 0.25f))
                        .clickable { ops.selectPane(pane.index) }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (active) t.accent else t.palette.variant)
                                .padding(horizontal = 4.dp, vertical = 0.5.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (!toRight) {
                                    Icon(Icons.Rounded.West, null, tint = if (active) t.onAccent else t.palette.muted, modifier = Modifier.size(8.dp))
                                }
                                Text(
                                    sideLabel,
                                    color = if (active) t.onAccent else t.palette.muted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 7.sp,
                                    lineHeight = 9.sp,
                                )
                                if (toRight) {
                                    Icon(Icons.Rounded.East, null, tint = if (active) t.onAccent else t.palette.muted, modifier = Modifier.size(8.dp))
                                }
                            }
                        }
                        Text(
                            text = dirTitleText,
                            color = t.palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            lineHeight = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (pane.sel.isNotEmpty()) {
                            Text(
                                text = "Terpilih: ${pane.sel.size}",
                                color = t.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.sp,
                                lineHeight = 10.sp,
                                maxLines = 1,
                            )
                        }
                    }
                    if (showDirInfo && pane.sel.isEmpty()) {
                        Text(
                            text = dirInfoLine,
                            color = t.palette.muted,
                            fontSize = 7.8.sp,
                            lineHeight = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                val headerVPad = if (compactLandscape) 1.dp else 4.dp
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (active) t.accent.copy(alpha = 0.16f) else t.palette.variant.copy(alpha = 0.25f))
                        .clickable { ops.selectPane(pane.index) }
                        .padding(start = 8.dp, end = 2.dp, top = headerVPad, bottom = headerVPad),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (active) t.accent else t.palette.variant)
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (!toRight) {
                                        Icon(Icons.Rounded.West, null, tint = if (active) t.onAccent else t.palette.muted, modifier = Modifier.size(9.dp))
                                    }
                                    Text(
                                        sideLabel,
                                        color = if (active) t.onAccent else t.palette.muted,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.sp,
                                    )
                                    if (toRight) {
                                        Icon(Icons.Rounded.East, null, tint = if (active) t.onAccent else t.palette.muted, modifier = Modifier.size(9.dp))
                                    }
                                }
                            }
                            Text(
                                text = dirTitleText,
                                color = t.palette.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (compactLandscape) 10.sp else 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (showDirInfo || pane.sel.isNotEmpty()) {
                            Text(
                                text = dirInfoLine,
                                color = if (pane.sel.isNotEmpty()) t.accent else t.palette.muted,
                                fontWeight = if (pane.sel.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = if (compactLandscape) 8.sp else 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    val paneTooltipState = LocalGzTooltipState.current
                    if (showSinglePaneBtn) {
                        IconButton(
                            onClick = { ops.toggleSinglePane(pane.index) },
                            modifier = Modifier
                                .testTag("single_pane_toggle_${pane.index}")
                                .gzTooltip(
                                    title = if (isSinglePane) "Kembali ke Dual-Pane" else "Full Single-Panel",
                                    description = if (isSinglePane) "Tampilkan kembali kedua panel berdampingan." else "Perluas panel ini menjadi 100% lebar layar.",
                                    tooltipState = paneTooltipState,
                                ),
                        ) {
                            Icon(
                                imageVector = if (isSinglePane) Icons.AutoMirrored.Rounded.CompareArrows else Icons.Rounded.Fullscreen,
                                contentDescription = if (isSinglePane) "Kembali Dual-Pane" else "Full Single-Panel",
                                tint = if (isSinglePane) t.accent else t.palette.muted,
                                modifier = Modifier.size(if (compactLandscape) 14.dp else 16.dp),
                            )
                        }
                    }
                    if ((pane.isSearchTab || (pane.kind == PaneKind.TRASH && !pane.canBack)) && pane.closable) {
                        IconButton(
                            onClick = { ops.closeTab(pane.index) },
                            modifier = Modifier.gzTooltip(
                                title = if (pane.isSearchTab) "Tutup Tab Pencarian" else "Tutup Tempat Sampah",
                                description = "Tutup tab ini dan kembali ke panel sebelumnya.",
                                tooltipState = paneTooltipState,
                            ),
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = if (pane.isSearchTab) "Tutup Tab Pencarian" else "Tutup Tempat Sampah",
                                tint = if (active) t.accent else t.palette.muted,
                                modifier = Modifier.size(if (compactLandscape) 14.dp else 16.dp),
                            )
                        }
                    } else {
                        IconButton(
                            onClick = { ops.up(pane.index) },
                            modifier = Modifier.gzTooltip(
                                title = if (pane.isExpandedSearch) "Kembali ke Folder Asli" else "Naik Folder",
                                description = if (pane.isExpandedSearch) "Keluar dari hasil pencarian di panel ini." else "Masuk ke folder induk pada panel $sideLabel.",
                                tooltipState = paneTooltipState,
                            ),
                        ) {
                            Icon(
                                Icons.Rounded.ArrowUpward,
                                contentDescription = if (pane.isExpandedSearch) "Kembali ke folder asli" else "Naik folder di panel $sideLabel",
                                tint = if (active) t.accent else t.palette.muted,
                                modifier = Modifier.size(if (compactLandscape) 14.dp else 16.dp),
                            )
                        }
                    }
                }
            }

            if (pane.loading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = t.accent,
                    trackColor = Color.Transparent,
                )
            } else {
                Box(Modifier.fillMaxWidth().height(2.dp))
            }

            if (pane.items.isEmpty()) {
                Box(
                    Modifier.fillMaxSize().clickable { ops.selectPane(pane.index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (pane.kind == PaneKind.TRASH) "Tempat sampah kosong" else "Kosong",
                        color = t.palette.muted,
                        fontSize = 12.sp,
                    )
                }
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .onSizeChanged { viewportHeightPx = it.height.toFloat() }
                        .pointerInput(pane.index) {
                            val swipeTriggerPx = 20.dp.toPx()
                            val iconStripPx = 44.dp.toPx()
                            val maxElasticPx = 56.dp.toPx()
                            val elasticScale = 140f
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                var lockedScroll = false
                                var engagedHorizontal = false
                                var rangeActive = false
                                var startIdx = -1

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break

                                        val dx = change.position.x - down.position.x
                                        val dy = change.position.y - down.position.y

                                        if (!engagedHorizontal && !rangeActive && !lockedScroll) {
                                            if (latestPane.sel.isNotEmpty() && down.position.x <= iconStripPx && abs(dy) > viewConfiguration.touchSlop) {
                                                startIdx = resolveIndexAtY(down.position.y)
                                                if (startIdx !in latestPane.items.indices) break
                                                rangeActive = true
                                                isDraggingRange = true
                                                lastReportedEndIdx = startIdx
                                                pointerYForScroll = change.position.y
                                                ops.beginDragSelect(latestPane.index, startIdx)
                                                val curIdx = resolveIndexAtY(change.position.y)
                                                if (curIdx >= 0 && curIdx != lastReportedEndIdx) {
                                                    lastReportedEndIdx = curIdx
                                                    ops.updateDragSelect(latestPane.index, curIdx)
                                                }
                                                change.consume()
                                                continue
                                            }
                                            if (abs(dy) > viewConfiguration.touchSlop && abs(dy) > abs(dx) * 1.25f) {
                                                lockedScroll = true
                                                break
                                            }
                                            if (abs(dx) > viewConfiguration.touchSlop && abs(dx) >= abs(dy) * 0.75f) {
                                                startIdx = resolveIndexAtY(down.position.y)
                                                if (startIdx !in latestPane.items.indices) break
                                                engagedHorizontal = true
                                                activeDragIdx = startIdx
                                            }
                                        }

                                        if (engagedHorizontal && !rangeActive) {
                                            change.consume()
                                            val resisted = (dx / (1f + abs(dx) / elasticScale)).coerceIn(-maxElasticPx, maxElasticPx)
                                            scope.launch { activeDragOffset.snapTo(resisted) }
                                            if (abs(dx) >= swipeTriggerPx) {
                                                rangeActive = true
                                                isDraggingRange = true
                                                lastReportedEndIdx = startIdx
                                                pointerYForScroll = change.position.y
                                                ops.beginDragSelect(latestPane.index, startIdx)
                                                val curIdx = resolveIndexAtY(change.position.y)
                                                if (curIdx >= 0 && curIdx != lastReportedEndIdx) {
                                                    lastReportedEndIdx = curIdx
                                                    ops.updateDragSelect(latestPane.index, curIdx)
                                                }
                                                scope.launch {
                                                    activeDragOffset.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = spring(
                                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                                            stiffness = Spring.StiffnessMediumLow,
                                                        ),
                                                    )
                                                    if (!isDraggingRange) activeDragIdx = -1
                                                }
                                            }
                                        } else if (rangeActive) {
                                            change.consume()
                                            pointerYForScroll = change.position.y
                                            val endIdx = resolveIndexAtY(change.position.y)
                                            if (endIdx >= 0 && endIdx != lastReportedEndIdx) {
                                                lastReportedEndIdx = endIdx
                                                ops.updateDragSelect(latestPane.index, endIdx)
                                            }
                                        }
                                    }
                                } finally {
                                    if (rangeActive) {
                                        ops.endDragSelect(latestPane.index)
                                    }
                                    isDraggingRange = false
                                    lastReportedEndIdx = -1
                                    pointerYForScroll = -1f
                                    if (engagedHorizontal) {
                                        scope.launch {
                                            activeDragOffset.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessMediumLow,
                                                ),
                                            )
                                            if (!isDraggingRange) activeDragIdx = -1
                                        }
                                    }
                                }
                            }
                        },
                ) {
                val displayedItems = remember(pane.items, quickFilter) {
                    if (quickFilter == "ALL") pane.items else pane.items.filter { matchesQuickFilter(it, quickFilter) }
                }
                val oppositeMap = remember(oppositeItems, compareMode) {
                    if (!compareMode) emptyMap() else oppositeItems.associateBy { it.name }
                }
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        top = if (fullScreen || compactLandscape) 2.dp else 4.dp,
                        bottom = if (fullScreen) 20.dp else if (compactLandscape) 12.dp else 16.dp,
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBarConnection),
                ) {
                    itemsIndexed(displayedItems, key = { _, it -> it.key }) { idx, item ->
                        val diffTag = if (compareMode) compareDiffTag(item, oppositeMap) else null
                        FileRow(
                            item = item,
                            selected = item.key in pane.sel,
                            rgbHighlighted = item.key == activeRgbKey,
                            diffTag = diffTag,
                            densityConfig = densityConfig,
                            compactLandscape = compactLandscape,
                            isDragged = idx == activeDragIdx,
                            dragOffsetProvider = { if (idx == activeDragIdx) activeDragOffset.value else 0f },
                            onTap = { ops.onItemTap(pane.index, item) },
                            onLongPress = { ops.onItemLongPress(pane.index, item) },
                        )
                        if (densityConfig.compactMode || densityConfig.superCompactMode) {
                            HorizontalDivider(thickness = 0.5.dp, color = t.palette.text.copy(alpha = 0.08f))
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun FileRow(
    item: FileItem,
    selected: Boolean,
    rgbHighlighted: Boolean,
    diffTag: String? = null,
    densityConfig: UiDensityConfig,
    compactLandscape: Boolean,
    isDragged: Boolean,
    dragOffsetProvider: () -> Float,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val thumb = rememberFileThumb(item.file)
    val sdf = remember { SimpleDateFormat("yy-MM-dd HH:mm", Locale.US) }
    val info = remember(item.time, item.size, item.dir, item.childCount, item.trashOrigin) {
        buildString {
            if (item.time > 0) append(sdf.format(Date(item.time)))
            if (item.dir && item.childCount >= 0) {
                if (isNotEmpty()) append(" · ")
                append("${item.childCount} item")
            } else if (!item.dir) {
                if (isNotEmpty()) append(" · ")
                append(Formatter.formatShortFileSize(ctx, maxOf(0L, item.size)))
            }
            if (!item.trashOrigin.isNullOrEmpty()) {
                if (isNotEmpty()) append(" · ")
                append("Asal: ${item.trashOrigin}")
            }
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isLongPressRef = remember { AtomicBoolean(false) }
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnLongPress by rememberUpdatedState(onLongPress)

    // Animasi border/glow kedip RGB 3-4 detik
    val rgbMod = if (rgbHighlighted) {
        val inf = rememberInfiniteTransition(label = "rgbHighlight")
        val hue by inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
            label = "rgbHue",
        )
        val pulse by inf.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
            label = "rgbPulse",
        )
        val c1 = Color.hsv(hue, 0.92f, 1f)
        val c2 = Color.hsv((hue + 120f) % 360f, 0.92f, 1f)
        val c3 = Color.hsv((hue + 240f) % 360f, 0.92f, 1f)
        Modifier
            .border(2.dp, Brush.linearGradient(listOf(c1, c2, c3)), RoundedCornerShape(10.dp))
            .background(c1.copy(alpha = 0.16f * pulse), RoundedCornerShape(10.dp))
    } else {
        Modifier
    }

    val superCompact = densityConfig.superCompactMode
    val compact = densityConfig.compactMode || superCompact
    val textScaleFactor = (densityConfig.rowTextSp / 12.5f).coerceIn(0.78f, 1.45f)
    val iconBoxDp = when {
        superCompact -> 18.dp
        compactLandscape -> 22.dp
        else -> ((if (compact) 24f else 32f) * textScaleFactor.coerceAtMost(1.25f)).dp
    }
    val iconInnerDp = when {
        superCompact -> 12.dp
        compactLandscape -> 14.dp
        else -> ((if (compact) 14f else 18f) * textScaleFactor.coerceAtMost(1.25f)).dp
    }
    val rowSpacing = when {
        superCompact -> 5.dp
        compact || compactLandscape -> 6.dp
        else -> 8.dp
    }
    val titleSp = when {
        superCompact -> minOf(densityConfig.rowTextSp, 10.5f).sp
        compactLandscape -> (densityConfig.rowTextSp - 1.0f).coerceAtLeast(10f).sp
        else -> densityConfig.rowTextSp.sp
    }
    val metaSp = if (compactLandscape) {
        (densityConfig.rowTextSp - 2.8f).coerceAtLeast(7.8f).sp
    } else {
        (densityConfig.rowTextSp - 2.2f).coerceAtLeast(8.0f).sp
    }
    val vPad = when {
        superCompact -> 1.5.dp
        compactLandscape -> (densityConfig.rowPaddingDp - 2).coerceAtLeast(2).dp
        else -> densityConfig.rowPaddingDp.dp
    }
    val showSecondary = !superCompact && info.isNotEmpty()

    Row(
        Modifier
            .fillMaxWidth()
            .then(rgbMod)
            .background(if (selected) t.accent.copy(alpha = 0.24f) else Color.Transparent)
            .indication(interactionSource, LocalIndication.current)
            .offset { IntOffset(if (isDragged) dragOffsetProvider().roundToInt() else 0, 0) }
            .pointerInput(item.key) {
                val longPressTimeoutMs = 500L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isLongPressRef.set(false)
                    val press = PressInteraction.Press(down.position)
                    val pressJob = scope.launch { interactionSource.emit(press) }
                    var releasedCleanly = false
                    var movedOrConsumed = false
                    val longPressJob = scope.launch {
                        delay(longPressTimeoutMs)
                        if (!releasedCleanly && !movedOrConsumed) {
                            isLongPressRef.set(true)
                            latestOnLongPress()
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed) {
                                movedOrConsumed = true
                                break
                            }
                            if (!change.pressed) {
                                releasedCleanly = true
                                break
                            }
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            if (hypot(dx.toDouble(), dy.toDouble()) > viewConfiguration.touchSlop) {
                                movedOrConsumed = true
                                break
                            }
                        }
                    } finally {
                        longPressJob.cancel()
                        pressJob.cancel()
                        scope.launch {
                            if (releasedCleanly && !movedOrConsumed) {
                                interactionSource.emit(PressInteraction.Release(press))
                            } else {
                                interactionSource.emit(PressInteraction.Cancel(press))
                            }
                        }
                        if (releasedCleanly && !movedOrConsumed && !isLongPressRef.get()) {
                            latestOnTap()
                        }
                        isLongPressRef.set(false)
                    }
                }
            }
            .padding(horizontal = if (superCompact) 5.dp else if (compact) 6.dp else 8.dp, vertical = vPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(rowSpacing),
    ) {
        Box(
            Modifier
                .size(iconBoxDp)
                .clip(RoundedCornerShape(if (superCompact) 4.dp else if (compact) 6.dp else 8.dp))
                .background(if (item.dir) t.accent.copy(alpha = 0.16f) else t.palette.variant.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center,
        ) {
            if (thumb != null) {
                Image(thumb, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                val apkCtx = LocalContext.current
                val apkFile = item.file
                val apkIcon = remember(apkFile?.path, apkFile?.lastModified()) {
                    if (!item.dir && apkFile != null && item.name.endsWith(".apk", ignoreCase = true)) {
                        SkinIconProvider.loadApkIcon(apkCtx, apkFile)
                    } else null
                }
                if (apkIcon != null) {
                    Image(apkIcon, contentDescription = null, modifier = Modifier.size(iconInnerDp + 4.dp))
                } else {
                    skinIcon(
                        name = skinKeyForFile(item),
                        fallback = iconFor(item),
                        contentDescription = null,
                        tint = if (item.dir) t.accent else t.palette.text,
                        modifier = Modifier.size(iconInnerDp),
                    )
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    item.name,
                    color = t.palette.text,
                    modifier = Modifier.weight(1f, fill = false),
                    fontSize = titleSp,
                    lineHeight = if (superCompact) 13.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                    fontWeight = if (item.dir) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (diffTag != null) {
                    val badgeBg = if (diffTag == "UNIK") t.accent.copy(alpha = 0.20f) else t.error.copy(alpha = 0.18f)
                    val badgeFg = if (diffTag == "UNIK") t.accent else t.error
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(badgeBg)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(diffTag, color = badgeFg, fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            if (showSecondary) {
                Text(info, color = t.palette.muted, fontSize = metaSp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else if (superCompact && !item.trashOrigin.isNullOrEmpty()) {
                Text(
                    "Asal: ${item.trashOrigin}",
                    color = t.palette.muted,
                    fontSize = 8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun iconFor(item: FileItem): ImageVector {
    if (item.dir) return Icons.Rounded.Folder
    val n = item.name.lowercase()
    return when {
        n.endsWith(".apk") -> Icons.Rounded.Android
        Ops.isZip(n) -> Icons.Rounded.FolderZip
        n.matches(Audio.EXT) -> Icons.Rounded.MusicNote
        n.matches(Regex(Vid.EXT)) -> Icons.Rounded.Movie
        n.matches(Regex(".*\\.(jpg|jpeg|png|gif|webp|bmp|svg|heic|avif)$")) -> Icons.Rounded.Image
        n.matches(Regex(".*\\.(ttf|otf)$")) -> Icons.Rounded.FontDownload
        n.matches(Regex(".*\\.(java|kt|js|ts|html|css|py|c|cpp|h|json|xml|yml|yaml|sh|gradle|smali)$")) -> Icons.Rounded.Code
        n.matches(Regex(".*\\.(txt|md|log|csv|ini|conf|properties)$")) -> Icons.Rounded.Description
        else -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }
}

@Composable
private fun MtBottomBar(
    pane: PaneUi,
    ops: Ops,
    compactLandscape: Boolean,
    superCompactBar: Boolean,
    onCreate: () -> Unit,
    onOpenHistorySheet: () -> Unit,
) {
    val t = Nx.tokens
    val inSelection = pane.sel.isNotEmpty()
    val isSwipingBottomRef = remember { AtomicBoolean(false) }
    val b = NxCompact.tokens.bottomBar
    val hideHandle = compactLandscape || superCompactBar || b.hideHandle
    val barIconSize = if (superCompactBar) 16.dp else if (compactLandscape) 18.dp else b.iconSize
    val accentIconSize = if (superCompactBar) 17.dp else if (compactLandscape) 20.dp else b.accentIconSize

    GlassSurface(
        Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (superCompactBar) 2.dp else if (compactLandscape) 4.dp else b.barPadH,
                vertical = if (superCompactBar) 0.dp else if (compactLandscape) 1.dp else b.barPadV,
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    isSwipingBottomRef.set(false)
                    var lastX = down.position.x
                    var lastY = down.position.y
                    var openedSheet = false
                    val swipeThresholdPx = maxOf(50f, viewConfiguration.touchSlop * 1.2f)

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            val totalDx = lastX - down.position.x
                            val totalDy = lastY - down.position.y
                            if (!openedSheet && (isSwipingBottomRef.get() || abs(totalDx) > swipeThresholdPx) && abs(totalDx) > abs(totalDy)) {
                                change.consume()
                                if (totalDx < -swipeThresholdPx) {
                                    ops.stepActivePane(1)
                                } else if (totalDx > swipeThresholdPx) {
                                    ops.stepActivePane(-1)
                                }
                            }
                            isSwipingBottomRef.set(false)
                            break
                        }

                        lastX = change.position.x
                        lastY = change.position.y
                        val totalDx = lastX - down.position.x
                        val totalDy = lastY - down.position.y

                        if (!isSwipingBottomRef.get() && totalDy < -22.dp.toPx() && abs(totalDy) > abs(totalDx) * 1.1f) {
                            openedSheet = true
                            change.consume()
                            onOpenHistorySheet()
                            break
                        }

                        if (!isSwipingBottomRef.get() && abs(totalDx) > viewConfiguration.touchSlop && abs(totalDx) > abs(totalDy) * 1.1f) {
                            isSwipingBottomRef.set(true)
                        }
                        if (isSwipingBottomRef.get()) {
                            change.consume()
                        }
                    }
                    isSwipingBottomRef.set(false)
                }
            }
            .testTag("main_bottom_bar"),
        shape = RoundedCornerShape(if (superCompactBar) 12.dp else if (compactLandscape) 18.dp else 24.dp),
        strong = true,
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (!hideHandle) {
                // Pegangan tarik ke atas untuk membuka panel Sejarah & Bookmark
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpenHistorySheet() }
                        .padding(top = 5.dp, bottom = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .width(34.dp)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(t.palette.muted.copy(alpha = 0.45f)),
                    )
                }
            }

            Row(
                Modifier.fillMaxWidth().height(48.dp).padding(horizontal = if (superCompactBar) 0.dp else 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val bottomTooltipState = LocalGzTooltipState.current
                if (!inSelection) {
                    IconButton(
                        onClick = { ops.history(false) },
                        enabled = pane.canBack,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_back")
                            .gzTooltip(
                                title = "Kembali",
                                description = "Kembali ke folder sebelumnya di riwayat panel aktif.",
                                tooltipState = bottomTooltipState,
                            ),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali",
                            tint = if (pane.canBack) t.palette.text else t.palette.muted.copy(0.35f),
                            modifier = Modifier.size(barIconSize),
                        )
                    }
                    IconButton(
                        onClick = { ops.up(pane.index) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_up")
                            .gzTooltip(
                                title = "Naik Folder",
                                description = "Masuk ke folder induk (satu tingkat di atas).",
                                tooltipState = bottomTooltipState,
                            ),
                    ) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Naik folder", tint = t.palette.text, modifier = Modifier.size(barIconSize))
                    }
                    IconButton(
                        onClick = { ops.refreshActivePane(pane.index) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_refresh")
                            .gzTooltip(
                                title = "Segarkan Panel",
                                description = "Muat ulang daftar berkas dan ukuran folder di panel aktif.",
                                tooltipState = bottomTooltipState,
                            ),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = t.palette.text, modifier = Modifier.size(barIconSize))
                    }
                    IconButton(
                        onClick = onCreate,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_create")
                            .gzTooltip(
                                title = "Buat Baru",
                                description = "Buat folder baru, berkas baru, tab baru, atau buka tab Tempat Sampah.",
                                tooltipState = bottomTooltipState,
                            ),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Tambah", tint = t.accent, modifier = Modifier.size(accentIconSize))
                    }
                    DualSyncSearchButton(
                        iconSize = barIconSize,
                        onSync = { ops.syncPanes() },
                        onSearch = { ops.promptSearch() },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_sync")
                            .gzTooltip(
                                title = "Ketuk: Tukar / Cari (Ikon Berputar)",
                                description = "Menyesuaikan ikon yang sedang tampil: sinkronkan kedua panel atau buka pencarian.",
                                altTitle = "Tekan Lama: Pencarian Langsung",
                                altDescription = "Langsung membuka dialog pencarian berkas cepat di panel aktif.",
                                tooltipState = bottomTooltipState,
                            ),
                    )
                    IconButton(
                        onClick = onOpenHistorySheet,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_places")
                            .gzTooltip(
                                title = "Sejarah & Bookmark",
                                description = "Buka riwayat navigasi dan daftar folder favorit (bisa juga geser bar ke atas).",
                                tooltipState = bottomTooltipState,
                            ),
                    ) {
                        Icon(Icons.Rounded.Bookmarks, contentDescription = "Sejarah & bookmark", tint = t.palette.text, modifier = Modifier.size(barIconSize))
                    }
                    IconButton(
                        onClick = { ops.history(true) },
                        enabled = pane.canFwd,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_fwd")
                            .gzTooltip(
                                title = "Maju",
                                description = "Maju ke folder berikutnya di riwayat panel aktif.",
                                tooltipState = bottomTooltipState,
                            ),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Maju",
                            tint = if (pane.canFwd) t.palette.text else t.palette.muted.copy(0.35f),
                            modifier = Modifier.size(barIconSize),
                        )
                    }
                } else {
                    IconButton(
                        onClick = { ops.selectAll(pane.index) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_sel_all")
                            .gzTooltip(title = "Pilih Semua", description = "Tandai seluruh item di folder panel aktif.", tooltipState = bottomTooltipState),
                    ) {
                        Icon(Icons.Rounded.SelectAll, contentDescription = "Pilih semua", tint = t.accent, modifier = Modifier.size(barIconSize))
                    }
                    IconButton(
                        onClick = { ops.invertSelection(pane.index) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_sel_invert")
                            .gzTooltip(title = "Balik Pilihan", description = "Tukar status item terpilih dan yang tidak terpilih.", tooltipState = bottomTooltipState),
                    ) {
                        Icon(Icons.Rounded.Flip, contentDescription = "Balik pilihan", tint = t.palette.text, modifier = Modifier.size(barIconSize))
                    }
                    IconButton(
                        onClick = { ops.clearSelection(pane.index) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_sel_clear")
                            .gzTooltip(title = "Batal Pilih", description = "Hapus semua tanda centang item terpilih.", tooltipState = bottomTooltipState),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Batal pilih", tint = t.error, modifier = Modifier.size(barIconSize))
                    }
                    IconButton(
                        onClick = { ops.rangeSelect(pane.index) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_sel_range")
                            .gzTooltip(title = "Pilih Rentang", description = "Tandai semua item di antara item terpilih pertama dan terakhir.", tooltipState = bottomTooltipState),
                    ) {
                        Icon(Icons.Rounded.LinearScale, contentDescription = "Pilih rentang", tint = t.palette.text, modifier = Modifier.size(barIconSize))
                    }
                    IconButton(
                        onClick = { ops.openActionSheetForPane(pane.index) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_sel_actions")
                            .gzTooltip(title = "Aksi Batch", description = "Salin, pindah, hapus, kompres, ganti nama, atau kelola item terpilih.", tooltipState = bottomTooltipState),
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = "Menu aksi batch", tint = t.accent, modifier = Modifier.size(accentIconSize))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DualSyncSearchButton(
    iconSize: androidx.compose.ui.unit.Dp,
    onSync: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = Nx.tokens
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density
    var showSearch by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(2800L)
            showSearch = !showSearch
        }
    }

    val flipDeg by animateFloatAsState(
        targetValue = if (showSearch) 180f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "dualSyncSearchFlip",
    )
    val showSearchFace = flipDeg > 90f

    // Gesture dipisah tegas dari animasi ikon: Tap SELALU Tukar Panel, tekan lama = Pencarian + haptik.
    Box(
        modifier = modifier
            .clip(CircleShape)
            .combinedClickable(
                onClickLabel = "Tukar Panel",
                onLongClickLabel = "Pencarian",
                onClick = onSync,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSearch()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        val faceAlpha = (abs(flipDeg - 90f) / 90f).coerceIn(0f, 1f)
        Icon(
            imageVector = if (showSearchFace) Icons.Rounded.Search else Icons.AutoMirrored.Rounded.CompareArrows,
            contentDescription = "Tukar Panel (tekan lama untuk Pencarian)",
            tint = if (showSearchFace) t.accent else t.palette.text,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    rotationY = if (showSearchFace) flipDeg - 180f else flipDeg
                    alpha = faceAlpha
                    cameraDistance = 12f * density
                },
        )
    }
}

@Composable
private fun CreateDialog(
    canCreateFiles: Boolean,
    onDismiss: () -> Unit,
    onCreate: (Boolean, String) -> Unit,
    onNewFolderTab: () -> Unit,
    onNewTrashTab: () -> Unit,
) {
    val t = Nx.tokens
    val d = NxCompact.tokens.dialog
    val m = NxCompact.tokens.menu
    var isFolder by remember { mutableStateOf<Boolean?>(null) }
    var name by remember { mutableStateOf("") }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(d.corner), strong = true) {
            Column(Modifier.padding(d.pad), verticalArrangement = Arrangement.spacedBy(d.spacing)) {
                if (isFolder == null) {
                    Text("Buat & Tab Baru", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = d.titleSp)
                    if (canCreateFiles) {
                        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(m.rowCorner), onClick = { isFolder = true }) {
                            Row(Modifier.padding(horizontal = m.rowPadH, vertical = m.rowPadV), horizontalArrangement = Arrangement.spacedBy(m.rowSpacing), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Folder, null, tint = t.accent, modifier = Modifier.size(m.iconSize))
                                Text("Folder baru", color = t.palette.text, fontSize = m.textSp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(m.rowCorner), onClick = { isFolder = false }) {
                            Row(Modifier.padding(horizontal = m.rowPadH, vertical = m.rowPadV), horizontalArrangement = Arrangement.spacedBy(m.rowSpacing), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Rounded.InsertDriveFile, null, tint = t.accent, modifier = Modifier.size(m.iconSize))
                                Text("File baru", color = t.palette.text, fontSize = m.textSp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(m.rowCorner), onClick = onNewFolderTab) {
                        Row(Modifier.padding(horizontal = m.rowPadH, vertical = m.rowPadV), horizontalArrangement = Arrangement.spacedBy(m.rowSpacing), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Tab, null, tint = t.accent, modifier = Modifier.size(m.iconSize))
                            Text("Tab Baru", color = t.palette.text, fontSize = m.textSp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(m.rowCorner), onClick = onNewTrashTab) {
                        Row(Modifier.padding(horizontal = m.rowPadH, vertical = m.rowPadV), horizontalArrangement = Arrangement.spacedBy(m.rowSpacing), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = t.accent, modifier = Modifier.size(m.iconSize))
                            Text("Tab Tempat Sampah", color = t.palette.text, fontSize = m.textSp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Text(if (isFolder == true) "Nama Folder" else "Nama File", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = d.titleSp)
                    androidx.compose.material3.OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Batal", color = t.palette.muted, fontSize = d.bodySp) }
                        androidx.compose.material3.TextButton(onClick = { onCreate(isFolder == true, name.trim()) }) {
                            Text("Buat", color = t.accent, fontWeight = FontWeight.Bold, fontSize = d.bodySp)
                        }
                    }
                }
            }
        }
    }
}
