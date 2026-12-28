package az.velum

import android.content.*
import android.media.*
import android.os.*
import android.provider.Settings
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.*

val paperLevel = floatPreferencesKey("paperVolume")
val buzzLevel = intPreferencesKey("vibrationLevel")

data class FeedbackOptions(
    val paper: Float, val ambient: Float, val strength: Int, val room: Int
)

fun feedbackOptions(p: Preferences) = FeedbackOptions(
    if (p[rustle] == false) 0f else (p[paperLevel] ?: .80f).coerceIn(0f, 1f),
    if (p[ambience] == true) (p[volume] ?: .35f).coerceIn(0f, 1f) else 0f,
    if (p[haptic] == false) 0 else (p[buzzLevel] ?: 2).coerceIn(1, 3),
    (p[scene] ?: 0).coerceIn(0, 5)
)

// Created on the main looper. SoundPool decodes the short bundled samples
// asynchronously. One outstanding request is enough during initial loading.
class Audio(private val c: Context) : AutoCloseable {
    private val manager = c.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(attributes).build()
    private val handler = Handler(Looper.getMainLooper())
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener({ if (it < 0) stop() }, handler).build()
    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) = stop()
    }
    private val loaded = mutableSetOf<Int>()
    private val failed = mutableSetOf<Int>()
    private val paper: List<Int>
    // Leave decoding capacity for the first page turn. Load only the chosen ambience.
    private val rooms = listOf(R.raw.room, 0, R.raw.rain, R.raw.cafe, R.raw.leaves, 0)
    private val roomSamples = mutableMapOf<Int, Int>()
    private var options = feedbackOptions(emptyPreferences())
    private var focused = false
    private var effect = 0
    private var background = 0
    private var wanted = 0
    private var sequence = 0
    private var closed = false
    private var pending = false
    private var paused = false
    var error by mutableIntStateOf(0)
        private set
    var played by mutableIntStateOf(0)
        private set

    private val releaseEffect = Runnable {
        effect = 0
        releaseIfIdle()
    }
    private val expire = Runnable {
        if (pending) error = R.string.audio_failed
        pending = false
    }

    init {
        ContextCompat.registerReceiver(c, noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED)
        pool.setOnLoadCompleteListener { _, id, status -> onSample(id, status) }
        fun sample(res: Int) = pool.load(c, res, 1)
        paper = listOf(sample(R.raw.paper), sample(R.raw.paper_two), sample(R.raw.paper_three))
    }

    private fun onSample(id: Int, status: Int) {
        if (closed) return
        if (status == 0) loaded.add(id) else failed.add(id)
        if (id == wanted && !paused) loop()
        if (pending && id in paper) turn()
    }

    fun mediaMuted() = manager.isStreamMute(AudioManager.STREAM_MUSIC) ||
        manager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0

    private fun request(): Boolean {
        if (!focused) focused = manager.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (!focused) error = R.string.focus_denied
        return focused
    }

    private fun releaseIfIdle() {
        if (focused && background == 0 && effect == 0) {
            manager.abandonAudioFocusRequest(focus)
            focused = false
        }
    }

    fun apply(p: Preferences) {
        if (closed) return
        val next = feedbackOptions(p)
        val change = next.room != options.room || next.ambient != options.ambient
        options = next
        if (options.paper == 0f) {
            pending = false
            handler.removeCallbacks(expire)
            if (effect != 0) pool.stop(effect)
            effect = 0
        } else if (effect != 0) pool.setVolume(effect, options.paper, options.paper)
        if (change) paused = false
        val resource = if (options.ambient > 0f) rooms[options.room] else 0
        val sample = if (resource == 0) 0 else roomSamples[resource] ?: pool.load(c, resource, 1).also {
            if (it == 0) error = R.string.audio_failed else roomSamples[resource] = it
        }
        if (sample != wanted) {
            if (background != 0) pool.stop(background)
            wanted = sample
            background = 0
        }
        if (!paused && background == 0) loop()
        if (background != 0) pool.setVolume(background, options.ambient, options.ambient)
        releaseIfIdle()
    }

    private fun loop() {
        if (wanted == 0) return
        if (wanted in failed) { error = R.string.audio_failed; return }
        if (wanted !in loaded || !request()) return
        background = pool.play(wanted, options.ambient, options.ambient, 1, -1, 1f)
        if (background == 0) { error = R.string.audio_failed; releaseIfIdle() }
    }

    fun turn() {
        if (closed || options.paper == 0f) return
        error = 0
        handler.removeCallbacks(expire)
        pending = false
        // The ringtone switch does not describe media volume. Let Android
        // enforce media routing, mute, DND and focus policy.
        if (mediaMuted()) { error = R.string.media_muted; return }
        val id = paper[sequence].takeIf { it in loaded } ?: paper.firstOrNull { it in loaded }
        if (id == null) {
            if (paper.all { it == 0 || it in failed }) error = R.string.audio_failed
            else {
                pending = true
                handler.postDelayed(expire, 1500)
            }
            return
        }
        if (!request()) return
        if (effect != 0) pool.stop(effect)
        handler.removeCallbacks(releaseEffect)
        effect = pool.play(id, options.paper, options.paper, 2, 0, 1f)
        if (effect == 0) { error = R.string.audio_failed; releaseIfIdle(); return }
        sequence = (sequence + 1) % paper.size
        played++
        handler.postDelayed(releaseEffect, 700)
    }

    private fun stop() {
        if (closed) return
        paused = true
        pending = false
        handler.removeCallbacksAndMessages(null)
        if (effect != 0) pool.stop(effect)
        if (background != 0) pool.stop(background)
        effect = 0
        background = 0
        releaseIfIdle()
    }

    override fun close() {
        if (closed) return
        stop()
        closed = true
        pool.setOnLoadCompleteListener(null)
        c.unregisterReceiver(noisy)
        pool.release()
    }
}

@Suppress("DEPRECATION")
class TouchFeedback(private val c: Context) {
    private val motor = if (Build.VERSION.SDK_INT >= 31)
        c.getSystemService(VibratorManager::class.java).defaultVibrator
    else c.getSystemService(Vibrator::class.java)

    fun unavailable(): Int = when {
        !motor.hasVibrator() -> R.string.no_motor
        Settings.System.getInt(c.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 0 ->
            R.string.haptics_off
        else -> 0
    }

    fun pulse(strength: Int): Int {
        if (strength !in 1..3) return 0
        val problem = unavailable()
        if (problem != 0) return problem
        val amplitude = if (motor.hasAmplitudeControl()) intArrayOf(72, 135, 200)[strength-1]
            else VibrationEffect.DEFAULT_AMPLITUDE
        val effect = VibrationEffect.createOneShot(longArrayOf(12, 23, 38)[strength-1], amplitude)
        return try {
            if (Build.VERSION.SDK_INT >= 33) {
                motor.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                motor.vibrate(effect, AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            }
            0
        } catch (_: SecurityException) { R.string.haptics_off }
    }
}
