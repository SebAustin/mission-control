package dev.missioncontrol.app.question

/** Rules for what counts as an askable Question. Pure, so it is unit-testable without the emulator. */
object QuestionRules {

    /** Longest Question (after trimming) the app will send. The proxy enforces the same limit. */
    const val MAX_LENGTH = 500

    fun normalize(raw: String): String = raw.trim()

    fun canAsk(raw: String): Boolean {
        val question = normalize(raw)
        return question.isNotEmpty() && question.length <= MAX_LENGTH
    }
}
