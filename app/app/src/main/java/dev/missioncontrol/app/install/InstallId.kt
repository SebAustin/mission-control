package dev.missioncontrol.app.install

import android.content.Context
import java.util.UUID

/** A random per-install ID sent to the proxy for rate limiting. Not tied to the user or device identity. */
object InstallId {

    private const val PREFS = "mission_control"
    private const val KEY = "install_id"

    fun get(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY, null)?.let { return it }
        val created = UUID.randomUUID().toString()
        prefs.edit().putString(KEY, created).apply()
        return created
    }
}
