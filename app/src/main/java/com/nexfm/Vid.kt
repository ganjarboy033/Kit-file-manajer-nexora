package com.nexfm

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.text.format.DateUtils
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View as AndroidViewObj
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowRightAlt
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nexfm.ui.components.GlassSurface
import com.nexfm.ui.theme.NexoraTheme
import com.nexfm.ui.theme.Nx
import kotlinx.coroutines.delay
import java.io.File

class Vid : ComponentActivity() {
    companion object {
        const val EXT = ".*\\.(mp4|mkv|webm|3gp|avi|mov|ts|m4v)"
    }

    private var vv: VideoView? = null
    private var mp: MediaPlayer? = null
    private lateinit var am: AudioManager
    private lateinit var list: List<File>
    private lateinit var prefs: android.content.SharedPreferences

    private var at by mutableIntStateOf(0)
    private var loop by mutableIntStateOf(0)
    private var pos = 0
    private var speed by mutableFloatStateOf(1f)
    private var locked by mutableStateOf(false)
    private var showBar by mutableStateOf(true)
    private var fill by mutableStateOf(false)
    private var curMs by mutableIntStateOf(0)
    private var durMs by mutableIntStateOf(0)
    private var playing by mutableStateOf(false)

    private val focus = AudioManager.OnAudioFocusChangeListener { if (it < 0) pauseVideo() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Audio.pause()
        am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        prefs = getSharedPreferences("video", 0)
        val f = File(intent.getStringExtra("path") ?: run { finish(); return })
        list = Audio.siblings(f, Regex(EXT))
        at = list.indexOf(f).coerceAtLeast(0)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val store = App.theme(this)
        setContent {
            NexoraTheme(store) {
                val tk = Nx.tokens

                LaunchedEffect(Unit) {
                    while (true) {
                        vv?.let {
                            durMs = maxOf(0, it.duration)
                            curMs = maxOf(0, it.currentPosition)
                            playing = it.isPlaying
                        }
                        delay(400)
                    }
                }

                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                val video = VideoView(ctx)
                                vv = video
                                if (Build.VERSION.SDK_INT >= 26) video.setAudioFocusRequest(AudioManager.AUDIOFOCUS_NONE)
                                addView(video, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
                                val touch = AndroidViewObj(ctx)
                                addView(touch, FrameLayout.LayoutParams(-1, -1))
                                setupGestures(touch)
                                video.setOnPreparedListener { m ->
                                    mp = m
                                    applyScale()
                                    resumeVideo()
                                }
                                video.setOnCompletionListener {
                                    prefs.edit().remove(list[at].path).apply()
                                    if (loop == 1) resumeVideo()
                                    else if (loop == 0 || at + 1 < list.size) {
                                        pos = 0
                                        loadVideo((at + 1) % list.size)
                                    }
                                }
                                loadVideo(at)
                            }
                        },
                    )

                    if (!locked && showBar) {
                        GlassSurface(
                            Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            shape = CircleShape,
                            strong = true,
                        ) {
                            Row(Modifier.fillMaxWidth().padding(end = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { finish() }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", tint = tk.palette.text)
                                }
                                Text(
                                    list.getOrNull(at)?.name ?: "",
                                    color = tk.palette.text,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    GlassSurface(
                        Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(end = 12.dp, top = 8.dp),
                        shape = CircleShape,
                        strong = true,
                    ) {
                        IconButton(onClick = { locked = !locked }) {
                            Icon(
                                if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = if (locked) "Buka kunci" else "Kunci layar",
                                tint = if (locked) tk.accent else tk.palette.text,
                            )
                        }
                    }

                    if (!locked && showBar) {
                        GlassSurface(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .fillMaxWidth()
                                .padding(12.dp),
                            strong = true,
                        ) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(
                                    "${fmtTime(curMs)} / ${fmtTime(durMs)}",
                                    color = tk.palette.muted,
                                    fontSize = 11.sp,
                                )
                                Slider(
                                    value = if (durMs > 0) curMs.toFloat() / durMs.toFloat() else 0f,
                                    onValueChange = { frac ->
                                        if (durMs > 0) {
                                            val target = (frac * durMs).toInt()
                                            vv?.seekTo(target)
                                            curMs = target
                                        }
                                    },
                                )
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(onClick = { openIdx(at - 1) }) {
                                        Icon(Icons.Rounded.SkipPrevious, "Sebelumnya", tint = tk.palette.text)
                                    }
                                    IconButton(onClick = { if (playing) pauseVideo() else resumeVideo() }) {
                                        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Putar/Jeda", tint = tk.accent, modifier = Modifier.size(28.dp))
                                    }
                                    IconButton(onClick = { openIdx(at + 1) }) {
                                        Icon(Icons.Rounded.SkipNext, "Berikutnya", tint = tk.palette.text)
                                    }
                                    TextButton(onClick = {
                                        val s = floatArrayOf(1f, 1.25f, 1.5f, 2f, 0.5f)
                                        val i = s.indexOfFirst { it == speed }.coerceAtLeast(0)
                                        speed = s[(i + 1) % s.size]
                                        applySpeed()
                                    }) {
                                        Text("${speed}x", color = tk.palette.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    IconButton(onClick = { loop = (loop + 1) % 3 }) {
                                        val ic = when (loop) {
                                            1 -> Icons.Rounded.RepeatOne
                                            2 -> Icons.AutoMirrored.Rounded.ArrowRightAlt
                                            else -> Icons.Rounded.Repeat
                                        }
                                        Icon(ic, "Mode ulang", tint = tk.palette.text)
                                    }
                                    IconButton(onClick = { fill = !fill; applyScale() }) {
                                        Icon(Icons.Rounded.Fullscreen, "Isi layar", tint = if (fill) tk.accent else tk.palette.text)
                                    }
                                    IconButton(onClick = {
                                        requestedOrientation = if (resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT)
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                        else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                    }) {
                                        Icon(Icons.Rounded.ScreenRotation, "Putar layar", tint = tk.palette.text)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun setupGestures(t: AndroidViewObj) {
        val g = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            var sum = 0f
            override fun onDown(e: MotionEvent): Boolean { sum = 0f; return true }
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (!locked) showBar = !showBar
                return true
            }
            override fun onDoubleTap(e: MotionEvent): Boolean {
                val video = vv ?: return true
                if (!locked) video.seekTo(video.currentPosition + if (e.x < t.width / 2f) -10000 else 10000)
                return true
            }
            override fun onScroll(a: MotionEvent?, e: MotionEvent, dx: Float, dy: Float): Boolean {
                val video = vv ?: return true
                if (locked || a == null) return true
                if (kotlin.math.abs(dx) > kotlin.math.abs(dy)) {
                    video.seekTo(maxOf(0, video.currentPosition - (dx * 100).toInt()))
                } else if (a.x < t.width / 2f) {
                    val p = window.attributes
                    p.screenBrightness = ((if (p.screenBrightness < 0f) 0.5f else p.screenBrightness) + dy / t.height).coerceIn(0.01f, 1f)
                    window.attributes = p
                } else {
                    sum += dy
                    if (kotlin.math.abs(sum) > 40f) {
                        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (sum > 0f) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                        sum = 0f
                    }
                }
                return true
            }
        })
        t.setOnTouchListener { _, ev -> g.onTouchEvent(ev) }
    }

    private fun fmtTime(ms: Int): String = DateUtils.formatElapsedTime(maxOf(0, ms) / 1000L)

    private fun openIdx(i: Int) {
        savePos()
        loadVideo((i + list.size) % list.size)
    }

    private fun loadVideo(i: Int) {
        at = i
        mp = null
        pos = prefs.getInt(list[at].path, 0)
        vv?.setVideoPath(list[at].path)
        vv?.seekTo(pos)
    }

    private fun savePos() {
        val video = vv ?: return
        if (mp != null) prefs.edit().putInt(list[at].path, video.currentPosition).apply()
    }

    private fun resumeVideo() {
        val granted = if (Build.VERSION.SDK_INT >= 26) {
            am.requestAudioFocus(
                AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
                    .setOnAudioFocusChangeListener(focus)
                    .build(),
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if (granted) {
            vv?.start()
            applySpeed()
        }
    }

    private fun pauseVideo() {
        vv?.let { if (it.isPlaying) it.pause() }
    }

    private fun applySpeed() {
        val m = mp ?: return
        if (vv?.isPlaying == true) {
            runCatching { m.playbackParams = m.playbackParams.setSpeed(speed) }
        }
    }

    private fun applyScale() {
        val video = vv ?: return
        video.post {
            val p = video.parent as? AndroidViewObj ?: return@post
            val s = if (fill && video.width > 0 && video.height > 0) {
                maxOf(p.width.toFloat() / video.width, p.height.toFloat() / video.height)
            } else 1f
            video.scaleX = s
            video.scaleY = s
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        vv?.postDelayed({ applyScale() }, 300)
    }

    override fun onPause() {
        super.onPause()
        savePos()
        vv?.let {
            pos = it.currentPosition
            pauseVideo()
            it.seekTo(pos)
        }
    }
}
