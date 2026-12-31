package com.nexfm

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.engine.SafeZip
import com.nexfm.ui.theme.Nx
import com.nexfm.ui.theme.NxThemeStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipInputStream

data class PendingSkinImport(
    val zipFile: File,
    val skinId: String,
    val skinName: String,
    val version: String,
)

/**
 * Penanganan aman untuk file ZIP skin yang masuk dari Intent VIEW / SEND:
 * - Cek keberadaan `skin_manifest.json`
 * - Validasi ID menggunakan `SafeZip.isSafeId`
 * - Ekstrak memakai `SafeZip.extract` (anti Zip Slip & anti zip bomb)
 * - Hormati switch `autoApplySkin`; jika mati tampilkan dialog Terapkan / Buka sebagai Arsip.
 */
object IncomingSkinHandler {
    var pendingPrompt by mutableStateOf<PendingSkinImport?>(null)

    fun extractUri(intent: Intent?): Uri? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            else -> null
        }
    }

    fun intentKey(intent: Intent?): String? {
        val uri = extractUri(intent) ?: return null
        return "${intent?.action}|$uri"
    }

    fun handle(
        context: Context,
        scope: CoroutineScope,
        intent: Intent?,
        store: NxThemeStore,
        ops: Ops,
    ) {
        val uri = extractUri(intent) ?: return
        val appCtx = context.applicationContext
        scope.launch {
            val inspected = withContext(Dispatchers.IO) {
                runCatching {
                    val tempZip = File(appCtx.cacheDir, "incoming_skin_${System.currentTimeMillis()}.zip")
                    appCtx.contentResolver.openInputStream(uri)?.use { inp ->
                        tempZip.outputStream().use { out -> inp.copyTo(out) }
                    } ?: return@runCatching null

                    var manifestJson: String? = null
                    ZipInputStream(tempZip.inputStream().buffered()).use { zis ->
                        var e = zis.nextEntry
                        while (e != null) {
                            val name = e.name.replace('\\', '/')
                            if (!e.isDirectory && (name == "skin_manifest.json" || name.endsWith("/skin_manifest.json"))) {
                                manifestJson = zis.bufferedReader(Charsets.UTF_8).readText()
                                break
                            }
                            e = zis.nextEntry
                        }
                    }
                    tempZip to manifestJson
                }.getOrNull()
            }

            if (inspected == null) {
                Toast.makeText(appCtx, "Tidak dapat membaca file ZIP masuk.", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val (zipFile, manifestRaw) = inspected
            if (manifestRaw.isNullOrBlank()) {
                // ZIP biasa -> buka langsung sebagai folder virtual
                ops.openZip(ops.ui.value.activePane, zipFile)
                Toast.makeText(appCtx, "Dibuka sebagai arsip virtual.", Toast.LENGTH_SHORT).show()
                return@launch
            }

            val obj = runCatching { JSONObject(manifestRaw) }.getOrNull()
            val rawId = obj?.optString("id", "")?.trim().orEmpty()
                .ifEmpty { obj?.optString("name", "")?.trim()?.lowercase()?.replace(Regex("[^a-z0-9_-]"), "_").orEmpty() }
                .ifEmpty { "imported_skin" }
            val safeName = obj?.optString("name", rawId)?.trim().orEmpty().ifEmpty { rawId }
            val version = obj?.optString("version", "1.0")?.trim().orEmpty().ifEmpty { "1.0" }

            if (!SafeZip.isSafeId(rawId)) {
                Toast.makeText(appCtx, "ID skin tidak aman atau tidak valid: $rawId", Toast.LENGTH_LONG).show()
                zipFile.delete()
                return@launch
            }

            val item = PendingSkinImport(zipFile, rawId, safeName, version)
            if (store.autoApplySkin) {
                installWithSafeZip(appCtx, scope, item, store)
            } else {
                pendingPrompt = item
            }
        }
    }

    fun installWithSafeZip(
        context: Context,
        scope: CoroutineScope,
        item: PendingSkinImport,
        store: NxThemeStore,
    ) {
        val appCtx = context.applicationContext
        if (!SafeZip.isSafeId(item.skinId)) {
            Toast.makeText(appCtx, "ID skin tidak valid.", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val destDir = File(File(appCtx.filesDir, "skins"), item.skinId)
                    if (destDir.exists()) destDir.deleteRecursively()
                    item.zipFile.inputStream().use { inp ->
                        SafeZip.extract(inp, destDir)
                    }
                    // Jika skin_manifest.json ada di subfolder tingkat pertama, ratakan ke root skin
                    val rootManifest = File(destDir, "skin_manifest.json")
                    if (!rootManifest.isFile) {
                        val sub = destDir.listFiles()?.firstOrNull {
                            it.isDirectory && File(it, "skin_manifest.json").isFile
                        }
                        if (sub != null) {
                            sub.copyRecursively(destDir, overwrite = true)
                            sub.deleteRecursively()
                        }
                    }
                }
            }
            item.zipFile.delete()
            if (result.isSuccess) {
                store.applySkin(item.skinId)
                store.refreshSkins()
                Toast.makeText(appCtx, "Skin \"${item.skinName}\" v${item.version} diterapkan.", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(
                    appCtx,
                    "Gagal memasang skin: ${result.exceptionOrNull()?.message ?: "ZIP tidak valid"}",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }
}

@Composable
fun IncomingSkinPromptDialog(
    item: PendingSkinImport,
    onApply: () -> Unit,
    onOpenAsArchive: () -> Unit,
    onDismiss: () -> Unit,
) {
    val t = Nx.tokens
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = t.palette.surface,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text("Pasang Skin ZIP?", color = t.palette.text, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Paket skin terdeteksi: ${item.skinName} (v${item.version})",
                    color = t.palette.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "ID: ${item.skinId}. Anda dapat langsung menerapkannya sebagai tema GZ Manager atau membukanya sebagai arsip biasa.",
                    color = t.palette.muted,
                    fontSize = 12.sp,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onApply) {
                Text("Terapkan", color = t.accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onOpenAsArchive) {
                Text("Buka sebagai Arsip", color = t.palette.text)
            }
        },
    )
}
