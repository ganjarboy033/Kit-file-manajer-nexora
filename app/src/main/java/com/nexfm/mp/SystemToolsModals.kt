package com.nexfm.mp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.Ops
import com.nexfm.SafBridge
import com.nexfm.rememberDoubleBackGuard
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import java.io.File

@Composable
fun CommandShellModalContent(
    initialScriptFile: File?,
    ops: Ops,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val backGuard = rememberDoubleBackGuard()

    val workDir = remember(initialScriptFile?.path) {
        initialScriptFile?.parentFile ?: ops.activeDir()
    }
    var command by remember(initialScriptFile?.path) {
        mutableStateOf(
            if (initialScriptFile != null) "sh \"${initialScriptFile.absolutePath}\""
            else "ls -la",
        )
    }
    var privilege by remember { mutableStateOf(ShellPrivilege.STANDARD) }
    var output by remember { mutableStateOf("Direktori kerja: ${workDir.absolutePath}\nSiap menerima perintah.\n") }
    val history = remember { mutableStateListOf("ls -la", "pwd", "df -h", "getprop ro.build.version.release") }
    var runningJob by remember { mutableStateOf<Job?>(null) }

    val isRunning = runningJob?.isActive == true

    BackHandler(enabled = isRunning) {
        backGuard.onBackPress(ctx, onToast = { ops.toast(it) }) {
            runningJob?.cancel()
            runningJob = null
            output += "\n[Proses dihentikan oleh pengguna]\n"
        }
    }

    fun execute(cmd: String) {
        val clean = cmd.trim()
        if (clean.isEmpty()) return
        if (clean !in history) history.add(0, clean)
        runningJob?.cancel()
        output += "\n$ $clean\n"
        runningJob = scope.launch {
            try {
                val code = SystemToolsEngine.runShellCommand(clean, workDir, privilege) { chunk ->
                    if (output.length < 120_000) output += chunk
                }
                output += "\n[Selesai, kode=$code]\n"
            } catch (_: CancellationException) {
            } catch (e: Exception) {
                output += "\n[Gagal: ${e.message}]\n"
            }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Terminal, "Command Shell", tint = t.accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text("Terminal Command Shell", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text(workDir.absolutePath, color = t.palette.muted, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Shell Output", output))
                ops.toast("Output disalin")
            }) {
                Icon(Icons.Rounded.ContentCopy, "Salin output", tint = t.accent)
            }
            IconButton(onClick = { if (!isRunning) ops.dismissModal() }) {
                Icon(Icons.Rounded.Close, "Tutup", tint = t.palette.muted)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ShellPrivilege.entries) { mode ->
                FilterChip(
                    selected = privilege == mode,
                    onClick = { privilege = mode },
                    label = { Text(mode.label, fontSize = 11.sp) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = t.accent.copy(alpha = 0.22f),
                        selectedLabelColor = t.accent,
                    ),
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(history.take(8)) { cmdItem ->
                FilterChip(
                    selected = false,
                    onClick = { command = cmdItem },
                    label = { Text(cmdItem, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, maxLines = 1) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }

        OutlinedTextField(
            value = command,
            onValueChange = { command = it },
            label = { Text("Perintah Shell") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("shell_cmd_input"),
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(
                text = if (isRunning) "Berjalan…" else "Jalankan",
                enabled = !isRunning,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("shell_run_btn"),
                onClick = { execute(command) },
            )
            if (isRunning) {
                OutlinedButton(
                    onClick = {
                        runningJob?.cancel()
                        runningJob = null
                        output += "\n[Dihentikan]\n"
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("shell_stop_btn"),
                ) {
                    Icon(Icons.Rounded.Stop, "Hentikan", tint = t.error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Hentikan", color = t.error, fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onClick = { output = "" },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Bersihkan", color = t.palette.muted)
                }
            }
        }

        GlassSurface(Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 280.dp), shape = RoundedCornerShape(12.dp)) {
            SelectionContainer {
                Text(
                    output,
                    color = t.palette.text,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp),
                )
            }
        }
    }
}

@Composable
fun SqliteViewerModalContent(
    file: File,
    ops: Ops,
) {
    val t = Nx.tokens
    val scope = rememberCoroutineScope()

    var loading by remember(file.path) { mutableStateOf(true) }
    var readOnly by remember(file.path) { mutableStateOf(true) }
    var tables by remember(file.path) { mutableStateOf<List<SqliteTableInfo>>(emptyList()) }
    var selectedTable by remember(file.path) { mutableStateOf<String?>(null) }
    var queryText by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<SqliteQueryResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var pageOffset by remember { mutableIntStateOf(0) }
    var editingRow by remember { mutableStateOf<Pair<Long, List<String>>?>(null) }

    fun loadTablesAndFirst() {
        loading = true
        error = null
        scope.launch {
            runCatching { SystemToolsEngine.inspectSqliteTables(file) }
                .onSuccess { (ro, list) ->
                    readOnly = ro
                    tables = list
                    val first = selectedTable?.takeIf { s -> list.any { it.name == s } } ?: list.firstOrNull()?.name
                    selectedTable = first
                    if (first != null) {
                        result = SystemToolsEngine.queryTable(file, first, 100, pageOffset)
                    }
                }
                .onFailure { error = it.message ?: "Gagal membuka database SQLite" }
            loading = false
        }
    }

    LaunchedEffect(file.path) {
        loadTablesAndFirst()
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Storage, "Editor SQLite", tint = t.accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text("Penampil & Editor SQLite", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text(
                        "${file.name} • ${if (readOnly) "Baca Saja" else "Baca/Tulis"}",
                        color = if (readOnly) t.palette.muted else t.accent,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = { ops.dismissModal() }) {
                Icon(Icons.Rounded.Close, "Tutup", tint = t.palette.muted)
            }
        }

        if (loading) {
            Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = t.accent)
            }
        } else {
            error?.let { Text(it, color = t.error, fontSize = 11.5.sp) }

            if (tables.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(tables, key = { it.name }) { tbl ->
                        FilterChip(
                            selected = selectedTable == tbl.name,
                            onClick = {
                                selectedTable = tbl.name
                                pageOffset = 0
                                scope.launch {
                                    runCatching { SystemToolsEngine.queryTable(file, tbl.name, 100, 0) }
                                        .onSuccess { result = it; error = null }
                                        .onFailure { error = it.message }
                                }
                            },
                            label = { Text("${tbl.name} (${tbl.rowCount})", fontSize = 11.sp) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = t.accent.copy(alpha = 0.22f),
                                selectedLabelColor = t.accent,
                            ),
                        )
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = queryText,
                    onValueChange = { queryText = it },
                    placeholder = { Text("Kueri SQL kustom (SELECT / UPDATE / DELETE)…", fontSize = 11.5.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("sqlite_sql_input"),
                )
                IconButton(onClick = {
                    val q = queryText.trim()
                    if (q.isNotEmpty()) {
                        scope.launch {
                            runCatching { SystemToolsEngine.executeRawSql(file, q) }
                                .onSuccess { res ->
                                    result = res
                                    error = null
                                    if (res.columns.isEmpty()) loadTablesAndFirst()
                                }
                                .onFailure { error = it.message }
                        }
                    }
                }) {
                    Icon(Icons.Rounded.PlayArrow, "Jalankan SQL", tint = t.accent)
                }
            }

            editingRow?.let { (rowId, rowVals) ->
                val cols = result?.columns.orEmpty()
                val draft = remember(rowId) {
                    mutableStateMapOf<String, String>().apply {
                        cols.forEachIndexed { idx, col -> put(col, rowVals.getOrElse(idx) { "" }) }
                    }
                }
                GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), strong = true) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Edit Baris (rowid=$rowId)", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        cols.take(6).forEach { col ->
                            OutlinedTextField(
                                value = draft[col].orEmpty(),
                                onValueChange = { draft[col] = it },
                                label = { Text(col) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = {
                                val tName = selectedTable ?: return@TextButton
                                scope.launch {
                                    runCatching { SystemToolsEngine.deleteRowByRowId(file, tName, rowId) }
                                        .onSuccess {
                                            editingRow = null
                                            loadTablesAndFirst()
                                        }
                                        .onFailure { error = it.message }
                                }
                            }) { Text("Hapus Baris", color = t.error) }
                            Row {
                                TextButton(onClick = { editingRow = null }) { Text("Batal", color = t.palette.muted) }
                                TextButton(onClick = {
                                    val tName = selectedTable ?: return@TextButton
                                    scope.launch {
                                        runCatching {
                                            SystemToolsEngine.updateRowByRowId(
                                                file,
                                                SystemToolsEngine.FileOrString(tName),
                                                rowId,
                                                draft.toMap(),
                                            )
                                        }.onSuccess {
                                            editingRow = null
                                            loadTablesAndFirst()
                                        }.onFailure { error = it.message }
                                    }
                                }) { Text("Simpan", color = t.accent, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }

            result?.let { res ->
                Text(res.message, color = t.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                if (res.columns.isNotEmpty()) {
                    Text(res.columns.joinToString(" | "), color = t.accent, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    itemsIndexed(res.rows) { idx, row ->
                        val rowId = res.rowIds.getOrNull(idx)
                        GlassSurface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            onClick = {
                                if (!readOnly && rowId != null && selectedTable != null) {
                                    editingRow = rowId to row
                                }
                            },
                        ) {
                            Text(
                                row.joinToString(" | "),
                                color = t.palette.text,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(9.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShizukuDataModalContent(
    ops: Ops,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val saf = remember(ctx) { SafBridge(ctx) }

    var status by remember { mutableStateOf(SystemToolsEngine.queryShizukuStatus(ctx)) }
    var currentPath by remember { mutableStateOf("/storage/emulated/0/Android/data") }
    var entries by remember { mutableStateOf<List<ShizukuFileEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refreshList(target: String = currentPath) {
        status = SystemToolsEngine.queryShizukuStatus(ctx)
        if (!status.permissionGranted) return
        loading = true
        error = null
        scope.launch {
            runCatching { SystemToolsEngine.listViaShizuku(ctx, target) }
                .onSuccess {
                    currentPath = target
                    entries = it
                }
                .onFailure { error = it.message }
            loading = false
        }
    }

    DisposableEffect(Unit) {
        val listener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
            status = SystemToolsEngine.queryShizukuStatus(ctx)
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                refreshList(currentPath)
            }
        }
        runCatching { Shizuku.addRequestPermissionResultListener(listener) }
        onDispose { runCatching { Shizuku.removeRequestPermissionResultListener(listener) } }
    }

    LaunchedEffect(Unit) {
        if (status.permissionGranted) refreshList(currentPath)
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AdminPanelSettings, "Shizuku Android/data", tint = t.accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text("Akses /Android/data (Shizuku)", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text(currentPath, color = t.accent, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = { refreshList(currentPath) }) {
                Icon(Icons.Rounded.Refresh, "Segarkan", tint = t.accent)
            }
            IconButton(onClick = { ops.dismissModal() }) {
                Icon(Icons.Rounded.Close, "Tutup", tint = t.palette.muted)
            }
        }

        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    when {
                        !status.binderAlive -> "Layanan Shizuku tidak aktif. Buka aplikasi Shizuku lalu mulai layanan (Wireless Debugging / Root)."
                        !status.permissionGranted -> "Shizuku aktif (v${status.version}), tetapi izin untuk GZ Manager belum diberikan."
                        else -> "Terhubung ke Shizuku (v${status.version}, UID ${status.uid})"
                    },
                    color = if (status.permissionGranted) t.accent else t.palette.text,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (status.binderAlive && !status.permissionGranted) {
                    PrimaryButton(
                        text = "Berikan Izin Shizuku",
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("shizuku_request_perm_btn"),
                        onClick = {
                            runCatching { Shizuku.requestPermission(1001) }
                                .onFailure { error = it.message }
                        },
                    )
                }
            }
        }

        if (status.permissionGranted) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = currentPath == "/storage/emulated/0/Android/data",
                        onClick = { refreshList("/storage/emulated/0/Android/data") },
                        label = { Text("Android/data", fontSize = 11.sp) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
                item {
                    FilterChip(
                        selected = currentPath == "/storage/emulated/0/Android/obb",
                        onClick = { refreshList("/storage/emulated/0/Android/obb") },
                        label = { Text("Android/obb", fontSize = 11.sp) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
                if (currentPath.count { it == '/' } > 4) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { refreshList(currentPath.substringBeforeLast('/')) },
                            label = { Text(".. Induk", fontSize = 11.sp) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }
        }

        error?.let { Text(it, color = t.error, fontSize = 11.5.sp) }

        if (loading) {
            Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = t.accent)
            }
        } else if (status.permissionGranted) {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(entries, key = { it.path }) { item ->
                    GlassSurface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            if (item.isDir) {
                                refreshList(item.path)
                            } else {
                                val dest = File(ops.activeDir(), item.name)
                                scope.launch {
                                    runCatching { SystemToolsEngine.copyViaShizukuToLocal(saf, item.path, dest) }
                                        .onSuccess {
                                            ops.toast("Disalin ke ${dest.name}")
                                            ops.refresh()
                                        }
                                        .onFailure { error = it.message }
                                }
                            }
                        },
                    ) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                if (item.isDir) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.InsertDriveFile,
                                null,
                                tint = if (item.isDir) t.accent else t.palette.text,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(item.appLabel ?: item.name, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (item.appLabel != null) item.name else if (item.isDir) "Folder" else Formatter.formatShortFileSize(ctx, item.size),
                                    color = t.palette.muted,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!item.isDir) {
                                Icon(Icons.Rounded.Download, "Salin ke panel aktif", tint = t.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
