package com.nexfm

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.theme.Nx
import java.util.Locale

/**
 * Pengontrol Text-to-Speech (TTS) offline terpusat agar pembacaan PDF tetap berjalan
 * di latar belakang dan dapat dikontrol melalui mini-player IslandBar dari mana saja.
 */
object PdfTtsController {
    private const val PREFS = "gz_pdf_tts"
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private var sentences: List<String> = emptyList()
    private var onPageAutoAdvance: ((Int) -> Unit)? = null

    var isActive by mutableStateOf(false); private set
    var isPlaying by mutableStateOf(false); private set
    var docName by mutableStateOf(""); private set
    var currentPage by mutableIntStateOf(0); private set
    var totalPages by mutableIntStateOf(1); private set
    var sentenceIndex by mutableIntStateOf(0); private set
    var totalSentences by mutableIntStateOf(0); private set
    var currentSnippet by mutableStateOf(""); private set
    var speechRate by mutableFloatStateOf(1.0f); private set
    var speechPitch by mutableFloatStateOf(1.0f); private set

    fun ensureInit(ctx: Context) {
        val appCtx = ctx.applicationContext
        val sp = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        speechRate = sp.getFloat("speech_rate", 1.0f)
        speechPitch = sp.getFloat("speech_pitch", 1.0f)
        if (tts != null) return
        var engine: TextToSpeech? = null
        engine = TextToSpeech(appCtx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale("id", "ID")
                engine?.setSpeechRate(speechRate)
                engine?.setPitch(speechPitch)
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            if (isPlaying && sentenceIndex + 1 < sentences.size) {
                                sentenceIndex++
                                speakCurrentSentence()
                            } else if (isPlaying && currentPage + 1 < totalPages) {
                                val cb = onPageAutoAdvance
                                if (cb != null) {
                                    cb(currentPage + 1)
                                } else {
                                    isPlaying = false
                                }
                            } else {
                                isPlaying = false
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post { isPlaying = false }
                    }
                })
                tts = engine
                ready = true
            }
        }
    }

    fun loadPageContent(
        ctx: Context,
        name: String,
        pageIdx: Int,
        pageCount: Int,
        text: String,
        autoPlay: Boolean = false,
        onAdvancePage: ((Int) -> Unit)? = null,
    ) {
        ensureInit(ctx)
        docName = name
        currentPage = pageIdx
        totalPages = pageCount.coerceAtLeast(1)
        onPageAutoAdvance = onAdvancePage
        val split = splitSentences(text).ifEmpty {
            listOf("Halaman ${pageIdx + 1} dari $totalPages. Dokumen $name.")
        }
        sentences = split
        sentenceIndex = 0
        totalSentences = split.size
        currentSnippet = split.first()
        if (autoPlay) {
            isActive = true
            isPlaying = true
            speakCurrentSentence()
        }
    }

    fun togglePlayPause() {
        if (sentences.isEmpty()) return
        if (isPlaying) {
            tts?.stop()
            isPlaying = false
        } else {
            isActive = true
            isPlaying = true
            speakCurrentSentence()
        }
    }

    fun prevSentence() {
        if (sentences.isEmpty()) return
        sentenceIndex = (sentenceIndex - 1).coerceAtLeast(0)
        currentSnippet = sentences[sentenceIndex]
        if (isPlaying) speakCurrentSentence()
    }

    fun nextSentence() {
        if (sentences.isEmpty()) return
        sentenceIndex = (sentenceIndex + 1).coerceAtMost(sentences.lastIndex)
        currentSnippet = sentences[sentenceIndex]
        if (isPlaying) speakCurrentSentence()
    }

    fun stopAndDismiss() {
        tts?.stop()
        isPlaying = false
        isActive = false
        currentSnippet = ""
    }

    fun pauseOnly() {
        tts?.stop()
        isPlaying = false
    }

    fun setRate(ctx: Context, value: Float) {
        speechRate = value.coerceIn(0.5f, 2.0f)
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putFloat("speech_rate", speechRate).apply()
        tts?.setSpeechRate(speechRate)
    }

    fun setPitch(ctx: Context, value: Float) {
        speechPitch = value.coerceIn(0.5f, 2.0f)
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putFloat("speech_pitch", speechPitch).apply()
        tts?.setPitch(speechPitch)
    }

    fun resetVoice(ctx: Context) {
        setRate(ctx, 1.0f)
        setPitch(ctx, 1.0f)
    }

    private fun speakCurrentSentence() {
        if (!ready || tts == null || sentences.isEmpty()) return
        val s = sentences.getOrNull(sentenceIndex) ?: return
        currentSnippet = s
        tts?.setSpeechRate(speechRate)
        tts?.setPitch(speechPitch)
        tts?.speak(s, TextToSpeech.QUEUE_FLUSH, null, "p${currentPage}_s${sentenceIndex}")
    }

    private fun splitSentences(text: String): List<String> {
        val clean = text.replace(Regex("""\s+"""), " ").trim()
        if (clean.isEmpty()) return emptyList()
        return clean.split(Regex("""(?<=[.!?])\s+"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(60)
    }
}

/** Mini-player IslandBar mengambang untuk pembacaan PDF TTS di latar belakang. */
@Composable
fun PdfTtsIslandBar(modifier: Modifier = Modifier) {
    val t = Nx.tokens
    AnimatedVisibility(
        visible = PdfTtsController.isActive,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier,
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(top = 6.dp),
            shape = RoundedCornerShape(22.dp),
            strong = true,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "TTS Aktif",
                    tint = t.accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "${PdfTtsController.docName} · Hal ${PdfTtsController.currentPage + 1}/${PdfTtsController.totalPages}",
                        color = t.palette.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        PdfTtsController.currentSnippet.ifBlank { "Siap membacakan" },
                        color = t.palette.muted,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { PdfTtsController.prevSentence() }) {
                    Icon(Icons.Rounded.SkipPrevious, "Kalimat sebelumnya", tint = t.palette.text, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { PdfTtsController.togglePlayPause() }) {
                    Icon(
                        if (PdfTtsController.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        "Play/Pause TTS",
                        tint = t.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = { PdfTtsController.nextSentence() }) {
                    Icon(Icons.Rounded.SkipNext, "Kalimat berikutnya", tint = t.palette.text, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { PdfTtsController.stopAndDismiss() }) {
                    Icon(Icons.Rounded.Stop, "Hentikan TTS", tint = t.palette.muted, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
