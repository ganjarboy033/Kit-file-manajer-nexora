package com.nexoracloud.app.ui.command

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexoracloud.app.ui.components.GlassSurface
import com.nexoracloud.app.ui.theme.Nx
import com.nexoracloud.app.ui.theme.NxThemeStore

/**
 * Kolom perintah slash. [onPickPhoto] dipanggil saat perintah meminta foto latar (/bg photo) dan belum ada foto:
 *   val pick = rememberBackgroundPhotoPicker(store)
 *   NxCommandBar(store, onPickPhoto = pick)
 */
@Composable
fun NxCommandBar(store: NxThemeStore, modifier: Modifier = Modifier, onPickPhoto: () -> Unit = {}) {
    var text by remember { mutableStateOf("") }
    var log by remember { mutableStateOf("") }
    val t = Nx.tokens

    fun submit() {
        val cmd = text.trim()
        if (cmd.isEmpty()) return
        val res = store.run(if (cmd.startsWith("/")) cmd else "/$cmd")
        val out = mutableListOf<String>()
        res.errors.forEach { out += "\u2717 $it" }
        res.lines.forEach { out += if ('\n' in it) it else "\u2713 $it" }
        res.effects.forEach { ef ->
            when (ef) {
                is NxAction.Ui -> if (ef.name == "pickPhoto" && (!ef.onlyIfMissing || store.bgImagePath == null)) onPickPhoto()
                is NxAction.Export -> out += exportText(store, ef.format)
                is NxAction.Install -> out += "Rencana instal target ${ef.target}: lihat registry/manifest.json"
                else -> Unit
            }
        }
        log = out.joinToString("\n").ifEmpty { "(tidak ada perubahan)" }
        text = ""
    }

    GlassSurface(modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = text, onValueChange = { text = it }, modifier = Modifier.weight(1f), singleLine = true,
                    placeholder = { Text("/theme kosmik  /tab material you  /mori") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                )
                IconButton(onClick = { submit() }) { Icon(Icons.Rounded.Send, contentDescription = "Jalankan perintah", tint = t.accent) }
            }
            if (log.isNotEmpty()) {
                Text(
                    log, color = t.palette.muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState()),
                )
            }
        }
    }
}

private fun exportText(s: NxThemeStore, format: String): String = when (format) {
    "kotlin", "kt", "native" -> listOf(
        "store.run(\"/theme ${s.themeId.slug} /surface ${s.surface.slug} /tab ${s.tab.slug} /corner ${s.corner.slug} /bg ${s.bg.slug} /loader ${s.loader.slug}\")",
    ).joinToString("\n")
    "css", "html" -> s.webAttributes()
    else -> "theme=${s.themeId.slug} surface=${s.surface.slug} tab=${s.tab.slug} corner=${s.corner.slug} bg=${s.bg.slug} loader=${s.loader.slug} alpha=${s.cardAlpha}"
}
