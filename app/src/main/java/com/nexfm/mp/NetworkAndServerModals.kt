package com.nexfm.mp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.Ops
import com.nexfm.SafBridge
import com.nexfm.TaskKind
import com.nexfm.TaskQueueManager
import com.nexfm.rememberDoubleBackGuard
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun NetworkClientModalContent(
    ops: Ops,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(ctx) { NetworkProfileStore(ctx) }
    val saf = remember(ctx) { SafBridge(ctx) }
    val backGuard = rememberDoubleBackGuard()

    var profiles by remember { mutableStateOf(store.loadAll()) }
    var editingProfile by remember { mutableStateOf<NetworkProfile?>(null) }
    var activeProfile by remember { mutableStateOf<NetworkProfile?>(null) }
    var remotePath by remember { mutableStateOf("/") }
    var remoteEntries by remember { mutableStateOf<List<RemoteEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var transferStatus by remember { mutableStateOf("") }
    var statusError by remember { mutableStateOf<String?>(null) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var showUploadPicker by remember { mutableStateOf(false) }
    var showMkdirPrompt by remember { mutableStateOf(false) }

    val isWorking = activeJob?.isActive == true

    BackHandler(enabled = isWorking || activeProfile != null || editingProfile != null) {
        if (isWorking) {
            backGuard.onBackPress(ctx, onToast = { ops.toast(it) }) {
                activeJob?.cancel()
                activeJob = null
                loading = false
                transferStatus = "Transfer dibatalkan"
            }
        } else if (editingProfile != null) {
            editingProfile = null
        } else if (activeProfile != null) {
            activeProfile = null
        }
    }

    fun loadRemote(profile: NetworkProfile, targetPath: String) {
        activeJob?.cancel()
        loading = true
        statusError = null
        activeJob = scope.launch {
            try {
                val list = NetworkEngine.listDirectory(profile, targetPath)
                remotePath = targetPath
                remoteEntries = list
            } catch (_: CancellationException) {
            } catch (e: Exception) {
                statusError = e.message ?: "Gagal membuka direktori remote"
            } finally {
                loading = false
            }
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (activeProfile != null || editingProfile != null) {
                    IconButton(onClick = {
                        if (editingProfile != null) editingProfile = null else activeProfile = null
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", tint = t.accent)
                    }
                } else {
                    Icon(Icons.Rounded.Cloud, "Klien Jaringan", tint = t.accent, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            editingProfile != null -> "Profil Koneksi Remote"
                            activeProfile != null -> "${activeProfile!!.name} (${activeProfile!!.protocol.label})"
                            else -> "Klien Jaringan (FTP / SFTP / SMB / WebDAV)"
                        },
                        color = t.palette.text,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (activeProfile != null) {
                        Text(remotePath, color = t.accent, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            IconButton(onClick = { if (!isWorking) ops.dismissModal() }) {
                Icon(Icons.Rounded.Close, "Tutup", tint = t.palette.muted)
            }
        }

        if (transferStatus.isNotBlank()) {
            Text(transferStatus, color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
        statusError?.let { err ->
            Text(err, color = t.error, fontSize = 11.5.sp)
        }

        when {
            editingProfile != null -> {
                var p by remember(editingProfile) { mutableStateOf(editingProfile!!) }
                var testing by remember { mutableStateOf(false) }
                var testResult by remember { mutableStateOf<String?>(null) }

                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 380.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(RemoteProtocol.entries) { proto ->
                                FilterChip(
                                    selected = p.protocol == proto,
                                    onClick = { p = p.copy(protocol = proto, port = proto.defaultPort) },
                                    label = { Text(proto.label, fontSize = 11.sp) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = t.accent.copy(alpha = 0.22f),
                                        selectedLabelColor = t.accent,
                                    ),
                                )
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = p.name,
                            onValueChange = { p = p.copy(name = it) },
                            label = { Text("Nama Profil") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = p.host,
                                onValueChange = { p = p.copy(host = it) },
                                label = { Text("Host / IP") },
                                singleLine = true,
                                modifier = Modifier.weight(0.72f),
                            )
                            OutlinedTextField(
                                value = p.port.toString(),
                                onValueChange = { v -> p = p.copy(port = v.toIntOrNull() ?: p.protocol.defaultPort) },
                                label = { Text("Port") },
                                singleLine = true,
                                modifier = Modifier.weight(0.28f),
                            )
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = p.username,
                                onValueChange = { p = p.copy(username = it) },
                                label = { Text(if (p.protocol == RemoteProtocol.S3_R2) "Access Key ID" else "Nama Pengguna") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = p.password,
                                onValueChange = { p = p.copy(password = it) },
                                label = { Text(if (p.protocol == RemoteProtocol.S3_R2) "Secret Access Key" else "Kata Sandi") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (p.protocol == RemoteProtocol.S3_R2) {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = p.bucket,
                                    onValueChange = { p = p.copy(bucket = it) },
                                    label = { Text("Nama Bucket") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = p.region,
                                    onValueChange = { p = p.copy(region = it) },
                                    label = { Text("Region (auto / us-east-1)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = p.basePath,
                            onValueChange = { p = p.copy(basePath = it) },
                            label = {
                                Text(
                                    when (p.protocol) {
                                        RemoteProtocol.SMB -> "Share & Awal Path (/Shared)"
                                        RemoteProtocol.S3_R2 -> "Prefix Folder (/)"
                                        else -> "Awal Path (/)"
                                    },
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Simpan kata sandi secara lokal", color = t.palette.text, fontSize = 12.sp)
                            Switch(checked = p.saveSecret, onCheckedChange = { p = p.copy(saveSecret = it) })
                        }
                    }
                    if (testResult != null) {
                        item {
                            Text(testResult ?: "", color = t.accent, fontSize = 11.5.sp)
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    testing = true
                                    testResult = "Menguji koneksi…"
                                    scope.launch {
                                        runCatching { NetworkEngine.testConnection(p) }
                                            .onSuccess { testResult = it }
                                            .onFailure { testResult = "Gagal: ${it.message}" }
                                        testing = false
                                    }
                                },
                                enabled = !testing && p.host.isNotBlank(),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text(if (testing) "Menguji…" else "Tes Koneksi", color = t.accent)
                            }
                            PrimaryButton(
                                text = "Simpan",
                                enabled = p.host.isNotBlank(),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("net_profile_save_btn"),
                                onClick = {
                                    val normalized = p.copy(
                                        name = p.name.ifBlank { p.host },
                                        basePath = p.basePath.ifBlank { "/" },
                                    )
                                    profiles = store.upsert(normalized)
                                    editingProfile = null
                                },
                            )
                        }
                    }
                }
            }

            activeProfile != null -> {
                val prof = activeProfile!!
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            val up = remotePath.trimEnd('/').substringBeforeLast('/', "").ifEmpty { "/" }
                            loadRemote(prof, up)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(".. Naik", color = t.palette.text, fontSize = 11.5.sp)
                    }
                    OutlinedButton(
                        onClick = { showUploadPicker = !showUploadPicker },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("net_upload_toggle_btn"),
                    ) {
                        Icon(Icons.Rounded.CloudUpload, null, tint = t.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Unggah", color = t.accent, fontSize = 11.5.sp)
                    }
                    OutlinedButton(
                        onClick = { showMkdirPrompt = !showMkdirPrompt },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.CreateNewFolder, "Folder baru remote", tint = t.accent, modifier = Modifier.size(16.dp))
                    }
                }

                if (showMkdirPrompt) {
                    var newFolder by remember { mutableStateOf("") }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newFolder,
                            onValueChange = { newFolder = it },
                            placeholder = { Text("Nama folder baru") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = {
                            val name = newFolder.trim()
                            if (name.isNotEmpty()) {
                                showMkdirPrompt = false
                                scope.launch {
                                    runCatching { NetworkEngine.createDir(prof, remotePath, name) }
                                        .onSuccess { loadRemote(prof, remotePath) }
                                        .onFailure { statusError = it.message }
                                }
                            }
                        }) { Text("Buat", color = t.accent, fontWeight = FontWeight.Bold) }
                    }
                }

                if (showUploadPicker) {
                    val localFiles = remember(ops.activeDir().path) {
                        ops.activeDir().listFiles { f -> f.isFile }?.sortedBy { it.name.lowercase() }?.take(20).orEmpty()
                    }
                    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Pilih berkas dari ${ops.activeDir().name} untuk diunggah:", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 150.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(localFiles, key = { it.absolutePath }) { lf ->
                                    TextButton(
                                        onClick = {
                                            showUploadPicker = false
                                            activeJob = scope.launch {
                                                val task = TaskQueueManager.registerExternal(TaskKind.COPY, "Unggah ${lf.name}")
                                                try {
                                                    NetworkEngine.uploadFile(prof, lf, remotePath, saf) { bytes ->
                                                        transferStatus = "Mengunggah ${lf.name}: ${Formatter.formatShortFileSize(ctx, bytes)}"
                                                    }
                                                    TaskQueueManager.finishExternal(task.id)
                                                    transferStatus = "Selesai mengunggah ${lf.name}"
                                                    loadRemote(prof, remotePath)
                                                } catch (_: CancellationException) {
                                                    TaskQueueManager.finishExternal(task.id, cancelled = true)
                                                } catch (e: Exception) {
                                                    TaskQueueManager.finishExternal(task.id, error = e.message)
                                                    statusError = e.message
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    ) {
                                        Text(lf.name, color = t.palette.text, modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                    }
                }

                if (loading) {
                    Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = t.accent)
                    }
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 310.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(remoteEntries, key = { it.path }) { entry ->
                            GlassSurface(
                                Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                onClick = {
                                    if (entry.isDir) {
                                        loadRemote(prof, entry.path)
                                    } else {
                                        val dest = File(ops.activeDir(), entry.name)
                                        activeJob = scope.launch {
                                            val task = TaskQueueManager.registerExternal(TaskKind.COPY, "Unduh ${entry.name}")
                                            try {
                                                NetworkEngine.downloadFile(prof, entry, dest, saf) { bytes ->
                                                    transferStatus = "Mengunduh ${entry.name}: ${Formatter.formatShortFileSize(ctx, bytes)}"
                                                }
                                                TaskQueueManager.finishExternal(task.id)
                                                transferStatus = "Disimpan ke ${dest.absolutePath}"
                                                ops.toast("Diunduh: ${entry.name}")
                                                ops.refresh()
                                            } catch (_: CancellationException) {
                                                TaskQueueManager.finishExternal(task.id, cancelled = true)
                                            } catch (e: Exception) {
                                                TaskQueueManager.finishExternal(task.id, error = e.message)
                                                statusError = e.message
                                            }
                                        }
                                    }
                                },
                            ) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(
                                        if (entry.isDir) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.InsertDriveFile,
                                        contentDescription = null,
                                        tint = if (entry.isDir) t.accent else t.palette.text,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(entry.name, color = t.palette.text, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (entry.isDir) "Folder" else Formatter.formatShortFileSize(ctx, entry.size),
                                            color = t.palette.muted,
                                            fontSize = 10.5.sp,
                                        )
                                    }
                                    if (!entry.isDir) {
                                        Icon(Icons.Rounded.CloudDownload, "Unduh ke panel aktif", tint = t.accent, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = {
                                        scope.launch {
                                            runCatching { NetworkEngine.deleteEntry(prof, entry) }
                                                .onSuccess { loadRemote(prof, remotePath) }
                                                .onFailure { statusError = it.message }
                                        }
                                    }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Hapus remote", tint = t.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                PrimaryButton(
                    text = "+ Tambah Koneksi (FTP / SFTP / SMB / WebDAV)",
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("net_add_profile_btn"),
                    onClick = {
                        editingProfile = NetworkProfile(name = "", protocol = RemoteProtocol.FTP, host = "")
                    },
                )
                if (profiles.isEmpty()) {
                    Text(
                        "Belum ada profil koneksi remote tersimpan. Ketuk tombol di atas untuk membuat profil baru.",
                        color = t.palette.muted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 310.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(profiles, key = { it.id }) { prof ->
                            GlassSurface(
                                Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                onClick = {
                                    activeProfile = prof
                                    loadRemote(prof, prof.basePath.ifBlank { "/" })
                                },
                            ) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Cloud, null, tint = t.accent, modifier = Modifier.size(20.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(prof.name, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("${prof.protocol.label} • ${prof.host}:${prof.port}", color = t.palette.muted, fontSize = 11.sp)
                                    }
                                    IconButton(onClick = { editingProfile = prof }) {
                                        Icon(Icons.Rounded.Add, "Ubah profil", tint = t.accent, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { profiles = store.delete(prof.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Hapus profil", tint = t.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HttpServerModalContent(
    ops: Ops,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val state by HttpFileServerEngine.state.collectAsState()
    var portText by remember { mutableStateOf(state.port.toString()) }
    var rootPath by remember { mutableStateOf(ops.activeDir().absolutePath) }
    var readOnly by remember { mutableStateOf(state.readOnly) }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Http, "Server File HTTP", tint = t.accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text("Server File HTTP (Wi-Fi)", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text(
                        if (state.running) "Aktif • ${state.requestCount} permintaan" else "Siap dijalankan di jaringan lokal",
                        color = if (state.running) t.accent else t.palette.muted,
                        fontSize = 11.sp,
                    )
                }
            }
            IconButton(onClick = { ops.dismissModal() }) {
                Icon(Icons.Rounded.Close, "Tutup", tint = t.palette.muted)
            }
        }

        OutlinedTextField(
            value = rootPath,
            onValueChange = { rootPath = it },
            label = { Text("Folder yang Dibagikan") },
            enabled = !state.running,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = portText,
                onValueChange = { portText = it },
                label = { Text("Port") },
                enabled = !state.running,
                singleLine = true,
                modifier = Modifier.weight(0.42f),
            )
            Row(Modifier.weight(0.58f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Hanya Baca", color = t.palette.text, fontSize = 12.sp)
                Switch(checked = readOnly, enabled = !state.running, onCheckedChange = { readOnly = it })
            }
        }

        PrimaryButton(
            text = if (state.running) "Hentikan Server HTTP" else "Nyalakan Server HTTP",
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("http_server_toggle_btn"),
            onClick = {
                if (state.running) {
                    HttpFileServerEngine.stop()
                } else {
                    val dir = File(rootPath.trim()).takeIf { it.isDirectory } ?: ops.activeDir()
                    val port = portText.toIntOrNull() ?: 8080
                    HttpFileServerEngine.start(ctx, dir, port, readOnly)
                }
            },
        )

        state.error?.let { Text(it, color = t.error, fontSize = 12.sp) }

        if (state.running && state.urls.isNotEmpty()) {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Wifi, null, tint = t.accent, modifier = Modifier.size(16.dp))
                        Text("Buka alamat ini di browser PC / ponsel lain:", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                    }
                    state.urls.forEach { url ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(url, color = t.palette.text, fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("URL Server", url))
                                ops.toast("URL disalin")
                            }) {
                                Icon(Icons.Rounded.ContentCopy, "Salin URL", tint = t.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        if (state.logs.isNotEmpty()) {
            Text("Log Akses Terbaru:", color = t.palette.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 150.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                items(state.logs) { line ->
                    Text(line, color = t.palette.text, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
                }
            }
        }
    }
}

@Composable
fun LanTransferModalContent(
    ops: Ops,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val saf = remember(ctx) { SafBridge(ctx) }
    val state by LanTransferEngine.state.collectAsState()
    val ui by ops.ui.collectAsState()

    val selectedLocalFiles = remember(ui) {
        val p = ui.panes.getOrNull(ui.activePane)
        val fromSel = p?.items?.filter { it.key in p.sel && it.file != null && it.file.isFile }?.mapNotNull { it.file }.orEmpty()
        fromSel
    }

    var targetIp by remember { mutableStateOf("") }
    var targetPort by remember { mutableStateOf("45679") }
    var targetPin by remember { mutableStateOf("") }
    var sendStatus by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Wifi, "Transfer Wi-Fi LAN", tint = t.accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text("Transfer Wi-Fi LAN P2P", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text(
                        if (state.listening) "Aktif: ${state.localIp}:${state.tcpPort} • PIN: ${state.pairingPin}"
                        else "Kirim & terima berkas cepat antar perangkat Android di Wi-Fi sama",
                        color = if (state.listening) t.accent else t.palette.muted,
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

        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PrimaryButton(
                    text = if (state.listening) "Hentikan Penerima & Radar LAN" else "Aktifkan Penerima & Radar LAN",
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("lan_toggle_listen_btn"),
                    onClick = {
                        if (state.listening) {
                            LanTransferEngine.stopAll()
                        } else {
                            LanTransferEngine.startDiscoveryAndReceiver(
                                context = ctx,
                                saveDirProvider = { ops.activeDir() },
                                onReceivedFiles = { ops.refresh() },
                            )
                        }
                    },
                )
                if (state.listening) {
                    Text(
                        "Alamat Anda: ${state.localIp}:${state.tcpPort}   •   PIN Pasangan: ${state.pairingPin}",
                        color = t.accent,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                    )
                }
                if (state.lastEvent.isNotBlank()) {
                    Text(state.lastEvent, color = t.palette.muted, fontSize = 11.sp)
                }
            }
        }

        if (state.peers.isNotEmpty()) {
            Text("Perangkat Ditemukan di Wi-Fi (${state.peers.size})", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.peers, key = { it.id }) { peer ->
                    FilterChip(
                        selected = targetIp == peer.ip,
                        onClick = {
                            targetIp = peer.ip
                            targetPort = peer.tcpPort.toString()
                        },
                        label = { Text("${peer.deviceName} (${peer.ip})", fontSize = 11.sp) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }

        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Kirim ${selectedLocalFiles.size} Berkas Terpilih dari Panel Aktif",
                    color = t.palette.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = targetIp,
                        onValueChange = { targetIp = it },
                        label = { Text("IP Penerima") },
                        singleLine = true,
                        modifier = Modifier.weight(0.65f),
                    )
                    OutlinedTextField(
                        value = targetPin,
                        onValueChange = { targetPin = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("PIN (4 digit)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.35f),
                    )
                }
                if (sendStatus.isNotBlank()) {
                    Text(sendStatus, color = t.accent, fontSize = 11.sp)
                }
                PrimaryButton(
                    text = if (sending) "Mengirim Berkas…" else "Kirim Sekarang (${selectedLocalFiles.size} file)",
                    enabled = !sending && selectedLocalFiles.isNotEmpty() && targetIp.isNotBlank() && targetPin.length == 4,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("lan_send_btn"),
                    onClick = {
                        sending = true
                        scope.launch {
                            val task = TaskQueueManager.registerExternal(TaskKind.COPY, "LAN → $targetIp")
                            runCatching {
                                LanTransferEngine.sendFilesToPeer(
                                    context = ctx,
                                    saf = saf,
                                    host = targetIp,
                                    port = targetPort.toIntOrNull() ?: 45679,
                                    pin = targetPin,
                                    files = selectedLocalFiles,
                                ) { p, m ->
                                    sendStatus = m
                                    TaskQueueManager.updateExternal(task.id, (p * 100).toInt(), 100, m, p)
                                }
                            }.onSuccess {
                                TaskQueueManager.finishExternal(task.id)
                                ops.toast("Berkas terkirim ke $targetIp")
                            }.onFailure { err ->
                                TaskQueueManager.finishExternal(task.id, error = err.message)
                                sendStatus = "Gagal: ${err.message}"
                                ops.toast(sendStatus)
                            }
                            sending = false
                        }
                    },
                )
            }
        }
    }
}
