package com.nexfm.archive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import java.io.File

@Composable
private fun ArcDialog(
    s: ArcStyle,
    title: String,
    onClose: () -> Unit,
    buttons: @Composable () -> Unit,
    body: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = s.surface.copy(alpha = s.dialogAlpha),
        shape = RoundedCornerShape(s.corner),
        title = { Text(title, color = s.text) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), content = body) },
        confirmButton = { Row { buttons() } }
    )
}

@Composable
private fun CheckRow(s: ArcStyle, label: String, value: Boolean, set: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { set(!value) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = value, onCheckedChange = set)
        Spacer(Modifier.width(6.dp))
        Text(label, color = s.text)
    }
}

@Composable
private fun <T> DropRow(
    s: ArcStyle,
    label: String,
    value: T,
    options: List<T>,
    show: (T) -> String,
    set: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) {
            Text("$label: ${show(value)} ▾", color = s.text)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach {
                DropdownMenuItem(text = { Text(show(it)) }, onClick = { set(it); expanded = false })
            }
        }
    }
}

@Composable
fun CreateArchiveDialog(
    s: ArcStyle,
    sources: List<File>,
    outDir: File,
    onPickDir: () -> Unit,
    settings: ArchiveSettings,
    onClose: () -> Unit,
    onStart: (CreateOptions) -> Unit
) {
    var name by remember { mutableStateOf(sources.firstOrNull()?.nameWithoutExtension ?: "arsip") }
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
    var testAfter by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ArcDialog(
        s = s,
        title = "Buat Arsip",
        onClose = onClose,
        buttons = {
            TextButton(onClick = onClose) { Text("BATAL", color = s.muted) }
            TextButton(onClick = {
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
                    testAfter = testAfter
                )
                val err = ArchiveCreator.validate(opts)
                if (err != null) errorMsg = err else onStart(opts)
            }) { Text("OKE", color = s.accent) }
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorMsg = null },
                label = { Text("Nama arsip") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onPickDir) { Text("...", color = s.accent) }
        }
        DropRow(s, "Format", format, Format.values().toList(), { it.ext }) { format = it }
        DropRow(s, "Level", level, Level.values().toList(), { it.label }) { level = it }
        if (format == Format.ZIP || format == Format.SEVEN_Z) {
            DropRow(s, "Enkripsi", crypto, Crypto.values().toList(), { it.label }) { crypto = it }
            OutlinedTextField(
                value = pass,
                onValueChange = { pass = it },
                label = { Text("Kata sandi (kosong = tanpa enkripsi)") },
                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showPass = !showPass }) {
                        Text(if (showPass) "Tutup" else "Lihat", color = s.accent)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        val presets = listOf(0L to "Tidak ada", 5L * 1024 * 1024 to "5MB", 10L * 1024 * 1024 to "10MB", 50L * 1024 * 1024 to "50MB", 100L * 1024 * 1024 to "100MB")
        DropRow(s, "Volume", presets.firstOrNull { it.first == splitPreset } ?: presets.first(), presets, { it.second }) { splitPreset = it.first }
        if (splitPreset > 0L) {
            DropRow(s, "Mode Split", splitMode, SplitMode.values().toList(), { it.label }) { splitMode = it }
        }
        if (format == Format.SEVEN_Z) {
            CheckRow(s, "Metode arsip solid 7z", solid) { solid = it }
        }
        CheckRow(s, "Hapus file sumber setelah kompresi", deleteSrc) { deleteSrc = it }
        CheckRow(s, "Buat arsip terpisah", separate) { separate = it }
        CheckRow(s, "Uji arsip setelah selesai kompresi", testAfter) { testAfter = it }
        errorMsg?.let { Text(it, color = s.error) }
    }
}

@Composable
fun TestReportDialog(s: ArcStyle, report: TestReport, onClose: () -> Unit) {
    val clip = LocalClipboardManager.current
    ArcDialog(
        s = s,
        title = if (report.ok) "Arsip tidak mengandung kesalahan" else "Ditemukan kesalahan pada arsip",
        onClose = onClose,
        buttons = {
            TextButton(onClick = { clip.setText(AnnotatedString(report.text())) }) {
                Text("SALIN", color = s.accent)
            }
            TextButton(onClick = onClose) { Text("OKE", color = s.accent) }
        }
    ) {
        Text(report.text(), color = if (report.ok) s.text else s.error)
    }
}
