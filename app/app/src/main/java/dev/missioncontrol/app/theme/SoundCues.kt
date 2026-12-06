package dev.missioncontrol.app.theme

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import dev.missioncontrol.app.R

enum class Cue { SPAWN, CLOSE }

/** At most one cue of each kind per [minGapMs], so a wave of windows opening together makes one sound. */
class CueThrottle(private val minGapMs: Long) {
    private val lastPlayed = mutableMapOf<Cue, Long>()

    fun shouldPlay(cue: Cue, nowMs: Long): Boolean {
        val last = lastPlayed[cue]
        if (last != null && nowMs - last < minGapMs) return false
        lastPlayed[cue] = nowMs
        return true
    }
}

/**
 * Quiet spawn and close cues (self-made, see tools/sound/make_cues.py). Short, non-spatial effects go through
 * SoundPool, which PICO recommends over per-play players for frequent short sounds.
 */
object SoundCues {
    private const val VOLUME = 0.35f
    private const val MIN_GAP_MS = 250L

    private val throttle = CueThrottle(MIN_GAP_MS)
    private var pool: SoundPool? = null
    private val soundIds = mutableMapOf<Cue, Int>()

    fun init(context: Context) {
        if (pool != null) return
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val created = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(attributes).build()
        soundIds[Cue.SPAWN] = created.load(context.applicationContext, R.raw.cue_spawn, 1)
        soundIds[Cue.CLOSE] = created.load(context.applicationContext, R.raw.cue_close, 1)
        pool = created
    }

    fun play(cue: Cue) {
        val sound = pool ?: return
        val id = soundIds[cue] ?: return
        if (synchronized(throttle) { throttle.shouldPlay(cue, SystemClock.elapsedRealtime()) }) {
            sound.play(id, VOLUME, VOLUME, 1, 0, 1f)
        }
    }
}
