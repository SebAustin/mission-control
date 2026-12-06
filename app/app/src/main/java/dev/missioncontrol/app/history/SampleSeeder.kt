package dev.missioncontrol.app.history

import android.content.Context
import android.util.Log
import dev.missioncontrol.app.briefing.BriefingValidation
import dev.missioncontrol.app.briefing.BriefingValidator
import java.io.IOException

/** Whether the bundled Samples were put into History already (so a deleted Sample stays deleted). */
interface SeedMemory {
    fun isSeeded(): Boolean
    fun markSeeded()
}

class PrefsSeedMemory(context: Context) : SeedMemory {
    private val prefs = context.getSharedPreferences("mission_control", Context.MODE_PRIVATE)
    override fun isSeeded(): Boolean = prefs.getBoolean(KEY, false)
    override fun markSeeded() = prefs.edit().putBoolean(KEY, true).apply()

    private companion object {
        const val KEY = "samples_seeded_v1"
    }
}

/** Puts the bundled Sample Briefings (app assets, `samples/`) into History on first launch. */
object SampleSeeder {

    private const val ASSET_DIR = "samples"

    /** Saves every valid Sample unless [memory] says it was done before. Returns how many were saved. */
    fun seedOnce(store: BriefingStore, samples: List<String>, memory: SeedMemory): Int {
        if (memory.isSeeded()) return 0
        val briefings = samples.mapNotNull { (BriefingValidator.validate(it) as? BriefingValidation.Valid)?.briefing?.takeIf { b -> b.isSample } }
        briefings.forEach(store::save)
        memory.markSeeded()
        return briefings.size
    }

    /** The Samples bundled in the APK. Unreadable files are skipped. */
    fun bundled(context: Context): List<String> =
        context.assets.list(ASSET_DIR).orEmpty().filter { it.endsWith(".json") }.mapNotNull { name ->
            try {
                context.assets.open("$ASSET_DIR/$name").bufferedReader().use { it.readText() }
            } catch (e: IOException) {
                Log.w("MissionControl", "Couldn't read Sample $name", e)
                null
            }
        }
}
