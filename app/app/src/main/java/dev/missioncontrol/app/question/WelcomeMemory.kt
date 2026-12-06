package dev.missioncontrol.app.question

import android.content.Context

/** Whether the Welcome Panel has been seen, so it shows on first launch only. */
interface WelcomeMemory {
    fun isSeen(): Boolean
    fun markSeen()
}

class PrefsWelcomeMemory(context: Context) : WelcomeMemory {
    private val prefs = context.getSharedPreferences("mission_control", Context.MODE_PRIVATE)
    override fun isSeen(): Boolean = prefs.getBoolean(KEY, false)
    override fun markSeen() = prefs.edit().putBoolean(KEY, true).apply()

    private companion object {
        const val KEY = "welcome_seen"
    }
}
