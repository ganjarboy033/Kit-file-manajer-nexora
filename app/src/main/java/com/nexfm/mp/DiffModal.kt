package com.nexfm.mp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.Ops
import com.nexfm.rememberDoubleBackGuard
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun DiffViewerModalContent(
    leftFile: File,
    initialRightFile: File?,
    ops: Ops,
) {
    val t = Nx.tokens
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val backGuard = rememberDoubleBackGuard()

    val candidates = remember(leftFile.path) {
        val paneFiles = ops.ui.value.panes.flatMap { p ->
            p.items.mapNotNull { it.file }.filter { it.isFile && it.absolutePath != leftFile.absolutePath }
        }
        val siblingFiles = leftFile.parentFile?.listFiles { f ->
            f.isFile && f.absolutePath != leftFile.absolutePath
        }?.toList().orEmpty()
        (paneFiles + siblingFiles).distinctBy { it.absolutePath }.take(25)
    }

    var rightPath by remember(leftFile.path) {
        mutableStateOf(initialRightFile?.absolutePath ?: candidates.firstOrNull()?.absolutePath.orEmpty())
    }
    var mode by remember(leftFile.path, rightPath) {
        val rf = rightPath.takeIf { it.isNotBlank() }?.let(::File) ?: leftFile
        mutableStateOf(DiffEngine.suggestMode(leftFile, rf))
    }
    var onlyChanges by remember { mutableStateOf(true) }
    var searchFilter by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<DiffSummaryResult?>(null) }
    var diffJob by remember { mutableStateOf<Job?>(null) }

    BackHandler(enabled = running) {
        backGuard.onBackPress(ctx, onToast = { ops.toast(it) }) {
            diffJob?.cancel()
            running = false
        }
    }

    fun runCompare() {
        val rf = File(rightPath.trim())
        if (!rf.isFile) {
            error = "Pilih berkas kedua yang valid untuk dibandingkan"
            return
        }
        diffJob?.cancel()
        running = true
        error = null
        diffJob = scope.launch {
            try {
                result = DiffEngine.compare(leftFile, rf, mode)
            } catch (_: CancellationException) {
            } catch (e: Exception) {
                error = e.message ?: "Gagal membandingkan file"
            } finally {
                running = false
            }
        }
    }

    LaunchedEffect(leftFile.path, initialRightFile?.path) {
        if (rightPath.isNotBlank() && File(rightPath).isFile) {
            runCompare()
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Compare, "Perbandingan File", tint = t.accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f)) {
                    Text("Perbandingan File (Diff)", color = t.palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    Text("Kiri: ${leftFile.name}", color = t.palette.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = { if (!running) ops.dismissModal() }) {
                Icon(Icons.Rounded.Close, "Tutup", tint = t.palette.muted)
            }
        }

        OutlinedTextField(
            value = rightPath,
            onValueChange = { rightPath = it },
            label = { Text("Berkas Pembanding (Kanan)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("diff_right_path_input"),
        )

        if (candidates.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(candidates.take(10), key = { it.absolutePath }) { cand ->
                    FilterChip(
                        selected = rightPath == cand.absolutePath,
                        onClick = {
                            rightPath = cand.absolutePath
                            mode = DiffEngine.suggestMode(leftFile, cand)
                        },
                        label = { Text(cand.name, fontSize = 11.sp, maxLines = 1) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(DiffMode.entries) { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { mode = m },
                    label = { Text(m.label, fontSize = 11.sp) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("diff_mode_${m.name}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = t.accent.copy(alpha = 0.22f),
                        selectedLabelColor = t.accent,
                    ),
                )
            }
        }

        PrimaryButton(
            text = if (running) "Membandingkan…" else "Bandingkan Sekarang",
            enabled = !running,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("diff_run_btn"),
            onClick = { runCompare() },
        )

        if (running) {
            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = t.accent)
            }
        } else if (error != null) {
            Text(error ?: "", color = t.error, fontSize = 12.sp)
        } else {
            val res = result
            if (res != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "+${res.addedCount} Tambah • -${res.deletedCount} Hapus • ~${res.modifiedCount} Ubah • =${res.equalCount} Sama",
                        color = t.accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = onlyChanges,
                        onClick = { onlyChanges = !onlyChanges },
                        label = { Text(if (onlyChanges) "Berubah Saja" else "Semua", fontSize = 10.5.sp) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
                if (res.note.isNotBlank()) {
                    Text(res.note, color = t.palette.muted, fontSize = 10.5.sp)
                }
                OutlinedTextField(
                    value = searchFilter,
                    onValueChange = { searchFilter = it },
                    placeholder = { Text("Saring hasil perbandingan…", fontSize = 11.5.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val q = searchFilter.trim().lowercase()
                if (res.mode == DiffMode.TEXT) {
                    val lines = remember(res, onlyChanges, q) {
                        res.textLines.filter { line ->
                            (!onlyChanges || line.op != DiffOp.EQUAL) &&
                                (q.isEmpty() || line.text.lowercase().contains(q))
                        }.take(500)
                    }
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        items(lines) { line ->
                            val bg = when (line.op) {
                                DiffOp.ADD -> t.accent.copy(alpha = 0.14f)
                                DiffOp.DELETE -> t.error.copy(alpha = 0.16f)
                                DiffOp.MODIFY -> t.palette.variant.copy(alpha = 0.25f)
                                DiffOp.EQUAL -> t.palette.surface.copy(alpha = 0.20f)
                            }
                            val prefix = when (line.op) {
                                DiffOp.ADD -> "+"
                                DiffOp.DELETE -> "-"
                                DiffOp.MODIFY -> "~"
                                DiffOp.EQUAL -> " "
                            }
                            val fg = when (line.op) {
                                DiffOp.ADD -> t.accent
                                DiffOp.DELETE -> t.error
                                else -> t.palette.text
                            }
                            SelectionContainer {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(bg)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        "${line.leftLineNo ?: "-"}|${line.rightLineNo ?: "-"}",
                                        color = t.palette.muted,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                    )
                                    Text(
                                        "$prefix ${line.text}",
                                        color = fg,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val itemsList = remember(res, onlyChanges, q) {
                        res.structItems.filter { item ->
                            (!onlyChanges || item.op != DiffOp.EQUAL) &&
                                (q.isEmpty() || item.key.lowercase().contains(q))
                        }.take(500)
                    }
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(itemsList, key = { "${it.op}_${it.key}" }) { item ->
                            val badge = when (item.op) {
                                DiffOp.ADD -> "BARU"
                                DiffOp.DELETE -> "HAPUS"
                                DiffOp.MODIFY -> "UBAH"
                                DiffOp.EQUAL -> "SAMA"
                            }
                            val fg = when (item.op) {
                                DiffOp.ADD -> t.accent
                                DiffOp.DELETE -> t.error
                                DiffOp.MODIFY -> t.accent
                                DiffOp.EQUAL -> t.palette.muted
                            }
                            GlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                                Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(item.key, color = t.palette.text, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                        Text(badge, color = fg, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp)
                                    }
                                    Text("Kiri: ${item.leftDetail}  |  Kanan: ${item.rightDetail}", color = t.palette.muted, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
