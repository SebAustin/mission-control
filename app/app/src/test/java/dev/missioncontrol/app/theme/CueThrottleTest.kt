package dev.missioncontrol.app.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class CueThrottleTest {

    @Test
    fun `the first cue plays`() {
        val throttle = CueThrottle(minGapMs = 200)

        assertEquals(true, throttle.shouldPlay(Cue.SPAWN, nowMs = 1_000))
    }

    @Test
    fun `windows opening together make one cue, not a burst`() {
        val throttle = CueThrottle(minGapMs = 200)
        throttle.shouldPlay(Cue.SPAWN, nowMs = 1_000)

        assertEquals(false, throttle.shouldPlay(Cue.SPAWN, nowMs = 1_050))
        assertEquals(false, throttle.shouldPlay(Cue.SPAWN, nowMs = 1_199))
    }

    @Test
    fun `the next wave cues again`() {
        val throttle = CueThrottle(minGapMs = 200)
        throttle.shouldPlay(Cue.SPAWN, nowMs = 1_000)

        assertEquals(true, throttle.shouldPlay(Cue.SPAWN, nowMs = 1_700))
    }

    @Test
    fun `spawn and close are throttled separately`() {
        val throttle = CueThrottle(minGapMs = 200)
        throttle.shouldPlay(Cue.SPAWN, nowMs = 1_000)

        assertEquals(true, throttle.shouldPlay(Cue.CLOSE, nowMs = 1_010))
    }
}
