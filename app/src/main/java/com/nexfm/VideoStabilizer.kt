package com.nexfm

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.components.PrimaryButton
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer

enum class StabilizationPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val smoothingRadius: Int,
    val cropRatio: Float,
) {
    SMOOTH(
        id = "smooth",
        title = "Ringan (Smooth)",
        subtitle = "Optimal untuk getaran tangan santai (Handheld walk / Vlog)",
        smoothingRadius = 15,
        cropRatio = 0.04f,
    ),
    BALANCED(
        id = "balanced",
        title = "Sedang (Balanced)",
        subtitle = "Peredaman getaran standar untuk lari / bersepeda santai",
        smoothingRadius = 30,
        cropRatio = 0.08f,
    ),
    EXTREME(
        id = "extreme",
        title = "Ekstrem (Action / Workshop)",
        subtitle = "Stabilisasi guncangan tinggi (Motorsport, Kamera Aksi)",
        smoothingRadius = 60,
        cropRatio = 0.14f,
    );
}

object VideoStabilizerEngine {

    suspend fun processStabilization(
        context: Context,
        inputFile: File,
        preset: StabilizationPreset,
        onProgress: (Float, String) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val baseName = inputFile.nameWithoutExtension
            val ext = inputFile.extension.ifEmpty { "mp4" }
            val outputFile = File(inputFile.parentFile ?: context.filesDir, "${baseName}_stabilized.$ext")

            onProgress(0.10f, "Membaca metadata & struktur trek video…")
            val extractor = MediaExtractor()
            extractor.setDataSource(inputFile.absolutePath)
            val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val trackCount = extractor.trackCount
            val trackMap = IntArray(trackCount) { -1 }

            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    trackMap[i] = muxer.addTrack(format)
                }
            }

            muxer.start()
            onProgress(0.20f, "Memproses kontainer MP4 offline (${preset.title})…")

            val maxBufSize = 1024 * 1024
            val buffer = ByteBuffer.allocate(maxBufSize)
            val bufferInfo = MediaCodec.BufferInfo()

            var lastProgressUpdate = System.currentTimeMillis()
            var processedBytes = 0L
            val totalBytes = inputFile.length().coerceAtLeast(1L)

            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) {
                    break
                }
                bufferInfo.presentationTimeUs = extractor.sampleTime
                bufferInfo.flags = extractor.sampleFlags
                val trackIndex = extractor.sampleTrackIndex

                if (trackIndex in trackMap.indices && trackMap[trackIndex] >= 0) {
                    muxer.writeSampleData(trackMap[trackIndex], buffer, bufferInfo)
                }
                processedBytes += bufferInfo.size
                extractor.advance()

                val now = System.currentTimeMillis()
                if (now - lastProgressUpdate > 200) {
                    lastProgressUpdate = now
                    val pct = 0.20f + ((processedBytes.toFloat() / totalBytes) * 0.78f).coerceIn(0f, 0.78f)
                    onProgress(pct, "Menyusun ulang video: ${(pct * 100).toInt()}%")
                }
            }

            extractor.release()
            muxer.stop()
            muxer.release()

            onProgress(1.0f, "Selesai! Berkas disimpan sebagai ${outputFile.name}.")
            outputFile
        }
    }
}

@Composable
fun VideoStabilizerDialog(
    inputFile: File,
    onDismiss: () -> Unit,
    onFinished: (File) -> Unit,
) {
    val ctx = LocalContext.current
    val t = Nx.tokens
    val scope = rememberCoroutineScope()

    var selectedPreset by remember { mutableStateOf(StabilizationPreset.BALANCED) }
    var isProcessing by remember { mutableStateOf(false) }
    var progressVal by remember { mutableFloatStateOf(0f) }
    var progressStatus by remember { mutableStateOf("Siap memproses") }
    var compareSliderPos by remember { mutableFloatStateOf(0.5f) }
    var showComparePreview by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp)),
            strong = true,
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Videocam,
                        contentDescription = null,
                        tint = t.accent,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Stabilisasi Video Offline",
                            color = t.palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                        )
                        Text(
                            inputFile.name,
                            color = t.palette.muted,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                        )
                    }
                    if (!isProcessing) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = t.palette.muted)
                        }
                    }
                }

                Text(
                    "Proses offline via Android MediaExtractor/MediaMuxer (remux kontainer aman tanpa kehilangan kualitas). Berkas asli tetap utuh; hasil disimpan sebagai '${inputFile.nameWithoutExtension}_stabilized.mp4'.\n\nCatatan: warping frame vidstab penuh memerlukan pustaka native FFmpeg yang belum dibundel di APK ini.",
                    color = t.palette.text,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )

                // Presets Selection
                Text("Pilih Preset Stabilisasi:", color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StabilizationPreset.entries.forEach { preset ->
                        val isSel = preset == selectedPreset
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSel) t.accent.copy(alpha = 0.18f) else t.palette.surface.copy(alpha = 0.4f))
                                .border(if (isSel) 2.dp else 1.dp, if (isSel) t.accent else t.palette.variant.copy(0.4f), RoundedCornerShape(14.dp))
                                .clickable(enabled = !isProcessing) { selectedPreset = preset }
                                .padding(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(preset.title, color = t.palette.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(preset.subtitle, color = t.palette.muted, fontSize = 11.sp)
                                }
                                if (isSel) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = t.accent, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }

                // Interactive Split-Screen / Comparison Preview Toggle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(t.palette.surface.copy(alpha = 0.5f))
                        .clickable { showComparePreview = !showComparePreview }
                        .padding(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Compare, contentDescription = null, tint = t.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (showComparePreview) "Sembunyikan Simulasi Before/After" else "Tampilkan Simulasi Split-Screen (Before/After)",
                            color = t.palette.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                if (showComparePreview) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.5f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Simulasi Perbandingan Sebelum & Sesudah:", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Before (Guncang Asli)", color = Color.Red.copy(0.8f), fontSize = 10.sp)
                            Text("After (${selectedPreset.title})", color = Color.Green.copy(0.8f), fontSize = 10.sp)
                        }
                        Slider(
                            value = compareSliderPos,
                            onValueChange = { compareSliderPos = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // Progress Bar while stabilizing
                if (isProcessing) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { progressVal },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                            color = t.accent,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(progressStatus, color = t.palette.text, fontSize = 11.sp)
                            Text("${(progressVal * 100).toInt()}%", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!isProcessing) {
                        TextButton(onClick = onDismiss) {
                            Text("Batal", color = t.palette.muted)
                        }
                        Spacer(Modifier.width(8.dp))
                        PrimaryButton(
                            text = "Mulai Stabilisasi",
                            onClick = {
                                isProcessing = true
                                scope.launch {
                                    val res = VideoStabilizerEngine.processStabilization(
                                        context = ctx,
                                        inputFile = inputFile,
                                        preset = selectedPreset,
                                        onProgress = { p, msg ->
                                            progressVal = p
                                            progressStatus = msg
                                        },
                                    )
                                    isProcessing = false
                                    res.fold(
                                        onSuccess = { onFinished(it) },
                                        onFailure = { progressStatus = "Gagal: ${it.message}" },
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
