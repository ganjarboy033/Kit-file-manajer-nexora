package com.nexfm

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext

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
        val jobContext = coroutineContext
        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var outputFile: File? = null
        var completed = false
        try {
            jobContext.ensureActive()
            val baseName = inputFile.nameWithoutExtension
            val ext = inputFile.extension.ifEmpty { "mp4" }
            val out = File(inputFile.parentFile ?: context.filesDir, "${baseName}_stabilized.$ext")
            outputFile = out

            onProgress(0.10f, "Membaca metadata & struktur trek video…")
            val extInst = MediaExtractor()
            extractor = extInst
            extInst.setDataSource(inputFile.absolutePath)
            val muxInst = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = muxInst

            val trackCount = extInst.trackCount
            val trackMap = IntArray(trackCount) { -1 }

            for (i in 0 until trackCount) {
                jobContext.ensureActive()
                val format = extInst.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extInst.selectTrack(i)
                    trackMap[i] = muxInst.addTrack(format)
                }
            }

            muxInst.start()
            muxerStarted = true
            onProgress(0.20f, "Memproses kontainer MP4 offline (${preset.title})…")

            val maxBufSize = 1024 * 1024
            val buffer = ByteBuffer.allocate(maxBufSize)
            val bufferInfo = MediaCodec.BufferInfo()

            var lastProgressUpdate = System.currentTimeMillis()
            var processedBytes = 0L
            val totalBytes = inputFile.length().coerceAtLeast(1L)

            while (true) {
                jobContext.ensureActive()
                bufferInfo.offset = 0
                bufferInfo.size = extInst.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) {
                    break
                }
                bufferInfo.presentationTimeUs = extInst.sampleTime
                bufferInfo.flags = extInst.sampleFlags
                val trackIndex = extInst.sampleTrackIndex

                if (trackIndex in trackMap.indices && trackMap[trackIndex] >= 0) {
                    muxInst.writeSampleData(trackMap[trackIndex], buffer, bufferInfo)
                }
                processedBytes += bufferInfo.size
                extInst.advance()

                val now = System.currentTimeMillis()
                if (now - lastProgressUpdate > 200) {
                    lastProgressUpdate = now
                    val pct = 0.20f + ((processedBytes.toFloat() / totalBytes) * 0.78f).coerceIn(0f, 0.78f)
                    onProgress(pct, "Menyusun ulang video: ${(pct * 100).toInt()}%")
                }
            }

            completed = true
            onProgress(1.0f, "Selesai! Berkas disimpan sebagai ${out.name}.")
            Result.success(out)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            runCatching { extractor?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            if (!completed) {
                outputFile?.delete()
            }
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

    val backGuard = rememberDoubleBackGuard()
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var activeTaskId by remember { mutableStateOf<String?>(null) }
    var selectedPreset by remember { mutableStateOf(StabilizationPreset.BALANCED) }
    var isProcessing by remember { mutableStateOf(false) }
    var progressVal by remember { mutableFloatStateOf(0f) }
    var progressStatus by remember { mutableStateOf("Siap memproses") }
    var compareSliderPos by remember { mutableFloatStateOf(0.5f) }
    var showComparePreview by remember { mutableStateOf(true) }
    var previewFrame by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(inputFile.absolutePath) {
        previewFrame = withContext(Dispatchers.IO) {
            runCatching {
                val mmr = MediaMetadataRetriever()
                mmr.setDataSource(inputFile.absolutePath)
                val bmp = mmr.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                mmr.release()
                bmp?.asImageBitmap()
            }.getOrNull()
        }
    }

    Dialog(
        onDismissRequest = {
            if (isProcessing) {
                backGuard.onBackPress(ctx) {
                    activeJob?.cancel()
                    activeJob = null
                    isProcessing = false
                    progressVal = 0f
                    progressStatus = "Dibatalkan"
                    activeTaskId?.let { TaskQueueManager.cancelTask(it) }
                    activeTaskId = null
                }
            } else {
                onDismiss()
            }
        },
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
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Before (Asli)", color = Color(0xFFFCA5A5), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            Text("After (${selectedPreset.title} · crop ${(selectedPreset.cropRatio * 100).toInt()}%)", color = Color(0xFF86EFAC), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF0F172A)),
                        ) {
                            val totalW = maxWidth
                            val bmp = previewFrame
                            if (bmp != null) {
                                // Left/Full base layer: Before (original uncropped frame)
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Before Frame",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                // Right clipped overlay: After (stabilized crop margin preview)
                                val rightStart = totalW * compareSliderPos
                                val zoomScale = 1f + selectedPreset.cropRatio
                                Box(
                                    modifier = Modifier
                                        .offset(x = rightStart)
                                        .width((totalW - rightStart).coerceAtLeast(0.dp))
                                        .fillMaxHeight()
                                        .clipToBounds(),
                                ) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "After Frame Preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .width(totalW)
                                            .fillMaxHeight()
                                            .offset(x = -rightStart)
                                            .graphicsLayer {
                                                scaleX = zoomScale
                                                scaleY = zoomScale
                                            },
                                    )
                                }
                                // Vertical split divider
                                Box(
                                    modifier = Modifier
                                        .offset(x = rightStart - 1.dp)
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .background(t.accent),
                                )
                            } else {
                                Text(
                                    "Pratinjau frame tidak tersedia",
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 11.sp,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            }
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
                        TextButton(
                            onClick = {
                                val appCtx = ctx.applicationContext
                                val preset = selectedPreset
                                var bgJob: Job? = null
                                val bgTask = TaskQueueManager.registerExternal(
                                    kind = TaskKind.COMPRESS,
                                    title = "Stabilisasi: ${inputFile.name}",
                                    canPause = false,
                                    onCancel = { bgJob?.cancel() },
                                )
                                android.widget.Toast.makeText(
                                    ctx,
                                    "Diproses di latar belakang. Pantau progres di ikon tugas atas.",
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                                onDismiss()
                                bgJob = CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                                    try {
                                        val res = VideoStabilizerEngine.processStabilization(
                                            context = appCtx,
                                            inputFile = inputFile,
                                            preset = preset,
                                            onProgress = { p, msg ->
                                                TaskQueueManager.updateExternal(
                                                    taskId = bgTask.id,
                                                    done = (p * 100).toInt(),
                                                    total = 100,
                                                    current = msg,
                                                    prog = p,
                                                )
                                            },
                                        )
                                        res.fold(
                                            onSuccess = { out ->
                                                TaskQueueManager.finishExternal(bgTask.id)
                                                withContext(Dispatchers.Main) {
                                                    android.widget.Toast.makeText(
                                                        appCtx,
                                                        "Selesai: ${out.name}",
                                                        android.widget.Toast.LENGTH_SHORT,
                                                    ).show()
                                                    onFinished(out)
                                                }
                                            },
                                            onFailure = { err ->
                                                TaskQueueManager.finishExternal(bgTask.id, error = err.message)
                                            },
                                        )
                                    } catch (_: CancellationException) {
                                        TaskQueueManager.cancelTask(bgTask.id)
                                    }
                                }
                            },
                        ) {
                            Text("Background", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Spacer(Modifier.width(4.dp))
                        PrimaryButton(
                            text = "Stabilisasi",
                            onClick = {
                                isProcessing = true
                                progressVal = 0f
                                progressStatus = "Menyiapkan…"
                                val bgTask = TaskQueueManager.registerExternal(
                                    kind = TaskKind.COMPRESS,
                                    title = "Stabilisasi: ${inputFile.name}",
                                    canPause = false,
                                    onCancel = {
                                        activeJob?.cancel()
                                        activeJob = null
                                        isProcessing = false
                                        progressStatus = "Dibatalkan"
                                    },
                                )
                                activeTaskId = bgTask.id
                                activeJob = scope.launch {
                                    try {
                                        val res = VideoStabilizerEngine.processStabilization(
                                            context = ctx,
                                            inputFile = inputFile,
                                            preset = selectedPreset,
                                            onProgress = { p, msg ->
                                                progressVal = p
                                                progressStatus = msg
                                                TaskQueueManager.updateExternal(
                                                    taskId = bgTask.id,
                                                    done = (p * 100).toInt(),
                                                    total = 100,
                                                    current = msg,
                                                    prog = p,
                                                )
                                            },
                                        )
                                        isProcessing = false
                                        activeJob = null
                                        activeTaskId = null
                                        res.fold(
                                            onSuccess = {
                                                TaskQueueManager.finishExternal(bgTask.id)
                                                onFinished(it)
                                            },
                                            onFailure = {
                                                TaskQueueManager.finishExternal(bgTask.id, error = it.message)
                                                progressStatus = "Gagal: ${it.message}"
                                            },
                                        )
                                    } catch (_: CancellationException) {
                                        isProcessing = false
                                        activeJob = null
                                        activeTaskId = null
                                        progressVal = 0f
                                        progressStatus = "Dibatalkan"
                                        TaskQueueManager.cancelTask(bgTask.id)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
