package dev.missioncontrol.app.question

import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.BriefingOutcome
import dev.missioncontrol.app.network.BriefingSource
import dev.missioncontrol.app.panel.SystemPanel
import dev.missioncontrol.app.panel.SystemPanels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Where a session's results appear. The app's implementation opens PICO windows; tests record calls. */
interface BriefingDisplay {
    suspend fun showBriefing(briefing: Briefing)
    fun showSystem(panel: SystemPanel)
}

/**
 * One user's Question → Briefing loop: asks the proxy, shows the Briefing or the matching Error Panel, and
 * remembers the last Question so an Error Panel's Retry can send it again. One request at a time.
 */
class BriefingSession(
    private val source: BriefingSource,
    private val display: BriefingDisplay,
    private val scope: CoroutineScope,
) {
    data class State(val isAsking: Boolean = false, val lastQuestion: String? = null)

    private val mutableState = MutableStateFlow(State())
    val state: StateFlow<State> = mutableState.asStateFlow()

    fun ask(question: String) {
        if (mutableState.value.isAsking) return
        mutableState.value = State(isAsking = true, lastQuestion = question)
        scope.launch {
            try {
                when (val outcome = source.ask(question)) {
                    is BriefingOutcome.Ready -> display.showBriefing(outcome.briefing)
                    is BriefingOutcome.Failed -> display.showSystem(SystemPanels.forFailure(outcome.reason))
                }
            } finally {
                mutableState.update { it.copy(isAsking = false) }
            }
        }
    }

    /** Sends the last Question again (Error Panel → Retry). Does nothing if nothing was asked yet. */
    fun retry() {
        mutableState.value.lastQuestion?.let(::ask)
    }

    companion object {
        /** The session the Question Bar created, so System Panel windows can reach it for Retry. */
        val active = MutableStateFlow<BriefingSession?>(null)
    }
}
