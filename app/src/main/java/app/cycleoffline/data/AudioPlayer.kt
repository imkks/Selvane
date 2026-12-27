package app.cycleoffline.data

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.annotation.RawRes
import app.cycleoffline.R
import java.io.File

/**
 * Lightweight one-shot audio cues backed by bundled Ogg Vorbis files in `res/raw/`.
 * Every call is guarded so audio focus or codec quirks never crash the UI.
 */
object SoundEffects {
    private var activePlayer: MediaPlayer? = null

    fun playInhale(context: Context) = playRaw(context, R.raw.sfx_inhale, volume = 0.55f)
    fun playExhale(context: Context) = playRaw(context, R.raw.sfx_exhale, volume = 0.55f)
    fun playBreathCue(context: Context) = playRaw(context, R.raw.sfx_breath_beep, volume = 0.45f)
    fun playHabitComplete(context: Context) = playRaw(context, R.raw.sfx_habit_complete, volume = 0.6f)
    fun playSmallSuccess(context: Context) = playRaw(context, R.raw.sfx_small_success, volume = 0.5f)
    fun playHeartbeatSlow(context: Context) = playRaw(context, R.raw.sfx_heartbeat_slow, volume = 0.65f)
    fun playHeartbeatMedium(context: Context) = playRaw(context, R.raw.sfx_heartbeat_medium, volume = 0.65f)
    fun playHeartbeatFast(context: Context) = playRaw(context, R.raw.sfx_heartbeat_fast, volume = 0.65f)

    private fun playRaw(context: Context, @RawRes resId: Int, volume: Float) {
        stop()
        runCatching {
            val mp = MediaPlayer.create(context.applicationContext, resId) ?: return
            mp.setVolume(volume, volume)
            mp.setOnCompletionListener { player ->
                runCatching { player.release() }
                if (activePlayer === player) activePlayer = null
            }
            mp.setOnErrorListener { player, _, _ ->
                runCatching { player.release() }
                if (activePlayer === player) activePlayer = null
                true
            }
            activePlayer = mp
            mp.start()
        }
    }

    fun stop() {
        activePlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        activePlayer = null
    }
}

/** Tempo variants of the bundled heartbeat-like soothing sound. */
enum class HeartbeatVariant(val label: String, @RawRes val resId: Int) {
    SLOW("Slow", R.raw.sfx_heartbeat_slow),
    MEDIUM("Medium", R.raw.sfx_heartbeat_medium),
    FAST("Fast", R.raw.sfx_heartbeat_fast),
}

/**
 * Looping player for the heartbeat-like soothing sound bundled in
 * `res/raw/`. This is a recording that ships with the app — it is not a
 * listen to the baby and makes no health claim. Every call is guarded:
 * a missing or unreadable file reports false instead of crashing, so
 * the UI can show a gentle "not on this phone yet" state.
 */
object HeartbeatPlayer {
    private var player: MediaPlayer? = null
    var currentVariant: HeartbeatVariant? = null
        private set
    var isPlaying: Boolean = false
        private set
    var isPaused: Boolean = false
        private set

    /** True when the bundled file for [variant] can actually be opened. */
    fun isAvailable(context: Context, variant: HeartbeatVariant): Boolean =
        runCatching {
            context.applicationContext.resources
                .openRawResourceFd(variant.resId)?.use { it.length > 0L } ?: false
        }.getOrDefault(false)

    /** Start (or restart) [variant] looping. False when the file is missing/unreadable. */
    fun play(context: Context, variant: HeartbeatVariant): Boolean {
        if (!isAvailable(context, variant)) {
            stop()
            return false
        }
        stop()
        return runCatching {
            val mp = MediaPlayer.create(context.applicationContext, variant.resId)
                ?: return false
            mp.isLooping = true
            mp.setVolume(0.65f, 0.65f)
            mp.setOnErrorListener { p, _, _ ->
                runCatching { p.release() }
                if (player === p) {
                    player = null
                    currentVariant = null
                    isPlaying = false
                    isPaused = false
                }
                true
            }
            player = mp
            currentVariant = variant
            mp.start()
            isPlaying = true
            isPaused = false
            true
        }.getOrElse {
            stop()
            false
        }
    }

    fun pause() {
        player?.let { mp ->
            runCatching { if (mp.isPlaying) mp.pause() }
            isPlaying = false
            isPaused = true
        }
    }

    /** Resume after [pause]. False when there is nothing to resume. */
    fun resume(): Boolean {
        val mp = player ?: return false
        return runCatching {
            mp.start()
            isPlaying = true
            isPaused = false
            true
        }.getOrDefault(false)
    }

    fun stop() {
        player?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        player = null
        currentVariant = null
        isPlaying = false
        isPaused = false
    }
}

/**
 * Looping file player for downloaded Cloudflare R2 `.ogg` ambient soundscapes.
 * Pairs cleanly with [app.cycleoffline.ui.AmbientNoise] (which provides zero-byte
 * built-in offline soundscapes whenever a studio track isn't downloaded).
 */
object FileAmbientPlayer {
    private var player: MediaPlayer? = null

    fun play(file: File, loop: Boolean = true): Boolean {
        stop()
        if (!file.isFile || file.length() <= 0L) return false
        return runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(file.absolutePath)
                isLooping = loop
                prepare()
                setVolume(0.75f, 0.75f)
                start()
            }
            player = mp
            true
        }.getOrElse {
            stop()
            false
        }
    }

    fun stop() {
        player?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        player = null
    }
}
