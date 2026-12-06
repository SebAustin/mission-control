package dev.missioncontrol.app.debug

import android.content.Context

/** Release stand-in: the command-line auto-ask exists only in debug builds. */
object DebugAutoAsk {
    @Suppress("UNUSED_PARAMETER")
    fun consume(context: Context): String? = null
}
