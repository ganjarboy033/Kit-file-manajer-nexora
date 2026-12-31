package com.nexfm.dest

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DestinationPicker(
    thisPane: File,
    otherPane: File,
    container: Color,
    text: Color,
    accent: Color,
    onDismiss: () -> Unit,
    onPick: (File) -> Unit,
) {
    val context = LocalContext.current
    var current by remember { mutableStateOf(thisPane) }
    val roots = remember { StorageRoots.list(context) } // buka ulang dialog setelah colok OTG
    val folders by produceState<List<File>?>(emptyList(), current) {
        value = withContext(Dispatchers.IO) {
            current.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name.lowercase() }
        }
    }
    val atRoot = roots.any { it.dir?.absolutePath == current.absolutePath }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = container,
        title = { Text("Pilih Folder Tujuan", color = text) },
        text = {
            Column {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    TextButton(onClick = { current = thisPane }) { Text("Panel ini", color = accent) }
                    TextButton(onClick = { current = otherPane }) { Text("Panel sebelah", color = accent) }
                    roots.forEach { r ->
                        TextButton(enabled = r.dir != null, onClick = { r.dir?.let { current = it } }) {
                            Column {
                                Text(r.label, color = if (r.dir != null) accent else text.copy(alpha = 0.4f))
                                Text(r.note, color = text.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                Text(current.absolutePath, color = text)
                if (!atRoot) TextButton(onClick = { current.parentFile?.let { current = it } }) {
                    Text("← Naik", color = accent)
                }
                if (folders == null) Text("Folder ini tidak bisa dibaca. Cek izin akses semua file.", color = text)
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(folders.orEmpty(), key = { it.absolutePath }) { f ->
                        Text(
                            f.name,
                            color = text,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { current = f }
                                .padding(12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = folders != null, onClick = { onPick(current) }) { Text("PILIH INI", color = accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("BATAL", color = text) } },
    )
}
