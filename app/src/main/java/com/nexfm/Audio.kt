package com.nexfm

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.widget.Toast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

data class AudioState(
    val visible: Boolean = false,
    val title: String = "",
    val playing: Boolean = false,
    val loop: Int = 0, // 0 = repeat folder, 1 = repeat one, 2 = stop at end
)

object Audio {
    val EXT = Regex(".*\\.(mp3|m4a|aac|ogg|opus|wav|flac|amr|mid)$")

    private var mp: MediaPlayer? = null
    private val list = mutableListOf<File>()
    private var at = 0
    private var loop = 0
    private var appCtx: Context? = null

    private val _state = MutableStateFlow(AudioState())
    val state: StateFlow<AudioState> = _state.asStateFlow()

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change < 0) pause()
    }

    fun siblings(f: File, regex: Regex): List<File> {
        val parent = f.parentFile
        val files = parent?.listFiles()
            ?.filter { it.name.lowercase().matches(regex) }
            ?.sortedBy { it.name.lowercase() }
            ?.toMutableList() ?: mutableListOf()
        if (!files.contains(f)) files.add(0, f)
        return files
    }

    fun play(ctx: Context, f: File) {
        appCtx = ctx.applicationContext
        list.clear()
        list.addAll(siblings(f, EXT))
        at = list.indexOf(f).coerceAtLeast(0)
        start()
    }

    private fun start() {
        releaseInternal()
        val target = list.getOrNull(at) ?: return
        try {
            val player = MediaPlayer()
            player.setDataSource(target.path)
            player.prepare()
            player.setOnCompletionListener {
                when {
                    loop == 1 -> resume()
                    loop == 0 || at + 1 < list.size -> skip(1)
                    else -> emitState()
                }
            }
            mp = player
            resume()
        } catch (_: Exception) {
            releaseInternal()
            appCtx?.let { Toast.makeText(it, "Tidak bisa memutar", Toast.LENGTH_SHORT).show() }
            emitState()
        }
    }

    fun resume() {
        val player = mp ?: return
        val ctx = appCtx ?: return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val granted = if (Build.VERSION.SDK_INT >= 26) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                .setOnAudioFocusChangeListener(focusListener)
                .build()
            am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if (granted) player.start()
        emitState()
    }

    fun pause() {
        val player = mp
        if (player != null && player.isPlaying) player.pause()
        emitState()
    }

    fun toggle() {
        val player = mp ?: return
        if (player.isPlaying) pause() else resume()
    }

    fun skip(delta: Int) {
        if (list.isEmpty()) return
        at = (at + delta + list.size) % list.size
        start()
    }

    fun cycleLoop() {
        loop = (loop + 1) % 3
        emitState()
    }

    fun stop() {
        releaseInternal()
        emitState()
    }

    private fun releaseInternal() {
        mp?.runCatching { release() }
        mp = null
    }

    private fun emitState() {
        val player = mp
        val track = list.getOrNull(at)
        _state.value = AudioState(
            visible = player != null && track != null,
            title = track?.name ?: "",
            playing = player?.isPlaying == true,
            loop = loop,
        )
    }
}
