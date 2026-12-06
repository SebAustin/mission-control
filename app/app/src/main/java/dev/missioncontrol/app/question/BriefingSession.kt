package dev.missioncontrol.app.question

import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.BriefingOutcome
import dev.missioncontrol.app.network.BriefingSource
import dev.missioncontrol.app.panel.SystemPanel
import dev.missioncontrol.app.panel.SystemPanels
import android.util.Log
import dev.missioncontrol.app.history.BriefingStore
import dev.missioncontrol.app.history.BriefingSummary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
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
 * One user's Question → Briefing loop: asks the proxy, saves and shows the Briefing (or the matching Error Panel),
 * remembers the last Question for Retry, and serves History from [store]. One request at a time.
 */
class BriefingSession(
    private val source: BriefingSource,
    private val display: BriefingDisplay,
    private val store: BriefingStore,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    data class State(
        val isAsking: Boolean = false,
        val lastQuestion: String? = null,
        val history: List<BriefingSummary> = emptyList(),
    )

    private val mutableState = MutableStateFlow(State())
    val state: StateFlow<State> = mutableState.asStateFlow()

    fun ask(question: String) {
        if (mutableState.value.isAsking) return
        mutableState.update { it.copy(isAsking = true, lastQuestion = question) }
        scope.launch {
            try {
                when (val outcome = source.ask(question)) {
                    is BriefingOutcome.Ready -> {
                        save(outcome.briefing)
                        display.showBriefing(outcome.briefing)
                    }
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

    /** Replaces the scene with the History Panel, listing saved Briefings newest first. */
    fun showHistory() {
        scope.launch {
            refreshHistory()
            display.showSystem(SystemPanel.History)
        }
    }

    /** Reopens a saved Briefing in its Slots, without the network. Closed Panels stay closed. */
    fun openSaved(id: String) {
        scope.launch {
            val briefing = withContext(io) { store.load(id) } ?: return@launch refreshHistory()
            display.showBriefing(briefing)
        }
    }

    fun deleteSaved(id: String) {
        scope.launch {
            try {
                withContext(io) { store.delete(id) }
            } catch (e: IOException) {
                Log.w(TAG, "Couldn't delete a saved Briefing", e)
            }
            refreshHistory()
        }
    }

    private suspend fun refreshHistory() {
        val history = withContext(io) { store.list() }
        mutableState.update { it.copy(history = history) }
    }

    /** A Briefing that can't be saved is still shown; History just won't have it. */
    private suspend fun save(briefing: Briefing) {
        try {
            withContext(io) { store.save(briefing) }
        } catch (e: IOException) {
            Log.w(TAG, "Couldn't save the Briefing to History", e)
        }
    }

    companion object {
        private const val TAG = "MissionControl"

        /** The session the Question Bar created, so System Panel windows can reach it for Retry. */
        val active = MutableStateFlow<BriefingSession?>(null)
    }
}
