package com.nexfm.mp

import android.content.Intent
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.Ops
import com.nexfm.Prov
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
import java.util.Locale

@Composable
fun InstalledAppsModalContent(
    ops: Ops,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val saf = remember(ctx) { SafBridge(ctx) }
    val backGuard = rememberDoubleBackGuard()

    var loading by remember { mutableStateOf(true) }
    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var filterMode by remember { mutableIntStateOf(0) } // 0 = Pengguna, 1 = Sistem, 2 = Semua
    var mergeSplits by remember { mutableStateOf(true) }

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("") }
    var extractedFile by remember { mutableStateOf<File?>(null) }
    val isWorking = activeJob?.isActive == true

    BackHandler(enabled = isWorking) {
        backGuard.onBackPress(ctx, onToast = { ops.toast(it) }) {
            activeJob?.cancel()
            activeJob = null
            statusText = "Ekstraksi dibatalkan"
        }
    }

    LaunchedEffect(Unit) {
        loading = true
        apps = runCatching { InstalledAppEngine.loadInstalledApps(ctx) }.getOrDefault(emptyList())
        loading = false
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Apps, "Ekstraktor Aplikasi Terpasang", tint = t.accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text("Ekstrak Aplikasi Terpasang", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text(
                        "Tujuan: ${ops.activeDir().path}",
                        color = t.palette.muted,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = { if (!isWorking) ops.dismissModal() else ops.toast("Tekan Kembali 2x untuk membatalkan") },
                modifier = Modifier.testTag("app_extractor_close_btn"),
            ) {
                Icon(Icons.Rounded.Close, "Tutup", tint = t.palette.muted)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Cari nama aplikasi atau package…", fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("app_extractor_search"),
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(0 to "Aplikasi Pengguna", 1 to "Sistem", 2 to "Semua")) { (idx, label) ->
                FilterChip(
                    selected = filterMode == idx,
                    onClick = { filterMode = idx },
                    label = { Text(label, fontSize = 11.5.sp) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = t.accent.copy(alpha = 0.22f),
                        selectedLabelColor = t.accent,
                    ),
                )
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Gabung otomatis Split APK menjadi .apk tunggal", color = t.palette.text, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
            Switch(checked = mergeSplits, onCheckedChange = { mergeSplits = it })
        }

        if (isWorking || statusText.isNotBlank()) {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(statusText, color = t.palette.text, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    if (isWorking) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                            color = t.accent,
                        )
                    }
                    extractedFile?.let { f ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (f.name.lowercase(Locale.ROOT).endsWith(".apk")) {
                                OutlinedButton(
                                    onClick = { ops.openApkSuite(f, 0) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) {
                                    Text("Studio APK", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val share = Intent(Intent.ACTION_SEND)
                                        .setType(Prov.mime(f.name))
                                        .putExtra(Intent.EXTRA_STREAM, Prov.uri(f))
                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    runCatching { ctx.startActivity(Intent.createChooser(share, "Bagikan ${f.name}")) }
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Rounded.Share, null, tint = t.accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Bagikan", color = t.palette.text, fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }
        }

        if (loading) {
            Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = t.accent)
            }
        } else {
            val filtered = remember(apps, query, filterMode) {
                val q = query.trim().lowercase(Locale.ROOT)
                apps.filter { app ->
                    val matchMode = when (filterMode) {
                        0 -> !app.isSystemApp
                        1 -> app.isSystemApp
                        else -> true
                    }
                    val matchQuery = q.isEmpty() ||
                        app.appName.lowercase(Locale.ROOT).contains(q) ||
                        app.packageName.lowercase(Locale.ROOT).contains(q)
                    matchMode && matchQuery
                }
            }

            Text("${filtered.size} aplikasi ditemukan", color = t.palette.muted, fontSize = 11.sp)

            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 310.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                        Row(
                            Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val bmp = app.icon
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = app.appName,
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                                )
                            } else {
                                Icon(Icons.Rounded.Android, app.appName, tint = t.accent, modifier = Modifier.size(44.dp))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(app.appName, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.packageName, color = t.accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val splitTag = if (app.splitSourceDirs.isNotEmpty()) " • Split (${app.splitSourceDirs.size + 1})" else ""
                                Text(
                                    "v${app.versionName} • ${Formatter.formatShortFileSize(ctx, app.totalSize)}$splitTag",
                                    color = t.palette.muted,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                enabled = !isWorking,
                                modifier = Modifier.testTag("extract_app_${app.packageName}"),
                                onClick = {
                                    val destDir = ops.activeDir()
                                    extractedFile = null
                                    val job = scope.launch {
                                        val task = TaskQueueManager.registerExternal(TaskKind.EXTRACT, "Ekstrak ${app.appName}")
                                        try {
                                            val out = InstalledAppEngine.extractApp(ctx, saf, app, destDir, mergeSplits) { p, m ->
                                                progress = p
                                                statusText = m
                                                TaskQueueManager.updateExternal(task.id, (p * 100).toInt(), 100, m, p)
                                            }
                                            extractedFile = out
                                            TaskQueueManager.finishExternal(task.id)
                                            ops.toast("Diekstrak ke ${out.name}")
                                            ops.refresh()
                                        } catch (_: CancellationException) {
                                            TaskQueueManager.finishExternal(task.id, cancelled = true)
                                        } catch (e: Exception) {
                                            TaskQueueManager.finishExternal(task.id, error = e.message)
                                            statusText = "Gagal: ${e.message}"
                                            ops.toast(statusText)
                                        }
                                    }
                                    activeJob = job
                                },
                            ) {
                                Icon(Icons.Rounded.Download, "Ekstrak ${app.appName}", tint = t.accent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OtaPayloadModalContent(
    file: File,
    ops: Ops,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val saf = remember(ctx) { SafBridge(ctx) }
    val backGuard = rememberDoubleBackGuard()

    var loading by remember(file.path) { mutableStateOf(true) }
    var error by remember(file.path) { mutableStateOf<String?>(null) }
    var manifest by remember(file.path) { mutableStateOf<OtaPayloadManifest?>(null) }
    val checkedMap = remember(file.path) { mutableStateMapOf<String, Boolean>() }

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("") }
    val isWorking = activeJob?.isActive == true

    BackHandler(enabled = isWorking) {
        backGuard.onBackPress(ctx, onToast = { ops.toast(it) }) {
            activeJob?.cancel()
            activeJob = null
            statusText = "Dibatalkan"
        }
    }

    LaunchedEffect(file.path) {
        loading = true
        error = null
        runCatching { OtaPayloadEngine.inspectPayload(ctx, file) }
            .onSuccess { m ->
                manifest = m
                val commonBoot = setOf("boot", "init_boot", "vendor_boot", "dtbo", "vbmeta")
                m.partitions.forEach { p ->
                    checkedMap[p.name] = p.name in commonBoot
                }
            }
            .onFailure { error = it.message ?: "Gagal membaca payload.bin" }
        loading = false
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.SystemUpdate, "OTA Payload Extractor", tint = t.accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text("Ekstraktor OTA payload.bin", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text(file.name, color = t.palette.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = { if (!isWorking) ops.dismissModal() }) {
                Icon(Icons.Rounded.Close, "Tutup", tint = t.palette.muted)
            }
        }

        if (loading) {
            Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = t.accent)
                    Text("Mendekode DeltaArchiveManifest OTA…", color = t.palette.muted, fontSize = 12.sp)
                }
            }
        } else if (error != null) {
            Text(error ?: "", color = t.error, fontSize = 12.sp)
        } else {
            val m = manifest
            if (m != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { m.partitions.forEach { checkedMap[it.name] = true } }) {
                        Text("Pilih Semua", color = t.accent, fontSize = 11.5.sp)
                    }
                    TextButton(onClick = {
                        val bootSet = setOf("boot", "init_boot", "vendor_boot", "dtbo", "vbmeta", "recovery")
                        m.partitions.forEach { checkedMap[it.name] = it.name in bootSet }
                    }) {
                        Text("Hanya Boot/VBMeta", color = t.accent, fontSize = 11.5.sp)
                    }
                    TextButton(onClick = { m.partitions.forEach { checkedMap[it.name] = false } }) {
                        Text("Kosongkan", color = t.palette.muted, fontSize = 11.5.sp)
                    }
                }

                if (isWorking || statusText.isNotBlank()) {
                    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(statusText, color = t.palette.text, fontSize = 11.5.sp)
                            if (isWorking) {
                                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape), color = t.accent)
                            }
                        }
                    }
                }

                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(m.partitions, key = { it.name }) { part ->
                        val checked = checkedMap[part.name] == true
                        GlassSurface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            onClick = { checkedMap[part.name] = !checked },
                        ) {
                            Row(
                                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Checkbox(checked = checked, onCheckedChange = { checkedMap[part.name] = it })
                                Column(Modifier.weight(1f)) {
                                    Text("${part.name}.img", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(
                                        "${Formatter.formatShortFileSize(ctx, part.sizeBytes)} • ${part.operations.size} blok operasi",
                                        color = t.palette.muted,
                                        fontSize = 10.5.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                val selectedList = m.partitions.filter { checkedMap[it.name] == true }
                PrimaryButton(
                    text = if (isWorking) "Mengekstrak Partisi…" else "Ekstrak ${selectedList.size} Partisi (.img)",
                    enabled = !isWorking && selectedList.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ota_extract_btn"),
                    onClick = {
                        val outDir = File(file.parentFile ?: ops.activeDir(), "${file.nameWithoutExtension}_extracted")
                        val job = scope.launch {
                            val task = TaskQueueManager.registerExternal(TaskKind.EXTRACT, "OTA ${file.name}")
                            try {
                                val res = OtaPayloadEngine.extractPartitions(ctx, saf, m, selectedList, outDir) { p, msg ->
                                    progress = p
                                    statusText = msg
                                    TaskQueueManager.updateExternal(task.id, (p * 100).toInt(), 100, msg, p)
                                }
                                TaskQueueManager.finishExternal(task.id)
                                ops.toast("${res.size} image partisi diekstrak ke ${outDir.name}")
                                ops.refresh()
                            } catch (_: CancellationException) {
                                TaskQueueManager.finishExternal(task.id, cancelled = true)
                            } catch (e: Exception) {
                                TaskQueueManager.finishExternal(task.id, error = e.message)
                                statusText = "Gagal ekstrak OTA: ${e.message}"
                                ops.toast(statusText)
                            }
                        }
                        activeJob = job
                    },
                )
            }
        }
    }
}
