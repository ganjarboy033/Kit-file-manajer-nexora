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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexfm.ui.background.NexoraBackground
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.theme.NexoraTheme
import com.nexfm.ui.theme.Nx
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ops.onOpenEditor = { f -> startActivity(Intent(this, Edit::class.java).putExtra("path", f.path)) }
        ops.onOpenViewer = { f -> startActivity(Intent(this, View::class.java).putExtra("path", f.path)) }
        ops.onOpenVideo = { f -> startActivity(Intent(this, Vid::class.java).putExtra("path", f.path)) }
        ops.onLaunchIntent = { i -> startActivity(i) }

        val store = App.theme(this)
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

                LaunchedEffect(Unit) {
                    ops.onRequestSafTree = { rootPath, intent ->
                        pendingSafRoot = rootPath
                        safLauncher.launch(intent)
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

                LaunchedEffect(ui.toast) {
                    val msg = ui.toast
                    if (!msg.isNullOrEmpty()) {
                        Toast.makeText(this@Main, msg, Toast.LENGTH_LONG).show()
                    }
                    if (msg != null) ops.clearToast()
                }

                BackHandler {
                    when {
                        showHistorySheet -> showHistorySheet = false
                        showDrawer -> showDrawer = false
                        showCreateChoice -> showCreateChoice = false
                        showTheme -> showTheme = false
                        !ops.handleBack() -> finish()
                    }
                }

                Box(Modifier.fillMaxSize()) {
                    NexoraBackground()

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

                    Column(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    ) {
                        if (!showTheme) {
                            MainTopBar(
                                ui = ui,
                                ops = ops,
                                pagerState = pagerState,
                                onOpenDrawer = { showDrawer = true },
                                onOpenTheme = { showTheme = true },
                            )
                            if (!ui.hasPermission) {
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
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                val paneWidth = if (ui.panes.size <= 1) maxWidth else (maxWidth - 6.dp) / 2
                                HorizontalPager(
                                    state = pagerState,
                                    pageSize = PageSize.Fixed(paneWidth),
                                    pageSpacing = 6.dp,
                                    userScrollEnabled = false,
                                    beyondViewportPageCount = 2,
                                    key = { idx -> ui.panes.getOrNull(idx)?.id ?: idx },
                                    modifier = Modifier.fillMaxSize(),
                                ) { idx ->
                                    val pane = ui.panes.getOrNull(idx) ?: return@HorizontalPager
                                    PaneCard(
                                        pane = pane,
                                        active = pane.index == ui.activePane,
                                        oppositeIdx = ops.oppositeIdx(pane.index),
                                        highlight = ui.highlightTarget,
                                        densityConfig = ui.densityConfig,
                                        ops = ops,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            MtBottomBar(
                                pane = ui.panes[ui.activePane],
                                ops = ops,
                                onCreate = { showCreateChoice = true },
                                onOpenHistorySheet = { showHistorySheet = true },
                            )
                        } else {
                            ThemeScreen(
                                store = store,
                                bottomPad = PaddingValues(bottom = 16.dp),
                                densityConfig = ui.densityConfig,
                                onSetCompactPreset = { ops.setCompactPreset(it) },
                                onSetRowTextSp = { ops.setRowTextSp(it) },
                                onSetRowPaddingDp = { ops.setRowPaddingDp(it) },
                                onSetShowFolderCounts = { ops.setShowFolderCounts(it) },
                                onBack = { showTheme = false },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    MiniAudioCard(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 74.dp),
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

                    ui.busy?.let { state ->
                        BusyOverlay(state = state, onCancel = { ops.cancelBusy() })
                    }
                }
            }
        }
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
    pagerState: androidx.compose.foundation.pager.PagerState,
    onOpenDrawer: () -> Unit,
    onOpenTheme: () -> Unit,
) {
    val t = Nx.tokens
    val scope = rememberCoroutineScope()
    val active = ui.panes[ui.activePane]
    val pathText = when {
        active.kind == PaneKind.TRASH -> if (active.canBack) active.dir.path else "Tempat Sampah (${active.items.size} item)"
        active.zip != null -> "${active.zip.name}/${active.prefix}"
        else -> active.dir.path
    }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    var dragStartPage by remember { mutableIntStateOf(0) }
    val latestUi by rememberUpdatedState(ui)

    GlassSurface(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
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
        shape = CircleShape,
        strong = true,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("drawer_button")) {
                Icon(Icons.Rounded.Menu, contentDescription = "Drawer lokal", tint = t.palette.text, modifier = Modifier.size(20.dp))
            }
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { ops.openPlaces() }
                    .padding(horizontal = 2.dp, vertical = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        "NexFM",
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
            IconButton(onClick = { ops.promptSearch() }, modifier = Modifier.testTag("search_button")) {
                Icon(Icons.Rounded.Search, contentDescription = "Cari", tint = t.palette.text, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = { ops.showSortMenu() }, modifier = Modifier.testTag("sort_button")) {
                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Urutkan", tint = t.palette.text, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onOpenTheme, modifier = Modifier.testTag("theme_button")) {
                Icon(Icons.Rounded.Palette, contentDescription = "Tema Nexora", tint = t.accent, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = { ops.showMainMenu() }, modifier = Modifier.testTag("menu_button")) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = "Menu lainnya",
                    tint = if (ui.globalFilter.isNotEmpty()) t.accent else t.palette.text,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun PermissionBanner(onGrant: () -> Unit) {
    val t = Nx.tokens
    GlassSurface(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Izin akses semua berkas diperlukan untuk mengelola penyimpanan perangkat.",
                color = t.palette.text,
                fontSize = 12.sp,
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

    // Smooth scroll ke item yang ditemukan + sorotan kedip RGB selama 3.5 detik
    LaunchedEffect(highlight?.token, pane.items) {
        if (highlight != null && highlight.paneIdx == pane.index) {
            val idx = pane.items.indexOfFirst { it.key == highlight.itemKey }
            if (idx >= 0) {
                activeRgbKey = highlight.itemKey
                listState.animateScrollToItem(idx)
                delay(3600L)
                activeRgbKey = null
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
            // Header tetap (tinggi tidak pernah berubah saat item dipilih sehingga daftar tidak lompat!)
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (active) t.accent.copy(alpha = 0.16f) else t.palette.variant.copy(alpha = 0.25f))
                    .clickable { ops.selectPane(pane.index) }
                    .padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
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
                            text = when {
                                pane.kind == PaneKind.TRASH -> if (pane.canBack) pane.dir.name else "Tempat Sampah"
                                pane.zip != null -> pane.zip.name
                                else -> pane.dir.name.ifEmpty { "/" }
                            },
                            color = t.palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = when {
                            pane.sel.isNotEmpty() -> "Terpilih: ${pane.sel.size}"
                            pane.kind == PaneKind.TRASH -> "${pane.items.size} item · ${pane.freeText} bebas"
                            else -> "${pane.folders} Folder • ${pane.files} File • ${pane.usedText}/${pane.totalText}"
                        },
                        color = if (pane.sel.isNotEmpty()) t.accent else t.palette.muted,
                        fontWeight = if (pane.sel.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (pane.kind == PaneKind.TRASH && !pane.canBack && pane.closable) {
                    IconButton(onClick = { ops.closeTab(pane.index) }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Tutup Tempat Sampah",
                            tint = if (active) t.accent else t.palette.muted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                } else {
                    IconButton(onClick = { ops.up(pane.index) }) {
                        Icon(
                            Icons.Rounded.ArrowUpward,
                            contentDescription = "Naik folder di panel $sideLabel",
                            tint = if (active) t.accent else t.palette.muted,
                            modifier = Modifier.size(16.dp),
                        )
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
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(pane.items, key = { _, it -> it.key }) { idx, item ->
                            FileRow(
                                item = item,
                                selected = item.key in pane.sel,
                                rgbHighlighted = item.key == activeRgbKey,
                                densityConfig = densityConfig,
                                isDragged = idx == activeDragIdx,
                                dragOffsetProvider = { if (idx == activeDragIdx) activeDragOffset.value else 0f },
                                onTap = { ops.onItemTap(pane.index, item) },
                                onLongPress = { ops.onItemLongPress(pane.index, item) },
                            )
                            if (densityConfig.compactMode) {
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
    densityConfig: UiDensityConfig,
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

    val compact = densityConfig.compactMode
    val textScaleFactor = (densityConfig.rowTextSp / 12.5f).coerceIn(0.78f, 1.45f)
    val iconBoxDp = ((if (compact) 24f else 32f) * textScaleFactor.coerceAtMost(1.25f)).dp
    val iconInnerDp = ((if (compact) 14f else 18f) * textScaleFactor.coerceAtMost(1.25f)).dp
    val rowSpacing = if (compact) 6.dp else 8.dp
    val titleSp = densityConfig.rowTextSp.sp
    val metaSp = (densityConfig.rowTextSp - 2.2f).coerceAtLeast(8.0f).sp
    val vPad = densityConfig.rowPaddingDp.dp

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
            .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = vPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(rowSpacing),
    ) {
        Box(
            Modifier
                .size(iconBoxDp)
                .clip(RoundedCornerShape(if (compact) 6.dp else 8.dp))
                .background(if (item.dir) t.accent.copy(alpha = 0.16f) else t.palette.variant.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center,
        ) {
            if (thumb != null) {
                Image(thumb, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(iconFor(item), contentDescription = null, tint = if (item.dir) t.accent else t.palette.text, modifier = Modifier.size(iconInnerDp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                item.name,
                color = t.palette.text,
                fontSize = titleSp,
                fontWeight = if (item.dir) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (info.isNotEmpty()) {
                Text(info, color = t.palette.muted, fontSize = metaSp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    onCreate: () -> Unit,
    onOpenHistorySheet: () -> Unit,
) {
    val t = Nx.tokens
    val inSelection = pane.sel.isNotEmpty()
    val isSwipingBottomRef = remember { AtomicBoolean(false) }

    GlassSurface(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp)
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
        shape = RoundedCornerShape(24.dp),
        strong = true,
    ) {
        Column(Modifier.fillMaxWidth()) {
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

            Row(
                Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!inSelection) {
                    IconButton(
                        onClick = { ops.history(false) },
                        enabled = pane.canBack,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_back"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali",
                            tint = if (pane.canBack) t.palette.text else t.palette.muted.copy(0.35f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = { ops.up(pane.index) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_up"),
                    ) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Naik folder", tint = t.palette.text, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { ops.refreshActivePane(pane.index) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_refresh"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = t.palette.text, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = onCreate,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_create"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Tambah", tint = t.accent, modifier = Modifier.size(22.dp))
                    }
                    IconButton(
                        onClick = { ops.syncPanes() },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_sync"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = "Tukar & sinkron panel", tint = t.palette.text, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = onOpenHistorySheet,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_places"),
                    ) {
                        Icon(Icons.Rounded.Bookmarks, contentDescription = "Sejarah & bookmark", tint = t.palette.text, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { ops.history(true) },
                        enabled = pane.canFwd,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_fwd"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Maju",
                            tint = if (pane.canFwd) t.palette.text else t.palette.muted.copy(0.35f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    IconButton(
                        onClick = { ops.selectAll(pane.index) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_sel_all"),
                    ) {
                        Icon(Icons.Rounded.SelectAll, contentDescription = "Pilih semua", tint = t.accent, modifier = Modifier.size(21.dp))
                    }
                    IconButton(
                        onClick = { ops.invertSelection(pane.index) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_sel_invert"),
                    ) {
                        Icon(Icons.Rounded.Flip, contentDescription = "Balik pilihan", tint = t.palette.text, modifier = Modifier.size(21.dp))
                    }
                    IconButton(
                        onClick = { ops.clearSelection(pane.index) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_sel_clear"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Batal pilih", tint = Color(0xFFEF4444), modifier = Modifier.size(21.dp))
                    }
                    IconButton(
                        onClick = { ops.rangeSelect(pane.index) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_sel_range"),
                    ) {
                        Icon(Icons.Rounded.LinearScale, contentDescription = "Pilih rentang", tint = t.palette.text, modifier = Modifier.size(21.dp))
                    }
                    IconButton(
                        onClick = { ops.openActionSheetForPane(pane.index) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("btn_sel_actions"),
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = "Menu aksi batch", tint = t.accent, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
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
    var isFolder by remember { mutableStateOf<Boolean?>(null) }
    var name by remember { mutableStateOf("") }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        GlassSurface(Modifier.fillMaxWidth(), strong = true) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isFolder == null) {
                    Text("Buat & Tab Baru", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    if (canCreateFiles) {
                        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), onClick = { isFolder = true }) {
                            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Folder, null, tint = t.accent)
                                Text("Folder baru", color = t.palette.text, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), onClick = { isFolder = false }) {
                            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Rounded.InsertDriveFile, null, tint = t.accent)
                                Text("File baru", color = t.palette.text, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), onClick = onNewFolderTab) {
                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Tab, null, tint = t.accent)
                            Text("Tab Baru", color = t.palette.text, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), onClick = onNewTrashTab) {
                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = t.accent)
                            Text("Tab Tempat Sampah", color = t.palette.text, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Text(if (isFolder == true) "Nama Folder" else "Nama File", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    androidx.compose.material3.OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Batal", color = t.palette.muted) }
                        androidx.compose.material3.TextButton(onClick = { onCreate(isFolder == true, name.trim()) }) {
                            Text("Buat", color = t.accent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
