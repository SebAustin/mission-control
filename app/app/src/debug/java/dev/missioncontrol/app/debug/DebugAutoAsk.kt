package dev.missioncontrol.app.debug

import android.content.Context
import java.io.File

/**
 * Debug builds only: lets a developer (or an agent without spatial input) ask a Question from the command line.
 *
 *   adb shell "run-as dev.missioncontrol.app sh -c 'echo Why is Mars red? > files/debug-ask.txt'"
 *
 * then relaunch the app. The file is read once and deleted. Two commands instead of a Question:
 * `:history` opens the History Panel, `:open-latest` reopens the newest saved Briefing,
 * `:expand-latest` also Expands its first Panel, `:example N` taps the Welcome Panel's Nth example,
 * `:open <id>` opens a saved Briefing (Samples are `sample-rockets`, `sample-apollo`, `sample-mars`).
 * Release builds use an empty stand-in.
 */
object DebugAutoAsk {

    private const val FILE_NAME = "debug-ask.txt"

    fun consume(context: Context): String? {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return null
        val question = file.readText().trim()
        file.delete()
        return question.takeIf { it.isNotEmpty() }
    }
}
