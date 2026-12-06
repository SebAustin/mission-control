package dev.missioncontrol.app.question

import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.BriefingOutcome
import dev.missioncontrol.app.network.BriefingSource
import dev.missioncontrol.app.panel.SystemPanel
import dev.missioncontrol.app.panel.SystemPanels
import android.util.Log
import dev.missioncontrol.app.briefing.CloseCascade
import dev.missioncontrol.app.briefing.FailureReason
import dev.missioncontrol.app.expand.ExpandOutcome
import dev.missioncontrol.app.expand.ExpandRules
import dev.missioncontrol.app.expand.PanelExpander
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
    /** The showing Briefing grew to [briefing]; open only [newPanelIds]. */
    suspend fun showMore(briefing: Briefing, newPanelIds: List<String>)
    /** Close these Panels' windows (descendants of a Panel the user closed). */
    fun closeWindows(panelIds: List<String>)
    /** Close the System Panel on screen, if any. */
    fun closeSystem()
}

/**
 * One user's Question → Briefing loop: asks the proxy, saves and shows the Briefing (or the matching Error Panel),
 * remembers the last Question for Retry, and serves History from [store]. One request at a time.
 */
class BriefingSession(
    private val source: BriefingSource,
    private val expander: PanelExpander,
    private val display: BriefingDisplay,
    private val store: BriefingStore,
    private val welcome: WelcomeMemory,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    data class State(
        val isAsking: Boolean = false,
        val lastQuestion: String? = null,
        val history: List<BriefingSummary> = emptyList(),
        /** The Briefing on screen, if any (not while a System Panel replaces it). */
        val current: Briefing? = null,
        /** The Panel whose Expand is in flight. */
        val expandingPanelId: String? = null,
        /** Why the last Expand failed; shown as one line on the Question Bar. */
        val notice: FailureReason? = null,
        /** The System Panel on screen, if any. */
        val systemPanel: SystemPanel? = null,
        /** Text to put in the Question Bar (an example Question the user tapped). */
        val prefill: String? = null,
    ) {
        val isBusy: Boolean get() = isAsking || expandingPanelId != null
    }

    private val mutableState = MutableStateFlow(State())
    val state: StateFlow<State> = mutableState.asStateFlow()

    fun ask(question: String) {
        if (mutableState.value.isBusy) return
        mutableState.update { it.copy(isAsking = true, lastQuestion = question, notice = null) }
        scope.launch {
            try {
                when (val outcome = source.ask(question)) {
                    is BriefingOutcome.Ready -> {
                        save(outcome.briefing)
                        present(outcome.briefing)
                    }
                    is BriefingOutcome.Failed -> showSystem(SystemPanels.forFailure(outcome.reason))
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

    /**
     * Expands one Panel of the Briefing on screen: its children join the Briefing (saved to History) and open in
     * its column. A Panel that's too deep, a full Briefing, or a busy session sends nothing. A failure leaves the
     * scene as it is and sets [State.notice].
     */
    fun expand(panelId: String) {
        val state = mutableState.value
        val current = state.current ?: return
        val panel = current.panels.firstOrNull { it.id == panelId } ?: return
        if (state.isBusy || ExpandRules.blocker(current, panel) != null) return
        mutableState.update { it.copy(expandingPanelId = panelId, notice = null) }
        scope.launch {
            try {
                when (val outcome = expander.expand(ExpandRules.request(current, panel), current)) {
                    is ExpandOutcome.Ready -> {
                        save(outcome.briefing)
                        mutableState.update { it.copy(current = outcome.briefing) }
                        display.showMore(outcome.briefing, outcome.newPanelIds)
                    }
                    is ExpandOutcome.Failed -> mutableState.update { it.copy(notice = outcome.reason) }
                }
            } finally {
                mutableState.update { it.copy(expandingPanelId = null) }
            }
        }
    }

    /**
     * The user closed [panelId]'s window: it and every Panel Expanded from it become `closed` in the Briefing and
     * in History, and the descendants' windows close too. Closes for Panels not on screen are ignored.
     */
    fun panelClosed(panelId: String) {
        val current = mutableState.value.current ?: return
        val (updated, newlyClosed) = CloseCascade.close(current, panelId)
        if (newlyClosed.isEmpty()) return
        mutableState.update { it.copy(current = updated) }
        display.closeWindows(newlyClosed.filterNot { it == panelId })
        scope.launch { save(updated) }
    }

    /** Replaces the scene with the History Panel, listing saved Briefings newest first. */
    fun showHistory() {
        scope.launch {
            refreshHistory()
            showSystem(SystemPanel.History)
        }
    }

    /** Shows the Welcome Panel unless it has been seen before. */
    fun showWelcomeIfFirstLaunch() {
        if (!welcome.isSeen()) showSystem(SystemPanel.Welcome)
    }

    fun dismissWelcome() {
        welcome.markSeen()
        if (mutableState.value.systemPanel == SystemPanel.Welcome) {
            mutableState.update { it.copy(systemPanel = null) }
            display.closeSystem()
        }
    }

    /**
     * An example Question tapped on the Welcome Panel: shown in the Question Bar and asked. Ignored while a Question
     * or Expand is in flight, so the bar never shows a Question that isn't the one being answered.
     */
    fun askExample(question: String) {
        if (mutableState.value.isBusy) return
        welcome.markSeen()
        mutableState.update { it.copy(prefill = question) }
        ask(question)
    }

    /** The user closed the System Panel's window with its close button. */
    fun systemPanelClosed() {
        if (mutableState.value.systemPanel == SystemPanel.Welcome) welcome.markSeen()
        mutableState.update { it.copy(systemPanel = null) }
    }

    private suspend fun present(briefing: Briefing) {
        mutableState.update { it.copy(current = briefing, systemPanel = null) }
        display.showBriefing(briefing)
    }

    private fun showSystem(panel: SystemPanel) {
        mutableState.update { it.copy(current = null, systemPanel = panel) }
        display.showSystem(panel)
    }

    /** Reopens a saved Briefing in its Slots, without the network. Closed Panels stay closed. */
    fun openSaved(id: String) {
        scope.launch {
            val briefing = withContext(io) { store.load(id) } ?: return@launch refreshHistory()
            mutableState.update { it.copy(notice = null) }
            present(briefing)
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
