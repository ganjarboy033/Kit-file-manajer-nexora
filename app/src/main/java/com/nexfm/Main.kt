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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.East
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.West
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import kotlin.math.abs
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
                            Row(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ui.panes.forEach { pane ->
                                    PaneCard(
                                        pane = pane,
                                        active = pane.index == ui.activePane,
                                        highlight = ui.highlightTarget,
                                        densityConfig = ui.densityConfig,
                                        ops = ops,
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                    )
                                }
                            }
                            MtBottomBar(
                                pane = ui.panes[ui.activePane],
                                ops = ops,
                                onCreate = {
                                    if (ui.panes[ui.activePane].zip != null) ops.toast("Isi ZIP hanya bisa dibaca")
                                    else showCreateChoice = true
                                },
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
                        CreateDialog(
                            onDismiss = { showCreateChoice = false },
                            onCreate = { isFolder, name ->
                                showCreateChoice = false
                                ops.createFolderOrFile(ui.panes[ui.activePane].dir, isFolder, name)
                            },
                        )
                    }

                    ModalHost(ui = ui, ops = ops, onFinishApp = { finish() })

                    ui.busyLabel?.let { lbl ->
                        BusyOverlay(label = lbl, onCancel = { ops.cancelBusy() })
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
    onOpenDrawer: () -> Unit,
    onOpenTheme: () -> Unit,
) {
    val t = Nx.tokens
    val active = ui.panes[ui.activePane]
    val pathText = active.zip?.let { "${it.name}/${active.prefix}" } ?: active.dir.path
    val sideTag = if (ui.activePane == 0) "KIRI" else "KANAN"

    GlassSurface(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        shape = CircleShape,
        strong = true,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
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
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "NexFM",
                        color = t.palette.text,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                    )
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(t.accent.copy(alpha = 0.20f))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(sideTag, color = t.accent, fontWeight = FontWeight.Bold, fontSize = 9.sp)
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
            IconButton(onClick = { ops.promptGlobalFilter() }, modifier = Modifier.testTag("filter_button")) {
                Icon(
                    Icons.Rounded.FilterList,
                    contentDescription = "Saring",
                    tint = if (ui.globalFilter.isNotEmpty()) t.accent else t.palette.text,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onOpenTheme, modifier = Modifier.testTag("theme_button")) {
                Icon(Icons.Rounded.Palette, contentDescription = "Tema Nexora", tint = t.accent, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = { ops.showMainMenu() }, modifier = Modifier.testTag("menu_button")) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Menu lainnya", tint = t.palette.text, modifier = Modifier.size(20.dp))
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
    highlight: HighlightTarget?,
    densityConfig: UiDensityConfig,
    ops: Ops,
    modifier: Modifier = Modifier,
) {
    val t = Nx.tokens
    val toRight = pane.index == 0
    val sideLabel = if (toRight) "KIRI" else "KANAN"
    val borderColor = if (active) t.accent.copy(alpha = 0.85f) else Color.Transparent
    val listState = rememberLazyListState()
    var activeRgbKey by remember { mutableStateOf<String?>(null) }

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
        modifier = modifier.border(if (active) 1.5.dp else 0.dp, borderColor, com.nexfm.ui.presets.nxShape()),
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
                            text = pane.zip?.name ?: pane.dir.name.ifEmpty { "/" },
                            color = t.palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = if (pane.sel.isNotEmpty()) {
                            "${pane.sel.size} dipilih · ketuk terpilih untuk aksi"
                        } else {
                            "${pane.folders} Folder • ${pane.files} File • ${pane.usedText}/${pane.totalText}"
                        },
                        color = if (pane.sel.isNotEmpty()) t.accent else t.palette.muted,
                        fontWeight = if (pane.sel.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { ops.up(pane.index) }) {
                    Icon(
                        Icons.Rounded.ArrowUpward,
                        contentDescription = "Naik folder di panel $sideLabel",
                        tint = if (active) t.accent else t.palette.muted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            if (pane.items.isEmpty()) {
                Box(
                    Modifier.fillMaxSize().clickable { ops.selectPane(pane.index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Kosong", color = t.palette.muted, fontSize = 12.sp)
                }
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(pane.items, key = { _, it -> it.key }) { idx, item ->
                        FileRow(
                            item = item,
                            selected = item.key in pane.sel,
                            rgbHighlighted = item.key == activeRgbKey,
                            densityConfig = densityConfig,
                            onTap = { ops.onItemTap(pane.index, item) },
                            onLongPress = { ops.onItemLongPress(pane.index, item) },
                            onSwipeRight = { ops.swipeSelect(pane.index, idx) },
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(
    item: FileItem,
    selected: Boolean,
    rgbHighlighted: Boolean,
    densityConfig: UiDensityConfig,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onSwipeRight: () -> Unit,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val thumb = rememberFileThumb(item.file)
    val sdf = remember { SimpleDateFormat("yy-MM-dd HH:mm", Locale.US) }
    val info = remember(item.time, item.size, item.dir) {
        buildString {
            if (item.time > 0) append(sdf.format(Date(item.time)))
            if (!item.dir) {
                if (isNotEmpty()) append(" · ")
                append(Formatter.formatShortFileSize(ctx, maxOf(0L, item.size)))
            }
        }
    }

    // Geser seperti karet (elastic spring snap-back)
    val dragOffset = remember { Animatable(0f) }
    var rawDrag by remember { mutableStateOf(0f) }
    var swiped by remember { mutableStateOf(false) }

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
    val iconBoxDp = if (compact) 24.dp else 32.dp
    val iconInnerDp = if (compact) 14.dp else 18.dp
    val rowSpacing = if (compact) 6.dp else 8.dp
    val titleSp = densityConfig.rowTextSp.sp
    val metaSp = (densityConfig.rowTextSp - 2.2f).coerceAtLeast(8.5f).sp
    val vPad = densityConfig.rowPaddingDp.dp

    Row(
        Modifier
            .fillMaxWidth()
            .then(rgbMod)
            .background(if (selected) t.accent.copy(alpha = 0.24f) else Color.Transparent)
            .offset { IntOffset(dragOffset.value.roundToInt(), 0) }
            .pointerInput(item.key) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        rawDrag = 0f
                        swiped = false
                    },
                    onHorizontalDrag = { _, dx ->
                        rawDrag += dx
                        val resisted = (rawDrag / (1f + abs(rawDrag) / 140f)).coerceIn(-48.dp.toPx(), 56.dp.toPx())
                        scope.launch { dragOffset.snapTo(resisted) }
                        if (!swiped && rawDrag > 44.dp.toPx()) {
                            swiped = true
                            onSwipeRight()
                        }
                    },
                    onDragEnd = {
                        scope.launch {
                            dragOffset.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            dragOffset.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    },
                )
            }
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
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
    var verticalDrag by remember { mutableStateOf(0f) }

    GlassSurface(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { verticalDrag = 0f },
                    onVerticalDrag = { _, dy ->
                        verticalDrag += dy
                        if (verticalDrag < -22.dp.toPx()) {
                            verticalDrag = 0f
                            onOpenHistorySheet()
                        }
                    },
                )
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
                Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { ops.history(false) }, enabled = pane.canBack, modifier = Modifier.testTag("btn_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Mundur", tint = if (pane.canBack) t.palette.text else t.palette.muted.copy(0.35f))
                }
                IconButton(onClick = { ops.up(pane.index) }, modifier = Modifier.testTag("btn_up")) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "Naik folder", tint = t.palette.text)
                }
                IconButton(onClick = onCreate, modifier = Modifier.testTag("btn_create")) {
                    Icon(Icons.Rounded.Add, contentDescription = "Buat baru", tint = t.accent)
                }
                IconButton(onClick = { ops.syncPanes() }, modifier = Modifier.testTag("btn_sync")) {
                    Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = "Samakan panel", tint = t.palette.text)
                }
                IconButton(onClick = onOpenHistorySheet, modifier = Modifier.testTag("btn_places")) {
                    Icon(Icons.Rounded.Bookmarks, contentDescription = "Sejarah & bookmark", tint = t.palette.text)
                }
                IconButton(onClick = { ops.history(true) }, enabled = pane.canFwd, modifier = Modifier.testTag("btn_fwd")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Maju", tint = if (pane.canFwd) t.palette.text else t.palette.muted.copy(0.35f))
                }
            }
        }
    }
}

@Composable
private fun CreateDialog(onDismiss: () -> Unit, onCreate: (Boolean, String) -> Unit) {
    val t = Nx.tokens
    var isFolder by remember { mutableStateOf<Boolean?>(null) }
    var name by remember { mutableStateOf("") }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        GlassSurface(Modifier.fillMaxWidth(), strong = true) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isFolder == null) {
                    Text("Buat Baru", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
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
