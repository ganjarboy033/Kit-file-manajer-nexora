package com.nexfm.archive

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File

@Composable
private fun ArcDialog(
    s: ArcStyle,
    title: String,
    onClose: () -> Unit,
    buttons: @Composable () -> Unit,
    body: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(s.corner),
            color = s.surface.copy(alpha = s.dialogAlpha),
            border = if (s.fineBorder) BorderStroke(1.dp, s.text.copy(alpha = 0.14f)) else null,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(title, color = s.text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    content = body,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    buttons()
                }
            }
        }
    }
}

@Composable
private fun CheckRow(s: ArcStyle, label: String, value: Boolean, set: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { set(!value) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = value, onCheckedChange = set)
        Spacer(Modifier.width(4.dp))
        Text(label, color = s.text, fontSize = 13.sp)
    }
}

@Composable
private fun <T> DropRow(
    s: ArcStyle,
    label: String,
    value: T,
    options: List<T>,
    show: (T) -> String,
    set: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        TextButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, color = s.muted, fontSize = 13.sp)
                Text("${show(value)} ▾", color = s.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(show(opt)) },
                    onClick = {
                        set(opt)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
fun CreateArchiveDialog(
    s: ArcStyle,
    sources: List<File>,
    initialOutDir: File,
    settings: ArchiveSettings,
    thisPaneDir: File? = null,
    enableExtraDestPicker: Boolean = false,
    onClose: () -> Unit,
    onStart: (CreateOptions) -> Unit,
) {
    val defaultName = remember(sources) {
        if (sources.size == 1) {
            val f = sources.first()
            if (f.isDirectory) f.name else f.nameWithoutExtension.ifEmpty { f.name }
        } else {
            "arsip"
        }
    }
    var name by remember { mutableStateOf(defaultName) }
    var outDir by remember { mutableStateOf(initialOutDir) }
    var showDirPicker by remember { mutableStateOf(false) }
    var showExtraPicker by remember { mutableStateOf(false) }
    var format by remember { mutableStateOf(Format.ZIP) }
    var level by remember { mutableStateOf(Level.NORMAL) }
    var crypto by remember { mutableStateOf(Crypto.AES256) }
    var pass by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var splitPreset by remember { mutableStateOf(0L) }
    var splitMode by remember { mutableStateOf(settings.splitMode) }
    var solid by remember { mutableStateOf(false) }
    var deleteSrc by remember { mutableStateOf(false) }
    var separate by remember { mutableStateOf(false) }
    var testAfter by remember { mutableStateOf(settings.defaultTestAfter) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    if (showDirPicker) {
        ArchiveFolderPickerDialog(
            s = s,
            initialDir = outDir,
            onDismiss = { showDirPicker = false },
            onSelect = { chosen ->
                outDir = chosen
                showDirPicker = false
            },
        )
    }
    if (showExtraPicker) {
        com.nexfm.dest.DestinationPicker(
            thisPane = thisPaneDir ?: outDir,
            otherPane = initialOutDir,
            container = s.surface.copy(alpha = s.dialogAlpha),
            text = s.text,
            accent = s.accent,
            onDismiss = { showExtraPicker = false },
            onPick = { chosen ->
                outDir = chosen
                showExtraPicker = false
            },
        )
    }

    ArcDialog(
        s = s,
        title = "Buat Arsip (${sources.size} item)",
        onClose = onClose,
        buttons = {
            TextButton(
                onClick = onClose,
                modifier = Modifier.testTag("arc_create_cancel"),
            ) { Text("BATAL", color = s.muted) }
            TextButton(
                onClick = {
                    val opts = CreateOptions(
                        sources = sources,
                        outDir = outDir,
                        name = name.trim(),
                        format = format,
                        level = level,
                        crypto = crypto,
                        password = pass.toCharArray(),
                        volumeBytes = splitPreset,
                        splitMode = splitMode,
                        solid = solid,
                        deleteSources = deleteSrc,
                        separate = separate,
                        testAfter = testAfter,
                    )
                    val err = ArchiveCreator.validate(opts)
                    if (err != null) {
                        opts.wipePassword()
                        errorMsg = err
                    } else {
                        onStart(opts)
                    }
                },
                modifier = Modifier.testTag("arc_create_ok"),
            ) { Text("OKE", color = s.accent, fontWeight = FontWeight.Bold) }
        },
    ) {
        Text(
            text = "Tujuan: ${outDir.path}",
            color = s.muted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (enableExtraDestPicker) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (thisPaneDir != null) {
                    TextButton(
                        onClick = { outDir = thisPaneDir },
                        modifier = Modifier.testTag("arc_create_this_pane_btn"),
                    ) {
                        Text("Ke panel ini", color = s.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                TextButton(
                    onClick = { showExtraPicker = true },
                    modifier = Modifier.testTag("arc_create_dest_picker_btn"),
                ) {
                    Text("Pilih tujuan…", color = s.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMsg = null },
                label = { Text("Nama arsip") },
                modifier = Modifier.weight(1f).testTag("arc_name_input"),
                singleLine = true,
            )
            Spacer(Modifier.width(8.dp))
            TextButton(
                onClick = { showDirPicker = true },
                modifier = Modifier.testTag("arc_pick_dir_btn"),
            ) { Text("...", color = s.accent, fontWeight = FontWeight.Bold) }
        }
        DropRow(s, "Format", format, Format.entries, { it.ext }) { format = it; errorMsg = null }
        DropRow(s, "Level", level, Level.entries, { it.label }) { level = it; errorMsg = null }
        if (format == Format.ZIP || format == Format.SEVEN_Z) {
            DropRow(s, "Enkripsi", crypto, Crypto.entries, { it.label }) { crypto = it; errorMsg = null }
            OutlinedTextField(
                value = pass,
                onValueChange = { pass = it },
                label = { Text("Kata sandi (kosong = tanpa enkripsi)") },
                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showPass = !showPass }) {
                        Text(if (showPass) "Tutup" else "Lihat", color = s.accent, fontSize = 12.sp)
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("arc_password_input"),
                singleLine = true,
            )
        }
        val presets = listOf(
            0L to "Tidak ada",
            5L * 1024 * 1024 to "5 MB",
            10L * 1024 * 1024 to "10 MB",
            50L * 1024 * 1024 to "50 MB",
            100L * 1024 * 1024 to "100 MB",
            500L * 1024 * 1024 to "500 MB",
        )
        DropRow(s, "Volume", presets.firstOrNull { it.first == splitPreset } ?: presets.first(), presets, { it.second }) {
            splitPreset = it.first
        }
        if (splitPreset > 0L) {
            DropRow(s, "Mode Split", splitMode, SplitMode.entries, { it.label }) {
                splitMode = it
                errorMsg = null
            }
        }
        if (format == Format.SEVEN_Z) {
            CheckRow(s, "Metode arsip solid 7z", solid) { solid = it }
        }
        CheckRow(s, "Hapus file sumber setelah kompresi", deleteSrc) { deleteSrc = it }
        if (sources.size > 1) {
            CheckRow(s, "Buat arsip terpisah", separate) { separate = it }
        }
        CheckRow(s, "Uji arsip setelah selesai kompresi", testAfter) { testAfter = it }
        errorMsg?.let { Text(it, color = s.error, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
    }
}

/** Dialog konfirmasi 3-opsi saat ada file tunggal melebihi batas volume pada Arsip Mandiri. */
@Composable
fun OversizeConfirmDialog(
    s: ArcStyle,
    oversize: List<File>,
    limitBytes: Long,
    onKeepIndependent: () -> Unit,
    onSwitchToRaw: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = s.surface.copy(alpha = s.dialogAlpha),
        shape = RoundedCornerShape(s.corner),
        icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = s.error) },
        title = { Text("File Melebihi Batas Volume", color = s.text, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${oversize.size} file lebih besar dari ${sizeText(limitBytes)}. Dalam mode Arsip Mandiri, file tersebut akan disimpan utuh di satu volume terpisah.",
                    color = s.muted,
                    fontSize = 13.sp,
                )
                oversize.take(5).forEach { f ->
                    Text("• ${f.name} (${sizeText(f.length())})", color = s.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (oversize.size > 5) {
                    Text("…dan ${oversize.size - 5} file lainnya", color = s.muted, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onCancel) { Text("Batal", color = s.muted) }
                TextButton(onClick = onSwitchToRaw) { Text("Alihkan ke .001", color = s.accent, fontWeight = FontWeight.SemiBold) }
                TextButton(onClick = onKeepIndependent) { Text("Tetap Buat", color = s.text, fontWeight = FontWeight.Bold) }
            }
        },
    )
}

@Composable
fun TestReportDialog(
    s: ArcStyle,
    report: TestReport,
    onCopied: () -> Unit = {},
    onClose: () -> Unit,
) {
    val clip = LocalClipboardManager.current
    ArcDialog(
        s = s,
        title = if (report.ok) "Arsip tidak mengandung kesalahan" else "Ditemukan kesalahan pada arsip",
        onClose = onClose,
        buttons = {
            TextButton(
                onClick = {
                    clip.setText(AnnotatedString(report.text()))
                    onCopied()
                },
                modifier = Modifier.testTag("arc_report_copy"),
            ) {
                Text("SALIN", color = s.accent, fontWeight = FontWeight.SemiBold)
            }
            TextButton(
                onClick = onClose,
                modifier = Modifier.testTag("arc_report_ok"),
            ) {
                Text("OKE", color = s.accent, fontWeight = FontWeight.Bold)
            }
        },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 4.dp),
        ) {
            Icon(
                imageVector = if (report.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = if (report.ok) s.accent else s.error,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = "Tipe: ${report.type.uppercase()} · ${report.files} berkas · ${report.volumes} volume",
                color = s.muted,
                fontSize = 12.sp,
            )
        }
        SelectionContainer {
            Text(
                text = report.text(),
                color = if (report.ok) s.text else s.error,
                fontSize = 12.5.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}

@Composable
fun ArchivePasswordDialog(
    s: ArcStyle,
    archiveName: String,
    errorHint: String? = null,
    onDismiss: () -> Unit,
    onSubmit: (password: CharArray, rememberInSession: Boolean) -> Unit,
) {
    var pass by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var rememberPass by remember { mutableStateOf(true) }

    ArcDialog(
        s = s,
        title = "Password Arsip",
        onClose = onDismiss,
        buttons = {
            TextButton(onClick = onDismiss) { Text("BATAL", color = s.muted) }
            TextButton(
                onClick = { onSubmit(pass.toCharArray(), rememberPass) },
                modifier = Modifier.testTag("arc_unlock_btn"),
            ) { Text("BUKA", color = s.accent, fontWeight = FontWeight.Bold) }
        },
    ) {
        Text("Masukkan password untuk membuka \"$archiveName\".", color = s.muted, fontSize = 12.5.sp)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = pass,
            onValueChange = { pass = it },
            label = { Text("Kata sandi") },
            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { showPass = !showPass }) {
                    Text(if (showPass) "Tutup" else "Lihat", color = s.accent, fontSize = 12.sp)
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        CheckRow(s, "Ingat password selama sesi ini (memori aman)", rememberPass) { rememberPass = it }
        errorHint?.let { Text(it, color = s.error, fontSize = 12.sp) }
    }
}

@Composable
fun ArchiveFolderPickerDialog(
    s: ArcStyle,
    initialDir: File,
    onDismiss: () -> Unit,
    onSelect: (File) -> Unit,
) {
    var current by remember { mutableStateOf(initialDir) }
    val dirs = remember(current) {
        runCatching {
            current.listFiles()
                ?.filter { it.isDirectory && it.canRead() }
                ?.sortedBy { it.name.lowercase() }
                .orEmpty()
        }.getOrDefault(emptyList())
    }

    ArcDialog(
        s = s,
        title = "Pilih Folder Tujuan",
        onClose = onDismiss,
        buttons = {
            TextButton(onClick = onDismiss) { Text("BATAL", color = s.muted) }
            TextButton(onClick = { onSelect(current) }) {
                Text("PILIH INI", color = s.accent, fontWeight = FontWeight.Bold)
            }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(
                onClick = {
                    val p = current.parentFile
                    if (p != null && p.canRead()) current = p
                },
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Naik satu folder", tint = s.accent)
            }
            Text(current.path, color = s.text, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 260.dp)) {
            items(dirs, key = { it.absolutePath }) { d ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { current = d }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = s.accent, modifier = Modifier.size(18.dp))
                    Text(d.name, color = s.text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun ArchivePreviewDialog(
    s: ArcStyle,
    title: String,
    bytes: ByteArray,
    isImage: Boolean,
    onClose: () -> Unit,
) {
    val bmp = remember(bytes, isImage) {
        if (isImage) runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull() else null
    }
    ArcDialog(
        s = s,
        title = title,
        onClose = onClose,
        buttons = {
            TextButton(onClick = onClose) { Text("TUTUP", color = s.accent, fontWeight = FontWeight.Bold) }
        },
    ) {
        if (isImage && bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
            )
        } else {
            val text = remember(bytes) {
                runCatching { String(bytes, Charsets.UTF_8) }.getOrDefault("(Tidak dapat menampilkan isi teks)")
            }
            SelectionContainer {
                Text(text, color = s.text, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

/** Dialog Ekstrak Arsip dengan pemilih folder tujuan, nama folder yang dapat diedit, opsi subfolder, dan password opsional. */
@Composable
fun ExtractArchiveDialog(
    s: ArcStyle,
    archiveFile: File,
    initialOutDir: File,
    defaultIntoSubfolder: Boolean = true,
    thisPaneDir: File? = null,
    enableExtraDestPicker: Boolean = false,
    onDismiss: () -> Unit,
    onStart: (parentDir: File, folderName: String, intoSubfolder: Boolean, password: CharArray) -> Unit,
) {
    val defaultName = remember(archiveFile) {
        val lower = archiveFile.name.lowercase()
        when {
            lower.endsWith(".tar.gz") -> archiveFile.name.dropLast(7)
            lower.endsWith(".tar.bz2") -> archiveFile.name.dropLast(8)
            lower.endsWith(".tar.xz") -> archiveFile.name.dropLast(7)
            lower.endsWith(".tgz") -> archiveFile.name.dropLast(4)
            lower.endsWith(".tbz2") -> archiveFile.name.dropLast(5)
            lower.endsWith(".txz") -> archiveFile.name.dropLast(4)
            lower.endsWith(".001") -> archiveFile.name.dropLast(4).substringBeforeLast('.').ifEmpty { "ekstrak" }
            else -> archiveFile.nameWithoutExtension.ifEmpty { "${archiveFile.name}_extract" }
        }
    }
    var outDir by remember { mutableStateOf(initialOutDir) }
    var folderName by remember { mutableStateOf(defaultName) }
    var intoSubfolder by remember { mutableStateOf(defaultIntoSubfolder) }
    var pass by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var showDirPicker by remember { mutableStateOf(false) }
    var showExtraPicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    if (showDirPicker) {
        ArchiveFolderPickerDialog(
            s = s,
            initialDir = outDir,
            onDismiss = { showDirPicker = false },
            onSelect = { chosen ->
                outDir = chosen
                showDirPicker = false
            },
        )
    }
    if (showExtraPicker) {
        com.nexfm.dest.DestinationPicker(
            thisPane = thisPaneDir ?: outDir,
            otherPane = initialOutDir,
            container = s.surface.copy(alpha = s.dialogAlpha),
            text = s.text,
            accent = s.accent,
            onDismiss = { showExtraPicker = false },
            onPick = { chosen ->
                outDir = chosen
                showExtraPicker = false
            },
        )
    }

    ArcDialog(
        s = s,
        title = "Ekstrak: ${archiveFile.name}",
        onClose = onDismiss,
        buttons = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("arc_extract_cancel"),
            ) { Text("BATAL", color = s.muted) }
            TextButton(
                onClick = {
                    val clean = folderName.trim()
                    if (intoSubfolder && (clean.isEmpty() || clean.contains('/') || clean.contains('\\') || clean == "." || clean == "..")) {
                        errorMsg = "Nama folder tujuan tidak valid"
                    } else if (!outDir.exists() && !outDir.mkdirs()) {
                        errorMsg = "Folder tujuan tidak dapat dibuat"
                    } else {
                        onStart(outDir, clean, intoSubfolder, pass.toCharArray())
                    }
                },
                modifier = Modifier.testTag("arc_extract_ok"),
            ) { Text("EKSTRAK", color = s.accent, fontWeight = FontWeight.Bold) }
        },
    ) {
        Text(
            text = "Folder tujuan: ${outDir.path}",
            color = s.muted,
            fontSize = 11.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (enableExtraDestPicker) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (thisPaneDir != null) {
                    TextButton(
                        onClick = { outDir = thisPaneDir },
                        modifier = Modifier.testTag("arc_extract_this_pane_btn"),
                    ) {
                        Text("Ke panel ini", color = s.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                TextButton(
                    onClick = { showExtraPicker = true },
                    modifier = Modifier.testTag("arc_extract_dest_picker_btn"),
                ) {
                    Text("Pilih tujuan…", color = s.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = if (intoSubfolder) folderName else outDir.name.ifEmpty { outDir.path },
                onValueChange = {
                    if (intoSubfolder) {
                        folderName = it
                        errorMsg = null
                    }
                },
                enabled = intoSubfolder,
                label = { Text(if (intoSubfolder) "Nama folder hasil ekstrak" else "Langsung di folder tujuan") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("arc_extract_name_input"),
            )
            Spacer(Modifier.width(8.dp))
            TextButton(
                onClick = { showDirPicker = true },
                modifier = Modifier.testTag("arc_extract_pick_dir_btn"),
            ) { Text("...", color = s.accent, fontWeight = FontWeight.Bold) }
        }
        CheckRow(s, "Ekstrak ke subfolder baru", intoSubfolder) {
            intoSubfolder = it
            errorMsg = null
        }
        OutlinedTextField(
            value = pass,
            onValueChange = { pass = it },
            label = { Text("Password (opsional, jika terenkripsi)") },
            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { showPass = !showPass }) {
                    Text(if (showPass) "Tutup" else "Lihat", color = s.accent, fontSize = 12.sp)
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("arc_extract_password_input"),
        )
        val previewTarget = if (intoSubfolder && folderName.trim().isNotEmpty()) {
            File(outDir, folderName.trim()).path
        } else {
            outDir.path
        }
        Text(
            text = "Hasil: $previewTarget",
            color = s.accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        errorMsg?.let { Text(it, color = s.error, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
    }
}

