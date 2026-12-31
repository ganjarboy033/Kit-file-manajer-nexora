package com.nexfm.mp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import com.nexfm.AxmlDecoder
import java.util.zip.ZipFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import java.util.Locale

@Composable
fun ApkSuiteModalContent(
    file: File,
    initialTab: Int = 0, // 0 = Info/Proteksi, 1 = Signer/Cert, 2 = Split Merger
    ops: Ops,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val saf = remember(ctx) { SafBridge(ctx) }
    val backGuard = rememberDoubleBackGuard()

    val isSplitBundle = remember(file.name) {
        val n = file.name.lowercase(Locale.ROOT)
        n.endsWith(".apks") || n.endsWith(".xapk") || n.endsWith(".apkm")
    }
    var selectedTab by remember(file.path) { mutableIntStateOf(if (isSplitBundle && initialTab == 0) 2 else initialTab) }
    var summary by remember(file.path) { mutableStateOf<ApkSummary?>(null) }
    var loadingInfo by remember(file.path) { mutableStateOf(!isSplitBundle) }
    var infoError by remember(file.path) { mutableStateOf<String?>(null) }

    // Signing states
    var useBuiltInKey by remember { mutableStateOf(true) }
    var keystorePath by remember { mutableStateOf("") }
    var keystorePassword by remember { mutableStateOf("") }
    var keyAlias by remember { mutableStateOf("") }
    var keyPassword by remember { mutableStateOf("") }
    var detectedAliases by remember { mutableStateOf<List<String>>(emptyList()) }
    var v1Enabled by remember { mutableStateOf(true) }
    var v2Enabled by remember { mutableStateOf(true) }
    var v3Enabled by remember { mutableStateOf(true) }
    var outputApkName by remember(file.path) {
        mutableStateOf(
            if (isSplitBundle) "${file.nameWithoutExtension}_merged.apk"
            else "${file.nameWithoutExtension}_signed.apk",
        )
    }

    // Clone & AXML Patch states
    var clonePkgName by remember(file.path) { mutableStateOf("") }
    var cloneAppName by remember(file.path) { mutableStateOf("") }
    var cloneVerName by remember(file.path) { mutableStateOf("") }
    var cloneVerCode by remember(file.path) { mutableStateOf("") }
    var cloneDebuggable by remember(file.path) { mutableStateOf(false) }
    var cloneRewriteProviders by remember(file.path) { mutableStateOf(true) }
    var cloneOutputName by remember(file.path) { mutableStateOf("${file.nameWithoutExtension}_cloned.apk") }
    var manifestEditorVisible by remember(file.path) { mutableStateOf(false) }
    var rawManifestBytes by remember(file.path) { mutableStateOf<ByteArray?>(null) }
    var manifestXmlText by remember(file.path) { mutableStateOf("") }

    var activeJob by remember { mutableStateOf<Job?>(null) }
    var workProgress by remember { mutableFloatStateOf(0f) }
    var workStatus by remember { mutableStateOf("") }
    var completedOutFile by remember { mutableStateOf<File?>(null) }

    val isWorking = activeJob?.isActive == true

    BackHandler(enabled = isWorking) {
        backGuard.onBackPress(ctx, onToast = { ops.toast(it) }) {
            activeJob?.cancel()
            activeJob = null
            workStatus = "Dibatalkan oleh pengguna"
        }
    }

    LaunchedEffect(file.path, isSplitBundle) {
        if (!isSplitBundle) {
            loadingInfo = true
            infoError = null
            runCatching { ApkSuiteEngine.inspectApk(ctx, file) }
                .onSuccess {
                    summary = it
                    clonePkgName = "${it.packageName}.clone"
                    cloneAppName = "${it.appName} Clone"
                    cloneVerName = it.versionName
                    cloneVerCode = it.versionCode.toString()
                    val defs = runCatching { ApkPatchEngine.readManifestDefaultsFromApk(ctx, file) }.getOrNull()
                    if (defs != null) cloneDebuggable = defs.debuggable
                }
                .onFailure { infoError = it.message ?: "Gagal menganalisis APK" }
            loadingInfo = false
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Android, contentDescription = "Alat APK", tint = t.accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Studio APK & Signer",
                        color = t.palette.text,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        file.name,
                        color = t.palette.muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(
                onClick = { if (!isWorking) ops.dismissModal() else ops.toast("Tekan Kembali 2x untuk membatalkan proses") },
                modifier = Modifier.testTag("apk_suite_close_btn"),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = t.palette.muted)
            }
        }

        val tabs = if (isSplitBundle) {
            listOf(2 to "Gabung Split APK", 1 to "Kunci Signer")
        } else {
            listOf(0 to "Info & Proteksi", 1 to "Signer & Sertifikat", 3 to "Clone & Manifest")
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tabs) { (idx, label) ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("apk_suite_tab_$idx"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = t.accent.copy(alpha = 0.22f),
                        selectedLabelColor = t.accent,
                    ),
                )
            }
        }

        if (isWorking || workStatus.isNotBlank()) {
            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(workStatus, color = t.palette.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    if (isWorking) {
                        if (workProgress > 0f) {
                            LinearProgressIndicator(
                                progress = { workProgress },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                color = t.accent,
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                color = t.accent,
                            )
                        }
                    }
                    completedOutFile?.let { out ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { ops.viewExternal(out) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("apk_suite_install_out_btn"),
                            ) {
                                Text("Pasang APK", color = t.accent, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    ops.dismissModal()
                                    ops.refresh()
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text("Selesai", color = t.palette.text)
                            }
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                if (loadingInfo) {
                    Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = t.accent)
                    }
                } else if (infoError != null) {
                    Text(infoError ?: "", color = t.error, fontSize = 12.sp)
                } else {
                    val info = summary
                    if (info != null) {
                        LazyColumn(
                            Modifier.fillMaxWidth().heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                                    Row(
                                        Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        info.icon?.let { bmp ->
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = info.appName,
                                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
                                            )
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(info.appName, color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                            SelectionContainer {
                                                Text(info.packageName, color = t.accent, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                            }
                                            Text(
                                                "v${info.versionName} (${info.versionCode}) • SDK ${info.minSdk}→${info.targetSdk}",
                                                color = t.palette.muted,
                                                fontSize = 11.sp,
                                            )
                                        }
                                    }
                                }
                            }
                            item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { ops.dismissModal(); ops.openZip(ops.ui.value.activePane, file) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("apk_suite_open_zip_btn"),
                                    ) {
                                        Icon(Icons.Rounded.FolderZip, null, tint = t.accent, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("Isi Arsip", color = t.palette.text, fontSize = 11.5.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { ops.openDexExplorer(file) },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("apk_suite_open_dex_btn"),
                                    ) {
                                        Text("Jelajah DEX (${info.dexFiles.size})", color = t.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            item {
                                GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Rounded.Security, null, tint = t.accent, modifier = Modifier.size(16.dp))
                                            Text("Deteksi Proteksi & Engine", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                        info.protections.forEach { hit ->
                                            Text("• ${hit.name} (${hit.category})", color = t.palette.text, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                            Text("  Bukti: ${hit.evidence}", color = t.palette.muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                                        }
                                        Text(
                                            "ABI: ${info.abis.ifEmpty { listOf("Universal / Pure Java") }.joinToString(", ")}",
                                            color = t.palette.muted,
                                            fontSize = 11.sp,
                                        )
                                        Text(
                                            "Komponen: ${info.activitiesCount} Activity • ${info.servicesCount} Service • ${info.receiversCount} Receiver",
                                            color = t.palette.muted,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                            }
                            if (info.permissions.isNotEmpty()) {
                                item {
                                    Text("Izin Diminta (${info.permissions.size})", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                items(info.permissions) { perm ->
                                    Text("• $perm", color = t.palette.text, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    summary?.let { info ->
                        item {
                            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            Icons.Rounded.VerifiedUser,
                                            null,
                                            tint = if (info.isVerified) t.accent else t.error,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            if (info.isVerified) "Tanda Tangan Valid (v1=${info.v1Signed}, v2=${info.v2Signed}, v3=${info.v3Signed})"
                                            else "Belum Terverifikasi / Unsigned",
                                            color = if (info.isVerified) t.accent else t.error,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                        )
                                    }
                                    info.certs.forEachIndexed { i, c ->
                                        Text("Sertifikat #${i + 1}: ${c.subject}", color = t.palette.text, fontSize = 10.5.sp)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                "SHA-256: ${c.sha256}",
                                                color = t.palette.muted,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 9.5.sp,
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(onClick = {
                                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("SHA-256", c.sha256))
                                                ops.toast("SHA-256 disalin")
                                            }) {
                                                Icon(Icons.Rounded.ContentCopy, "Salin SHA-256", tint = t.accent, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Text("Berlaku: ${c.validFrom} s/d ${c.validUntil}", color = t.palette.muted, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Gunakan Kunci Uji Bawaan GZ", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                        Text("RSA-2048 lokal otomatis (tanpa perlu keystore eksternal)", color = t.palette.muted, fontSize = 10.5.sp)
                                    }
                                    Switch(checked = useBuiltInKey, onCheckedChange = { useBuiltInKey = it })
                                }

                                if (!useBuiltInKey) {
                                    OutlinedTextField(
                                        value = keystorePath,
                                        onValueChange = { keystorePath = it },
                                        label = { Text("Jalur Keystore (.jks / .p12 / .bks)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    val candidateKeys = remember(file.parent) {
                                        file.parentFile?.listFiles { f ->
                                            f.isFile && f.extension.lowercase() in setOf("jks", "keystore", "p12", "bks")
                                        }?.toList().orEmpty()
                                    }
                                    if (candidateKeys.isNotEmpty()) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(candidateKeys) { kf ->
                                                FilterChip(
                                                    selected = keystorePath == kf.absolutePath,
                                                    onClick = { keystorePath = kf.absolutePath },
                                                    label = { Text(kf.name, fontSize = 11.sp) },
                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                )
                                            }
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = keystorePassword,
                                            onValueChange = { keystorePassword = it },
                                            label = { Text("Sandi Store") },
                                            visualTransformation = PasswordVisualTransformation(),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedTextField(
                                            value = keyPassword,
                                            onValueChange = { keyPassword = it },
                                            label = { Text("Sandi Kunci") },
                                            visualTransformation = PasswordVisualTransformation(),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = keyAlias,
                                            onValueChange = { keyAlias = it },
                                            label = { Text("Alias Kunci") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    ApkSuiteEngine.inspectKeystoreAliases(File(keystorePath.trim()), keystorePassword)
                                                }.onSuccess { aliases ->
                                                    detectedAliases = aliases
                                                    if (aliases.isNotEmpty() && keyAlias.isBlank()) keyAlias = aliases.first()
                                                    ops.toast("Ditemukan ${aliases.size} alias")
                                                }.onFailure {
                                                    ops.toast(it.message ?: "Gagal membaca keystore")
                                                }
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Icon(Icons.Rounded.Key, null, tint = t.accent, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text("Cek Alias", color = t.accent, fontSize = 11.sp)
                                        }
                                    }
                                    if (detectedAliases.isNotEmpty()) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(detectedAliases) { al ->
                                                FilterChip(
                                                    selected = keyAlias == al,
                                                    onClick = { keyAlias = al },
                                                    label = { Text(al, fontSize = 11.sp) },
                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = v1Enabled, onCheckedChange = { v1Enabled = it })
                                        Text("v1", color = t.palette.text, fontSize = 12.sp)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = v2Enabled, onCheckedChange = { v2Enabled = it })
                                        Text("v2", color = t.palette.text, fontSize = 12.sp)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = v3Enabled, onCheckedChange = { v3Enabled = it })
                                        Text("v3", color = t.palette.text, fontSize = 12.sp)
                                    }
                                }

                                if (!isSplitBundle) {
                                    OutlinedTextField(
                                        value = outputApkName,
                                        onValueChange = { outputApkName = it },
                                        label = { Text("Nama APK Output") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    PrimaryButton(
                                        text = if (isWorking) "Menandatangani…" else "Tanda Tangani APK Sekarang",
                                        enabled = !isWorking,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("apk_sign_run_btn"),
                                        onClick = {
                                            val parent = file.parentFile ?: ops.activeDir()
                                            val outFile = File(parent, outputApkName.trim().ifBlank { "${file.nameWithoutExtension}_signed.apk" })
                                            val cfg = SigningKeyConfig(
                                                useBuiltInTestKey = useBuiltInKey,
                                                keystoreFile = keystorePath.trim().takeIf { it.isNotEmpty() }?.let(::File),
                                                keystorePassword = keystorePassword,
                                                keyAlias = keyAlias.trim(),
                                                keyPassword = keyPassword,
                                                v1Enabled = v1Enabled,
                                                v2Enabled = v2Enabled,
                                                v3Enabled = v3Enabled,
                                            )
                                            val job = scope.launch {
                                                val task = TaskQueueManager.registerExternal(TaskKind.COMPRESS, "Sign ${outFile.name}")
                                                workProgress = 0f
                                                completedOutFile = null
                                                try {
                                                    ApkSuiteEngine.signApk(ctx, saf, file, outFile, cfg) { msg ->
                                                        workStatus = msg
                                                        TaskQueueManager.updateExternal(task.id, 1, 2, msg, 0.5f)
                                                    }
                                                    completedOutFile = outFile
                                                    workStatus = "Berhasil ditandatangani: ${outFile.name}"
                                                    TaskQueueManager.finishExternal(task.id)
                                                    ops.toast("APK berhasil ditandatangani")
                                                    ops.refresh()
                                                } catch (_: CancellationException) {
                                                    TaskQueueManager.finishExternal(task.id, cancelled = true)
                                                } catch (e: Exception) {
                                                    TaskQueueManager.finishExternal(task.id, error = e.message)
                                                    workStatus = "Gagal: ${e.message}"
                                                    ops.toast(workStatus)
                                                }
                                            }
                                            activeJob = job
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.MergeType, null, tint = t.accent, modifier = Modifier.size(20.dp))
                                Text("Penggabung Split APK (.apks / .xapk / .apkm)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Text(
                                "Menggabungkan base.apk + seluruh split config (ABI, bahasa, densitas DPI) dan langsung menandatanganinya agar siap dipasang sebagai APK tunggal.",
                                color = t.palette.muted,
                                fontSize = 11.5.sp,
                            )
                        }
                    }
                    OutlinedTextField(
                        value = outputApkName,
                        onValueChange = { outputApkName = it },
                        label = { Text("Nama APK Hasil Gabung") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PrimaryButton(
                        text = if (isWorking) "Menggabungkan…" else "Gabung & Tanda Tangani APK",
                        enabled = !isWorking,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("split_merge_run_btn"),
                        onClick = {
                            val parent = file.parentFile ?: ops.activeDir()
                            val outFile = File(parent, outputApkName.trim().ifBlank { "${file.nameWithoutExtension}_merged.apk" })
                            val cfg = SigningKeyConfig(
                                useBuiltInTestKey = useBuiltInKey,
                                keystoreFile = keystorePath.trim().takeIf { it.isNotEmpty() }?.let(::File),
                                keystorePassword = keystorePassword,
                                keyAlias = keyAlias.trim(),
                                keyPassword = keyPassword,
                                v1Enabled = v1Enabled,
                                v2Enabled = v2Enabled,
                                v3Enabled = v3Enabled,
                            )
                            val job = scope.launch {
                                val task = TaskQueueManager.registerExternal(TaskKind.COMPRESS, "Gabung ${outFile.name}")
                                workProgress = 0f
                                completedOutFile = null
                                try {
                                    ApkSuiteEngine.mergeSplitBundle(ctx, saf, file, outFile, cfg) { prog, msg ->
                                        workProgress = prog
                                        workStatus = msg
                                        TaskQueueManager.updateExternal(task.id, (prog * 100).toInt(), 100, msg, prog)
                                    }
                                    completedOutFile = outFile
                                    TaskQueueManager.finishExternal(task.id)
                                    ops.toast("Split APK berhasil digabung!")
                                    ops.refresh()
                                } catch (_: CancellationException) {
                                    TaskQueueManager.finishExternal(task.id, cancelled = true)
                                } catch (e: Exception) {
                                    TaskQueueManager.finishExternal(task.id, error = e.message)
                                    workStatus = "Gagal menggabungkan: ${e.message}"
                                    ops.toast(workStatus)
                                }
                            }
                            activeJob = job
                        },
                    )
                }
            }

            3 -> {
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 390.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.FileCopy, null, tint = t.accent, modifier = Modifier.size(18.dp))
                                    Text("APK Cloner (Simpan APK Baru + Auto-Sign)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                OutlinedTextField(
                                    value = clonePkgName,
                                    onValueChange = { clonePkgName = it },
                                    label = { Text("Package Name Baru") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("clone_pkg_input"),
                                )
                                OutlinedTextField(
                                    value = cloneAppName,
                                    onValueChange = { cloneAppName = it },
                                    label = { Text("Nama Aplikasi Baru") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("clone_appname_input"),
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = cloneVerName,
                                        onValueChange = { cloneVerName = it },
                                        label = { Text("Version Name") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedTextField(
                                        value = cloneVerCode,
                                        onValueChange = { cloneVerCode = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Version Code") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Aktifkan android:debuggable", color = t.palette.text, fontSize = 12.sp)
                                    Switch(checked = cloneDebuggable, onCheckedChange = { cloneDebuggable = it })
                                }
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Ubah prefix provider authorities", color = t.palette.text, fontSize = 12.sp)
                                    Switch(checked = cloneRewriteProviders, onCheckedChange = { cloneRewriteProviders = it })
                                }
                                OutlinedTextField(
                                    value = cloneOutputName,
                                    onValueChange = { cloneOutputName = it },
                                    label = { Text("Nama APK Output (Auto-Signed)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                PrimaryButton(
                                    text = if (isWorking) "Mengkloning APK…" else "Clone & Buat APK Baru (Auto-Sign)",
                                    enabled = !isWorking && clonePkgName.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("apk_clone_run_btn"),
                                    onClick = {
                                        val parent = file.parentFile ?: ops.activeDir()
                                        val outFile = File(parent, cloneOutputName.trim().ifBlank { "${file.nameWithoutExtension}_cloned.apk" })
                                        val cfg = ApkCloneConfig(
                                            newPackageName = clonePkgName.trim(),
                                            newAppName = cloneAppName.trim(),
                                            newVersionName = cloneVerName.trim(),
                                            newVersionCode = cloneVerCode.toLongOrNull() ?: 1L,
                                            makeDebuggable = cloneDebuggable,
                                            rewriteProviderAuthorities = cloneRewriteProviders,
                                            signingConfig = SigningKeyConfig(
                                                useBuiltInTestKey = useBuiltInKey,
                                                keystoreFile = keystorePath.trim().takeIf { it.isNotEmpty() }?.let(::File),
                                                keystorePassword = keystorePassword,
                                                keyAlias = keyAlias.trim(),
                                                keyPassword = keyPassword,
                                                v1Enabled = v1Enabled,
                                                v2Enabled = v2Enabled,
                                                v3Enabled = v3Enabled,
                                            ),
                                        )
                                        val job = scope.launch {
                                            val task = TaskQueueManager.registerExternal(TaskKind.COMPRESS, "Clone ${outFile.name}")
                                            workProgress = 0f
                                            completedOutFile = null
                                            try {
                                                ApkPatchEngine.cloneApk(ctx, saf, file, cfg, outFile) { p, m ->
                                                    workProgress = p
                                                    workStatus = m
                                                    TaskQueueManager.updateExternal(task.id, (p * 100).toInt(), 100, m, p)
                                                }
                                                completedOutFile = outFile
                                                TaskQueueManager.finishExternal(task.id)
                                                ops.toast("APK berhasil dikloning & ditandatangani")
                                                ops.refresh()
                                            } catch (_: CancellationException) {
                                                TaskQueueManager.finishExternal(task.id, cancelled = true)
                                            } catch (e: Exception) {
                                                TaskQueueManager.finishExternal(task.id, error = e.message)
                                                workStatus = "Gagal clone: ${e.message}"
                                                ops.toast(workStatus)
                                            }
                                        }
                                        activeJob = job
                                    },
                                )
                            }
                        }
                    }

                    item {
                        GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.Code, null, tint = t.accent, modifier = Modifier.size(18.dp))
                                        Text("Editor AndroidManifest.xml (AXML)", color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    OutlinedButton(
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("apk_load_manifest_btn"),
                                        onClick = {
                                            manifestEditorVisible = !manifestEditorVisible
                                            if (manifestEditorVisible && rawManifestBytes == null) {
                                                scope.launch {
                                                    runCatching {
                                                        withContext(Dispatchers.IO) {
                                                            ZipFile(file).use { z ->
                                                                val e = z.getEntry("AndroidManifest.xml")
                                                                    ?: throw IllegalStateException("Manifest tidak ditemukan")
                                                                z.getInputStream(e).use { it.readBytes() }
                                                            }
                                                        }
                                                    }.onSuccess { bytes ->
                                                        rawManifestBytes = bytes
                                                        manifestXmlText = AxmlDecoder.decompile(bytes)
                                                    }.onFailure { ops.toast("Gagal membaca manifest: ${it.message}") }
                                                }
                                            }
                                        },
                                    ) {
                                        Text(if (manifestEditorVisible) "Tutup Editor" else "Buka Manifest", fontSize = 11.5.sp)
                                    }
                                }

                                if (manifestEditorVisible) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 180.dp, max = 260.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(t.palette.surface)
                                            .padding(8.dp),
                                    ) {
                                        BasicTextField(
                                            value = manifestXmlText,
                                            onValueChange = { manifestXmlText = it },
                                            textStyle = TextStyle(
                                                color = t.palette.text,
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Monospace,
                                            ),
                                            cursorBrush = SolidColor(t.accent),
                                            modifier = Modifier.fillMaxWidth().testTag("apk_manifest_xml_field"),
                                        )
                                    }
                                    PrimaryButton(
                                        text = if (isWorking) "Mengompilasi AXML…" else "Kompilasi Manifest & Simpan APK Baru",
                                        enabled = !isWorking && rawManifestBytes != null,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("apk_manifest_save_btn"),
                                        onClick = {
                                            val orig = rawManifestBytes ?: return@PrimaryButton
                                            val parent = file.parentFile ?: ops.activeDir()
                                            val outFile = File(parent, "${file.nameWithoutExtension}_manifest_patched.apk")
                                            val cfg = SigningKeyConfig(
                                                useBuiltInTestKey = useBuiltInKey,
                                                keystoreFile = keystorePath.trim().takeIf { it.isNotEmpty() }?.let(::File),
                                                keystorePassword = keystorePassword,
                                                keyAlias = keyAlias.trim(),
                                                keyPassword = keyPassword,
                                                v1Enabled = v1Enabled,
                                                v2Enabled = v2Enabled,
                                                v3Enabled = v3Enabled,
                                            )
                                            val job = scope.launch {
                                                val task = TaskQueueManager.registerExternal(TaskKind.COMPRESS, "Patch ${outFile.name}")
                                                workProgress = 0f
                                                completedOutFile = null
                                                try {
                                                    val compiledAxml = withContext(Dispatchers.IO) {
                                                        ApkPatchEngine.compileEditedXmlTextToAxml(orig, manifestXmlText)
                                                    }
                                                    ApkPatchEngine.patchApkManifestAndResign(ctx, saf, file, compiledAxml, outFile, cfg) { p, m ->
                                                        workProgress = p
                                                        workStatus = m
                                                        TaskQueueManager.updateExternal(task.id, (p * 100).toInt(), 100, m, p)
                                                    }
                                                    completedOutFile = outFile
                                                    TaskQueueManager.finishExternal(task.id)
                                                    ops.toast("Manifest dikompilasi ke ${outFile.name}")
                                                    ops.refresh()
                                                } catch (_: CancellationException) {
                                                    TaskQueueManager.finishExternal(task.id, cancelled = true)
                                                } catch (e: Exception) {
                                                    TaskQueueManager.finishExternal(task.id, error = e.message)
                                                    workStatus = "Gagal patch manifest: ${e.message}"
                                                    ops.toast(workStatus)
                                                }
                                            }
                                            activeJob = job
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
